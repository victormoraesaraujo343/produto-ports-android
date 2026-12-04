package app.ports.launcher.ui

import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ports.core.JogoNaTela
import app.ports.core.Nivel
import app.ports.core.Plataformas
import app.ports.core.PortNaTela
import app.ports.launcher.R
import app.ports.launcher.dados.AppNaTela

enum class Secao(val nome: String, val icone: Int, val iconeAtivo: Int) {
    INICIO("Início", R.drawable.ph_house, R.drawable.ph_house_fill),
    DESCOBRIR("Descobrir", R.drawable.ph_compass, R.drawable.ph_compass_fill),
    BIBLIOTECA("Biblioteca", R.drawable.ph_books, R.drawable.ph_books_fill),
    AJUSTES("Ajustes", R.drawable.ph_gear_six, R.drawable.ph_gear_six_fill),
}

sealed interface Tela {
    data class DeSecao(val secao: Secao) : Tela
    data class DoJogo(val chave: String) : Tela
    data class DoApp(val id: String) : Tela
    data object Busca : Tela
}

sealed interface Gaveta {
    /** `id` é da recomp que as ações alcançam. */
    data class Opcoes(val chave: String, val id: String) : Gaveta
    data object Consoles : Gaveta
    data object ChaveCapas : Gaveta
    data object Licencas : Gaveta
    data class Permissao(val id: String) : Gaveta
    data class NaoAbriu(val id: String) : Gaveta
    data class Imagem(val urls: List<String>, val indice: Int) : Gaveta
}

enum class FiltroLista { TODOS, VALE, VARIOS }

/** O que as telas mostram, já filtrado e agrupado. */
class Dados(val jogos: List<JogoNaTela>, val apps: List<AppNaTela>, val instalados: List<JogoNaTela>, val atualizadoEm: String?) {
    private val porChave = jogos.associateBy { it.chave }
    fun jogo(chave: String) = porChave[chave]
    fun jogoDe(id: String) = jogos.find { j -> j.fontes.any { it.port.id == id } }
    fun recomp(id: String): PortNaTela? = jogos.firstNotNullOfOrNull { j -> j.fontes.find { it.port.id == id } }
    /** Melhor veredito primeiro, depois o mais conhecido. */
    val sugeridos by lazy { jogos.sortedWith(compareBy<JogoNaTela> { ordemDoNivel(it.principal.veredito?.nivel) }.thenBy { it.principal.port.plataforma in foraDoConsole }.thenByDescending { j -> j.fontes.maxOf { it.port.estrelas ?: -1 } }) }
    val consoles by lazy { jogos.groupingBy { it.principal.port.plataforma }.eachCount().toList().sortedWith(compareBy<Pair<String, Int>> { it.first == Plataformas.OUTROS }.thenByDescending { it.second }) }
}

/** O app é de recomps: com o mesmo veredito, o que veio de console aparece antes do que já era de PC. */
private val foraDoConsole = setOf("PC", "Outros")

fun ordemDoNivel(n: Nivel?) = listOf(Nivel.VALE, Nivel.RESSALVAS, Nivel.SEM_AVALIACAO, Nivel.CEDO, Nivel.PEDE_MAIS, Nivel.NAO_VALE, Nivel.NAO_RODA).indexOf(n ?: Nivel.SEM_AVALIACAO)

/** Onde o jogador está. Vive na Activity, então sobrevive a abrir um jogo e voltar. */
class Navegacao {
    val pilha = mutableStateListOf<Tela>(Tela.DeSecao(Secao.INICIO))
    var gaveta by mutableStateOf<Gaveta?>(null)
    val tela get() = pilha.last()
    val secao get() = (pilha.first() as Tela.DeSecao).secao

    var destaque by mutableStateOf<String?>(null)
    var filtro by mutableStateOf(FiltroLista.TODOS)
    var console by mutableStateOf<String?>(null)
    var busca by mutableStateOf("")
    /** Campo de texto em uso: as letras do teclado não viram atalhos. */
    var digitando by mutableStateOf(false)
    /** O item em foco agora, pra o desenho do A só aparecer onde ele age. */
    var foco by mutableStateOf<String?>(null)
    val focoInicio get() = foco
    val focoTela get() = foco

    /** A recomp escolhida em cada jogo, quando não é a sugerida. */
    val escolhas = androidx.compose.runtime.mutableStateMapOf<String, String>()

    private val camadas = HashMap<String, Camada>()
    private val listas = HashMap<String, LazyListState>()
    private val grades = HashMap<String, LazyGridState>()
    fun camada(t: Any) = camadas.getOrPut(t.toString()) { Camada() }
    fun lista(nome: String) = listas.getOrPut(nome) { LazyListState() }
    fun grade(nome: String) = grades.getOrPut(nome) { LazyGridState() }

    fun ir(s: Secao) { gaveta = null; pilha.clear(); pilha.add(Tela.DeSecao(s)); camada(tela).refocar() }
    fun vizinha(n: Int) { if (gaveta == null) Secao.entries.let { ir(it[(secao.ordinal + n + it.size) % it.size]) } }
    fun abrir(t: Tela) { gaveta = null; if (t == tela) return; camadas[t.toString()] = Camada(); pilha.add(t) }
    fun mostrar(g: Gaveta) { camadas["gaveta"] = Camada(); gaveta = g }
    val podeVoltar get() = gaveta != null || pilha.size > 1 || secao != Secao.INICIO
    fun voltar() {
        when {
            gaveta != null -> { gaveta = null; camada(tela).refocar() }
            pilha.size > 1 -> { pilha.removeAt(pilha.lastIndex); camada(tela).refocar() }
            else -> ir(Secao.INICIO)
        }
    }
}

/** O que as telas pedem; quem faz é a Activity. */
interface Acoes {
    fun jogar(id: String)
    fun instalar(id: String)
    fun cancelar(id: String)
    fun remover(id: String)
    fun removerApp(id: String)
    fun pagina(url: String)
    fun atualizarTodos()
    fun recarregar()
}
val LocalAcoes = compositionLocalOf<Acoes> { error("Acoes não entregues") }
val LocalNav = compositionLocalOf<Navegacao> { error("Navegacao não entregue") }
/** Aparelho em pé: menu embaixo, uma coluna. */
val LocalEmPe = compositionLocalOf { false }
