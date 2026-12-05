package app.ports.launcher.dados

import android.content.Context
import android.graphics.Bitmap
import android.graphics.BitmapFactory
import android.util.LruCache
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.asImageBitmap
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.security.MessageDigest
import java.util.concurrent.ConcurrentHashMap

/**
 * Carregador de imagens das capas, sem dependência nova: baixa pra
 * `cacheDir/imagens/<sha1>`, decodifica reduzido e guarda em memória (LRU).
 */
class Imagens(contexto: Context) {
    private val pasta = File(contexto.cacheDir, "imagens").apply { mkdirs() }
    /** Cópias das capas que o jogador escolheu: não somem com a limpeza do cache. */
    private val fixadas = File(contexto.filesDir, "capas-escolhidas").apply { mkdirs() }
    private val memoria = object : LruCache<String, Bitmap>(((Runtime.getRuntime().maxMemory() / 1024) / 8).toInt()) {
        override fun sizeOf(chave: String, valor: Bitmap): Int = valor.byteCount / 1024
    }

    // uma trava por URL: a mesma imagem pedida em paralelo (fundo, visor e miniatura) não baixa duas vezes no mesmo .parcial
    private val travas = ConcurrentHashMap<String, Mutex>()

    /** Já decodificada: dá pra desenhar no primeiro quadro. */
    fun pronta(url: String, larguraMax: Int): ImageBitmap? = memoria.get("$url@$larguraMax")?.asImageBitmap()

    /** Imagem com largura de no máximo `larguraMax` pixels, ou nulo se não deu. */
    suspend fun carregar(url: String, larguraMax: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val chave = "$url@$larguraMax"
        memoria.get(chave)?.let { return@withContext it.asImageBitmap() }
        travas.getOrPut(url) { Mutex() }.withLock { abrir(url, larguraMax, chave) }?.asImageBitmap()
    }

    private val naGpu = object : LruCache<String, Bitmap>(32 * 1024) { override fun sizeOf(chave: String, valor: Bitmap): Int = valor.width * valor.height * 4 / 1024 }

    /**
     * Pra imagem grande: ela já vai pra memória da GPU aqui, fora da linha que desenha a tela, e não
     * ocupa a memória do app. Não dá pra ler os pixels dela.
     */
    suspend fun grande(url: String, larguraMax: Int): ImageBitmap? = withContext(Dispatchers.IO) {
        val chave = "$url@$larguraMax"
        naGpu.get(chave)?.let { return@withContext it.asImageBitmap() }
        val b = travas.getOrPut(url) { Mutex() }.withLock { naGpu.get(chave) ?: abrir(url, larguraMax, null)?.let { b -> (b.copy(Bitmap.Config.HARDWARE, false) ?: b).also { naGpu.put(chave, it) } } }
        b?.asImageBitmap()
    }
    /** O launcher saiu da tela, quase sempre pra dar lugar a um jogo: só fica na memória o que a tela ainda usa. */
    fun aliviar() { memoria.evictAll(); naGpu.evictAll() }

    fun grandePronta(url: String, larguraMax: Int): ImageBitmap? = naGpu.get("$url@$larguraMax")?.asImageBitmap()

    /** Insiste um pouco: a rede pode estar voltando (aparelho acabou de acordar, Wi-Fi trocando). */
    suspend fun carregarInsistindo(url: String, larguraMax: Int): ImageBitmap? {
        for (espera in longArrayOf(0, 2_000, 8_000, 30_000)) { kotlinx.coroutines.delay(espera); carregar(url, larguraMax)?.let { return it }; if (morta(url)) break }
        return null
    }

    /** Copia a imagem pra pasta das capas escolhidas (só https). Verdadeiro se a cópia existe. */
    suspend fun fixar(url: String): Boolean = withContext(Dispatchers.IO) {
        if (!url.startsWith("https://")) return@withContext false
        val destino = arquivoFixado(url)
        if (destino.exists()) return@withContext true
        travas.getOrPut(url) { Mutex() }.withLock {
            // já baixada: copia, e a escolha vale até sem rede
            val doCache = arquivoDe(url)
            destino.exists() || (doCache.exists() && runCatching { doCache.copyTo(destino, overwrite = true) }.isSuccess) || baixar(url, destino)
        }
    }

    /** Apaga a cópia de uma capa que nenhuma escolha usa mais. */
    fun soltar(url: String) {
        arquivoFixado(url).delete()
    }

    /** Baixa se preciso e decodifica; com `chave`, guarda na memória. Chamado com a trava da URL. A cópia escolhida pelo jogador vem antes do cache. */
    private fun abrir(url: String, larguraMax: Int, chave: String?): Bitmap? {
        if (chave != null) memoria.get(chave)?.let { return it }
        val fixada = arquivoFixado(url).takeIf { it.exists() }
        val arquivo = fixada ?: arquivoDe(url)
        if (fixada == null && !arquivo.exists() && !baixar(url, arquivo)) return null
        val bitmap = decodificar(arquivo, larguraMax) ?: run {
            // arquivo que não é imagem: apaga pra tentar de novo depois
            arquivo.delete()
            mortas += url
            return null
        }
        if (chave != null) memoria.put(chave, bitmap)
        return bitmap
    }

    /** Endereços que não existem mais ou não são imagem. Esquecidos ao fechar o app: um link pode voltar. */
    private val mortas = ConcurrentHashMap.newKeySet<String>()
    fun morta(url: String) = url in mortas

    private fun baixar(url: String, destino: File): Boolean = try {
        val parcial = File(destino.path + ".parcial")
        Rede.baixar(url, parcial)
        parcial.renameTo(destino)
    } catch (_: NaoExiste) {
        mortas += url
        false
    } catch (_: IOException) {
        false
    }

    private fun decodificar(arquivo: File, larguraMax: Int): Bitmap? {
        val medidas = BitmapFactory.Options().apply { inJustDecodeBounds = true }
        BitmapFactory.decodeFile(arquivo.path, medidas)
        if (medidas.outWidth <= 0) return null
        val alvo = larguraMax.coerceAtLeast(1)
        var amostra = 1
        while (medidas.outWidth / (amostra * 2) >= alvo) amostra *= 2
        return BitmapFactory.decodeFile(arquivo.path, BitmapFactory.Options().apply { inSampleSize = amostra })
    }

    private fun arquivoDe(url: String): File = File(pasta, hashDe(url))

    private fun arquivoFixado(url: String): File = File(fixadas, hashDe(url))

    private fun hashDe(url: String): String = MessageDigest.getInstance("SHA-1").digest(url.toByteArray()).joinToString("") { "%02x".format(it) }
}
