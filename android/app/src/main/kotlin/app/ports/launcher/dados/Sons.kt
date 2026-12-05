package app.ports.launcher.dados

import android.content.Context
import android.media.AudioAttributes
import android.media.SoundPool
import android.os.Handler
import android.os.Looper
import android.os.SystemClock
import java.util.concurrent.Executors

/** Os sons saem de `laboratorio/sons/gerar.py`; a pasta é a de `assets/sons`. */
enum class ConjuntoDeSons(val nome: String, val pasta: String?) { NENHUM("Sem som", null), CRISTAL("Cristal", "cristal"), ONDA("Onda", "onda"), ENLACE("Enlace", "enlace") }

/** Do mais fraco pro mais forte: quando um aperto pede dois sons, só o último desta ordem toca. */
enum class Som { MOVER, LIMITE, CONFIRMAR, SECAO, VOLTAR, ERRO, PRONTO, ENCAIXE, ABRIR,
    /** Nada: outro som vem logo em seguida. */
    CALADO }

/** Os sons da interface, no volume de mídia. Só o conjunto em uso fica na memória. Tudo aqui é da thread principal. */
class Sons(private val contexto: Context) {
    private val mao = Handler(Looper.getMainLooper())
    private val fila = Executors.newSingleThreadExecutor()
    private val pool = SoundPool.Builder().setMaxStreams(4)
        .setAudioAttributes(AudioAttributes.Builder().setUsage(AudioAttributes.USAGE_GAME).setContentType(AudioAttributes.CONTENT_TYPE_SONIFICATION).build()).build()
    private var conjunto = ConjuntoDeSons.NENHUM
    private val ids = HashMap<Som, Int>()
    private val prontos = HashSet<Int>()
    private var pendente: Som? = null
    /** Pedido antes de o arquivo carregar (abrir o app, trocar de conjunto): toca assim que der. */
    private var esperando: Pair<Som, Long>? = null
    private var passo = 0L
    /** Falso com o launcher fora da tela: ninguém ouve um aviso no meio do jogo. */
    var naTela = true

    init {
        pool.setOnLoadCompleteListener { _, id, erro ->
            if (erro != 0) return@setOnLoadCompleteListener
            prontos += id
            esperando?.let { (s, quando) -> if (ids[s] == id) { esperando = null; if (SystemClock.uptimeMillis() - quando < ESPERA_MS) tocar(s) } }
        }
    }

    fun usar(c: ConjuntoDeSons) {
        if (c == conjunto) return
        conjunto = c
        ids.values.forEach(pool::unload); ids.clear(); prontos.clear(); esperando = null
        val pasta = c.pasta ?: return
        for (s in Som.entries) if (s != Som.CALADO) ids[s] = contexto.assets.openFd("sons/$pasta/${s.name.lowercase()}.ogg").use { pool.load(it, 1) }
    }

    /** Junta o que um mesmo aperto pediu e toca um som só, sem esperar o próximo quadro. */
    fun pedir(s: Som) {
        if (!naTela || conjunto == ConjuntoDeSons.NENHUM) return
        if (s != Som.MOVER) passo = 0L
        val p = pendente
        if (p == null) { pendente = s; mao.postAtFrontOfQueue { pendente?.let { pendente = null; tocar(it) } } } else if (s > p) pendente = s
    }

    /** O direcional foi apertado: se o foco mudar logo depois, foi por causa dele. */
    fun andou() { passo = SystemClock.uptimeMillis() }
    fun focou() { if (SystemClock.uptimeMillis() - passo < PASSO_MS) { passo = 0L; pedir(Som.MOVER) } }

    private fun tocar(s: Som) {
        val id = ids[s] ?: return
        if (id !in prontos) { esperando = s to SystemClock.uptimeMillis(); return }
        // andando rápido, cada passo varia um tico pra não soar como uma repetição de máquina
        val tom = if (s == Som.MOVER) 1f + (Math.random().toFloat() - .5f) * .03f else 1f
        // o Android leva de 10 a 20 ms pra aceitar o som, e aqui é a linha que desenha a tela
        runCatching { fila.execute { pool.play(id, 1f, 1f, s.ordinal, 0, tom) } }
    }

    fun soltar() { mao.removeCallbacksAndMessages(null); fila.execute { pool.release() }; fila.shutdown() }

    private companion object { const val ESPERA_MS = 1500L; const val PASSO_MS = 250L }
}
