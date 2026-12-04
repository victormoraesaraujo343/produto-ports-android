package app.ports.launcher.dados

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.pm.PackageInstaller
import android.os.Build

/**
 * Recebe o resultado do PackageInstaller. Declarado no manifesto como não
 * exportado: só o sistema, pelo PendingIntent, chega aqui.
 */
class ReceptorInstalacao : BroadcastReceiver() {
    override fun onReceive(contexto: Context, intent: Intent) {
        val repositorio = Repositorio.obter(contexto)
        val status = intent.getIntExtra(PackageInstaller.EXTRA_STATUS, PackageInstaller.STATUS_FAILURE)
        val sessao = intent.getIntExtra(PackageInstaller.EXTRA_SESSION_ID, -1)
        val pedido = Pedido.ler(intent)
        if (status == PackageInstaller.STATUS_PENDING_USER_ACTION) {
            // com o app fora da tela o Android barra a pergunta: ela espera a volta do jogador
            extraIntent(intent)?.let { repositorio.confirmar(pedido?.unidade ?: "", it) }
            return
        }
        val ok = status == PackageInstaller.STATUS_SUCCESS
        intent.getStringExtra(Instalador.EXTRA_REMOVER)?.let { return repositorio.aoTerminarRemocao(it, ok) }
        if (pedido == null) return
        repositorio.aoTerminarInstalacao(pedido, sessao, if (ok) null else if (status == PackageInstaller.STATUS_FAILURE_ABORTED) "" else mensagem(status, intent.getStringExtra(PackageInstaller.EXTRA_STATUS_MESSAGE).orEmpty()))
    }

    /** O texto do sistema é técnico e em inglês: aqui vira o que o jogador pode fazer. */
    private fun mensagem(status: Int, tecnico: String): String = when {
        "UPDATE_INCOMPATIBLE" in tecnico || status == PackageInstaller.STATUS_FAILURE_CONFLICT -> "Já existe outra versão desse app, assinada por outra pessoa. Desinstale a atual antes."
        "VERSION_DOWNGRADE" in tecnico -> "A versão instalada é mais nova que essa."
        status == PackageInstaller.STATUS_FAILURE_STORAGE -> "Falta espaço no aparelho."
        status == PackageInstaller.STATUS_FAILURE_INCOMPATIBLE -> "Esse app não é compatível com o seu aparelho."
        status == PackageInstaller.STATUS_FAILURE_BLOCKED -> "O Android bloqueou essa instalação."
        else -> "A instalação não foi concluída."
    }

    @Suppress("DEPRECATION")
    private fun extraIntent(intent: Intent): Intent? =
        if (Build.VERSION.SDK_INT >= 33) intent.getParcelableExtra(Intent.EXTRA_INTENT, Intent::class.java)
        else intent.getParcelableExtra(Intent.EXTRA_INTENT)
}
