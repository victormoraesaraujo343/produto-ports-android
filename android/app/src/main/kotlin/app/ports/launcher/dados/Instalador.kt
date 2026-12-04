package app.ports.launcher.dados

import android.app.PendingIntent
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build
import java.io.File

/** Baixa o APK e entrega ao PackageInstaller. O resultado chega no ReceptorInstalacao. */
class Instalador(private val contexto: Context) {
    private val pm = contexto.packageManager

    fun podeInstalar(): Boolean = pm.canRequestPackageInstalls()

    private val pasta get() = File(contexto.cacheDir, "apks")

    /** Nada baixando ao abrir o app: sobras de download e sessões sem dono só ocupam espaço. */
    fun limpar() {
        pasta.deleteRecursively()
        // a que já foi entregue ao Android pode estar instalando agora
        pm.packageInstaller.mySessions.filterNot { Build.VERSION.SDK_INT >= 31 && it.isCommitted }.forEach { abandonar(it.sessionId) }
    }

    /** Baixa pra um arquivo só desta tentativa. `conferir` roda a cada bloco e lança se foi cancelado. */
    fun baixar(url: String, progresso: (Int) -> Unit, conferir: () -> Unit): File {
        pasta.mkdirs()
        val destino = File.createTempFile("apk", ".apk", pasta)
        try { Rede.baixar(url, destino, progresso, conferir) } catch (e: Exception) { destino.delete(); throw e }
        return destino
    }

    /** Nome do pacote do APK, sem instalar. Nulo se o arquivo não é um APK. */
    fun lerPacote(arquivo: File): String? = pm.getPackageArchiveInfo(arquivo.absolutePath, 0)?.packageName

    /**
     * Cria a sessão, grava o APK e confirma. O resultado chega no ReceptorInstalacao com tudo que
     * ele precisa no próprio intent: o processo pode morrer enquanto o Android pergunta.
     */
    fun enviar(arquivo: File, p: Pedido, conferir: () -> Unit, aoAbrir: (Int) -> Unit) {
        val instalador = pm.packageInstaller
        val params = PackageInstaller.SessionParams(PackageInstaller.SessionParams.MODE_FULL_INSTALL).apply {
            setAppPackageName(p.pacote)
            // atualização do que o próprio launcher instalou: o Android 12+ pode dispensar a confirmação
            if (Build.VERSION.SDK_INT >= 31) setRequireUserAction(PackageInstaller.SessionParams.USER_ACTION_NOT_REQUIRED)
        }
        val sessaoId = instalador.createSession(params)
        aoAbrir(sessaoId)
        val sessao = instalador.openSession(sessaoId)
        try {
            sessao.openWrite("base.apk", 0, arquivo.length()).use { saida ->
                val bloco = ByteArray(256 * 1024)
                arquivo.inputStream().use { e -> while (true) { val n = e.read(bloco); if (n < 0) break; conferir(); saida.write(bloco, 0, n) } }
                sessao.fsync(saida)
            }
            conferir()
            val intent = Intent(contexto, ReceptorInstalacao::class.java).also(p::gravar)
            // o sistema precisa completar o intent com os extras do resultado
            val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
            sessao.commit(PendingIntent.getBroadcast(contexto, sessaoId, intent, flags).intentSender)
        } catch (e: Exception) {
            sessao.abandon()
            throw e
        } finally {
            sessao.close()
        }
    }

    fun abandonar(sessao: Int) { try { pm.packageInstaller.abandonSession(sessao) } catch (_: SecurityException) { /* já terminou */ } }

    /** Pede ao sistema pra desinstalar; o Android mostra a confirmação dele. */
    fun desinstalar(pacote: String) {
        val intent = Intent(contexto, ReceptorInstalacao::class.java).putExtra(EXTRA_REMOVER, pacote)
        val flags = PendingIntent.FLAG_UPDATE_CURRENT or (if (Build.VERSION.SDK_INT >= 31) PendingIntent.FLAG_MUTABLE else 0)
        pm.packageInstaller.uninstall(pacote, PendingIntent.getBroadcast(contexto, pacote.hashCode(), intent, flags).intentSender)
    }

    /** Bytes livres onde os apps ficam. */
    fun livre(): Long = contexto.filesDir.usableSpace

    companion object {
        const val EXTRA_REMOVER = "app.ports.launcher.EXTRA_REMOVER"
    }
}

/** O que foi pedido ao sistema. `escolhido`: o jogador pediu a partir desse jogo (e não do app de vários jogos). */
class Pedido(val unidade: String, val repo: String, val pacote: String, val tag: String, val data: String?, val idPedido: String, val escolhido: Boolean) {
    fun gravar(i: Intent) { i.putExtra("unidade", unidade).putExtra("repo", repo).putExtra("pacote", pacote).putExtra("tag", tag).putExtra("data", data).putExtra("idPedido", idPedido).putExtra("escolhido", escolhido) }

    companion object {
        fun ler(i: Intent): Pedido? {
            return Pedido(i.getStringExtra("unidade") ?: return null, i.getStringExtra("repo") ?: return null, i.getStringExtra("pacote") ?: return null, i.getStringExtra("tag").orEmpty(), i.getStringExtra("data"), i.getStringExtra("idPedido") ?: return null, i.getBooleanExtra("escolhido", false))
        }
    }
}
