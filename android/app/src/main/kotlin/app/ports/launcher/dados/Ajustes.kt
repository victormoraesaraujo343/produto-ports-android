package app.ports.launcher.dados

import android.content.Context
import android.content.pm.ActivityInfo
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue

enum class BotoesNaTela { AUTOMATICO, XBOX, PLAYSTATION, NINTENDO }

/** Como o app fica. A automática acompanha o aparelho, com a trava de giro dele; as outras prendem o app, que ainda vira de ponta-cabeça com o aparelho. */
enum class Orientacao(val nome: String, val doAndroid: Int) {
    AUTOMATICA("Automática", ActivityInfo.SCREEN_ORIENTATION_FULL_USER), DEITADO("Deitado", ActivityInfo.SCREEN_ORIENTATION_USER_LANDSCAPE), EM_PE("Em pé", ActivityInfo.SCREEN_ORIENTATION_USER_PORTRAIT),
}

/** Preferências do jogador. São estado do Compose: mudar aqui redesenha a tela. */
class Ajustes(contexto: Context) {
    private val prefs = contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE)

    private var _escuro by mutableStateOf(prefs.getBoolean("escuro", true))
    var escuro: Boolean get() = _escuro; set(v) { _escuro = v; gravar("escuro", v) }

    private var _capas by mutableStateOf(prefs.getBoolean("capas", true))
    var capas: Boolean get() = _capas; set(v) { _capas = v; gravar("capas", v) }

    /** Capas retas no lugar de cartucho, cartão e CD. */
    private var _capasSimples by mutableStateOf(prefs.getBoolean("capasSimples", false))
    var capasSimples: Boolean get() = _capasSimples; set(v) { _capasSimples = v; gravar("capasSimples", v) }

    /** A arte do jogo em destaque atrás do Início e da página dele. */
    private var _fundo by mutableStateOf(prefs.getBoolean("fundo", true))
    var fundo: Boolean get() = _fundo; set(v) { _fundo = v; gravar("fundo", v) }

    private var _vibrar by mutableStateOf(prefs.getBoolean("vibrar", true))
    var vibrar: Boolean get() = _vibrar; set(v) { _vibrar = v; gravar("vibrar", v) }

    /** A peça voa e encaixa antes de o jogo abrir. */
    private var _encaixe by mutableStateOf(prefs.getBoolean("encaixe", true))
    var encaixe: Boolean get() = _encaixe; set(v) { _encaixe = v; gravar("encaixe", v) }

    /** Atualiza sozinho ao abrir o app numa rede sem limite de dados. */
    private var _sozinho by mutableStateOf(prefs.getBoolean("sozinho", false))
    var sozinho: Boolean get() = _sozinho; set(v) { _sozinho = v; gravar("sozinho", v) }

    private var _mostrarIA by mutableStateOf(prefs.getBoolean("mostrarIA", true))
    var mostrarIA: Boolean get() = _mostrarIA; set(v) { _mostrarIA = v; gravar("mostrarIA", v) }

    private var _botoes by mutableStateOf(BotoesNaTela.entries.find { it.name == prefs.getString("botoes", null) } ?: BotoesNaTela.AUTOMATICO)
    var botoes: BotoesNaTela get() = _botoes; set(v) { _botoes = v; prefs.edit().putString("botoes", v.name).apply() }

    private var _sons by mutableStateOf(ConjuntoDeSons.entries.find { it.name == prefs.getString("sons", null) } ?: ConjuntoDeSons.CRISTAL)
    var sons: ConjuntoDeSons get() = _sons; set(v) { _sons = v; prefs.edit().putString("sons", v.name).apply() }

    private var _orientacao by mutableStateOf(Orientacao.entries.find { it.name == prefs.getString("orientacao", null) } ?: Orientacao.AUTOMATICA)
    var orientacao: Orientacao get() = _orientacao; set(v) { _orientacao = v; prefs.edit().putString("orientacao", v.name).apply() }

    /** O primeiro uso já foi visto (ou pulado). */
    private var _boasVindas by mutableStateOf(prefs.getBoolean("boasVindas", false))
    var boasVindas: Boolean get() = _boasVindas; set(v) { _boasVindas = v; gravar("boasVindas", v) }

    /** Aparelho simples (#15): até 4 GB de memória, ou até 4 núcleos, ou o Android diz que tem pouca memória. */
    val fraco: Boolean = run {
        val am = contexto.getSystemService(Context.ACTIVITY_SERVICE) as android.app.ActivityManager
        val mem = android.app.ActivityManager.MemoryInfo().also(am::getMemoryInfo).totalMem
        am.isLowRamDevice || mem <= 4_600_000_000L || Runtime.getRuntime().availableProcessors() <= 4
    }

    /** Modo leve: sem sombras borradas, sem grão no fundo e abertura simples ao jogar. Começa ligado no aparelho simples. */
    private var _leve by mutableStateOf(prefs.getBoolean("leve", fraco))
    var leve: Boolean get() = _leve; set(v) { _leve = v; gravar("leve", v) }

    private fun gravar(chave: String, v: Boolean) = prefs.edit().putBoolean(chave, v).apply()
}
