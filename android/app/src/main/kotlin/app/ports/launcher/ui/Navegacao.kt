package app.ports.launcher.ui

import androidx.compose.runtime.remember
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.Composable
import androidx.compose.foundation.ScrollState
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.grid.LazyGridState
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import app.ports.core.JogoNaTela
import app.ports.core.Jogos
import app.ports.core.Plataformas
import app.ports.core.PortNaTela
import app.ports.launcher.R
import app.ports.launcher.dados.AppNaTela
import app.ports.launcher.dados.Som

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
    /** Trocar a capa do jogo `chave`, a partir da recomp `id`. */
    data class Capas(val chave: String, val id: String) : Tela
}

sealed interface Gaveta {
    /** `id` é da recomp que as ações alcançam. */
    data class Opcoes(val chave: String, val id: String) : Gaveta
    data object Consoles : Gaveta
    /** As recomps do mesmo jogo, pra escolher qual instalar ou jogar. */
    data class Recomps(val chave: String) : Gaveta
    /** O que sai do aparelho: as recomps instaladas do jogo e os arquivos dele. `id` já vem marcada. */
    data class Desinstalar(val chave: String, val id: String) : Gaveta
    data class DesinstalarApp(val id: String) : Gaveta
    data object SteamGridDB : Gaveta
    data object ChaveCapas : Gaveta
    data object ChaveIgdb : Gaveta
    data class NomeDaCapa(val nome: String) : Gaveta
    data object Licencas : Gaveta
    data object Permissao : Gaveta
    /** Primeiro uso: ocupa a tela toda. */
    data object BoasVindas : Gaveta
    data class NaoAbriu(val id: String) : Gaveta
    data class Imagem(val urls: List<String>, val indice: Int) : Gaveta
}

enum class FiltroLista { TODOS, FUNCIONA, VARIOS }

/** O que as telas mostram, já filtrado e agrupado. */
class Dados(val jogos: List<JogoNaTela>, val apps: List<AppNaTela>, val instalados: List<JogoNaTela>, val atualizadoEm: String?) {
    private val porChave = jogos.associateBy { it.chave }
    fun jogo(chave: String) = porChave[chave]
    fun jogoDe(id: String) = jogos.find { j -> j.fontes.any { it.port.id == id } }
    fun recomp(id: String): PortNaTela? = jogos.firstNotNullOfOrNull { j -> j.fontes.find { it.port.id == id } }
    /** O que funciona melhor aqui primeiro, depois o mais conhecido. */
    val sugeridos by lazy { jogos.sortedWith(compareBy<JogoNaTela> { Jogos.ordemDoSelo(it.principal.selo) }.thenBy { it.principal.port.plataforma in foraDoConsole }.thenByDescending { j -> j.fontes.maxOf { it.port.estrelas ?: -1 } }) }
    val consoles by lazy { jogos.groupingBy { it.principal.port.plataforma }.eachCount().toList().sortedWith(compareBy<Pair<String, Int>> { it.first == Plataformas.OUTROS }.thenByDescending { it.second }) }
}

/** O app é de recomps: com o mesmo selo, o que veio de console aparece antes do que já era de PC. */
private val foraDoConsole = setOf("PC", "Outros")

/** Onde o jogador está. Vive na Activity, então sobrevive a abrir um jogo e voltar. */
class Navegacao {
    /** Recomp cuja peça está voando pra fenda; enquanto isso, nada mais responde. */
    var encaixando by mutableStateOf<app.ports.core.Port?>(null)
    val pecas = PecasNaTela()
    /** Quanto o Início em pé já subiu por cima da arte, de 0 a 1. */
    var subiu by mutableFloatStateOf(0f)
    val pilha = mutableStateListOf<Tela>(Tela.DeSecao(Secao.INICIO))
    var gaveta by mutableStateOf<Gaveta?>(null)
    val tela get() = pilha.last()
    val secao get() = (pilha.first() as? Tela.DeSecao ?: antesDeFora?.firstOrNull() as? Tela.DeSecao)?.secao ?: Secao.INICIO

    var destaque by mutableStateOf<String?>(null)
    var filtro by mutableStateOf(FiltroLista.TODOS)
    var console by mutableStateOf<String?>(null)
    var busca by mutableStateOf("")
    /** Nome procurado na troca de capa. Nulo: o do próprio jogo. */
    var nomeDaCapa by mutableStateOf<String?>(null)
    /** Campo de texto em uso: as letras do teclado não viram atalhos. */
    var digitando by mutableStateOf(false)
    /** O item em foco agora, pra o desenho do A só aparecer onde ele age. */
    var foco by mutableStateOf<String?>(null)

    /** A recomp escolhida em cada jogo, quando não é a sugerida. */
    val escolhas = androidx.compose.runtime.mutableStateMapOf<String, String>()

    private val camadas = HashMap<String, Camada>()
    private val lugares = HashMap<String, Lugar>()
    fun camada(t: Any) = camadas.getOrPut(t.toString()) { Camada() }
    /** Onde cada lista parou. O estado dela vive só enquanto está na tela: guardado, seguraria a tela fechada inteira, com as imagens. */
    @Composable fun lista(nome: String): LazyListState {
        val l = lugares.getOrPut(nome) { Lugar() }
        return l.usar(remember(l) { l.agora.let { (i, folga) -> LazyListState(i, folga) } }, { it.firstVisibleItemIndex to it.firstVisibleItemScrollOffset }) { it.requestScrollToItem(0) }
    }
    @Composable fun grade(nome: String): LazyGridState {
        val l = lugares.getOrPut(nome) { Lugar() }
        return l.usar(remember(l) { l.agora.let { (i, folga) -> LazyGridState(i, folga) } }, { it.firstVisibleItemIndex to it.firstVisibleItemScrollOffset }) { it.requestScrollToItem(0) }
    }
    fun doTopo(nome: String) { lugares[nome]?.doTopo() }
    private val rolagens = HashMap<String, ScrollState>()
    fun rolagem(nome: String) = rolagens.getOrPut(nome) { ScrollState(0) }

    /** Grupo aberto em Ajustes (deitado). */
    var ajuste by androidx.compose.runtime.mutableIntStateOf(0)
    /** Pra que lado a tela nova entra: -1 e 1 entre seções, 2 ao entrar, -2 ao voltar. */
    var rumo = 0
    /** Analógico direito: gira a peça na página do jogo. */
    var giro by mutableStateOf(androidx.compose.ui.geometry.Offset.Zero)
    var pular: (Int) -> Unit = {}
    /** Conta as voltas do app pra frente: o que mudou lá fora (permissão, conta) é conferido de novo. */
    var voltas by androidx.compose.runtime.mutableIntStateOf(0)
    var som: (Som) -> Unit = {}

    val camadaAtual get() = camada(if (gaveta != null) "gaveta" else tela)

    /** Lista nova começa do começo: sem isso ela fica presa no item que estava no topo. */
    fun filtrar(f: FiltroLista = filtro, c: String? = console) { if (f != filtro || c != console) { filtro = f; console = c; doTopo("jogos") } }
    fun buscar(t: String) { if (t != busca) { busca = t; doTopo("busca") } }
    var primeiraDaEstante: String? = null

    /* Se o Android fechar o launcher com um jogo aberto, a volta é no mesmo lugar. */
    fun guardar(): android.os.Bundle = android.os.Bundle().apply {
        putStringArrayList("pilha", ArrayList(pilha.map { t -> when (t) { is Tela.DeSecao -> "s:${t.secao.name}"; is Tela.DoJogo -> "j:${t.chave}"; is Tela.DoApp -> "a:${t.id}"; is Tela.Capas -> "c:${t.chave}\n${t.id}"; Tela.Busca -> "b:" } }))
        putString("filtro", filtro.name); putString("console", console); putString("busca", busca); putString("destaque", destaque)
        putStringArrayList("escolhas", ArrayList(escolhas.flatMap { listOf(it.key, it.value) }))
    }

    fun restaurar(b: android.os.Bundle) {
        val telas = b.getStringArrayList("pilha").orEmpty().mapNotNull { t -> val v = t.drop(2); when (t.take(2)) { "s:" -> Secao.entries.find { it.name == v }?.let { Tela.DeSecao(it) }; "j:" -> Tela.DoJogo(v); "a:" -> Tela.DoApp(v); "b:" -> Tela.Busca; "c:" -> v.split("\n").takeIf { it.size == 2 }?.let { Tela.Capas(it[0], it[1]) }; else -> null } }
        if (telas.isNotEmpty()) { pilha.clear(); pilha.addAll(if (telas.first() is Tela.DeSecao) telas else listOf(Tela.DeSecao(Secao.INICIO)) + telas) }
        filtro = FiltroLista.entries.find { it.name == b.getString("filtro") } ?: filtro
        console = b.getString("console"); busca = b.getString("busca").orEmpty(); destaque = b.getString("destaque")
        b.getStringArrayList("escolhas").orEmpty().chunked(2).forEach { if (it.size == 2) escolhas[it[0]] = it[1] }
    }

    fun ir(s: Secao) { antesDeFora = null; som(Som.SECAO); rumo = if (s.ordinal >= secao.ordinal) 1 else -1; gaveta = null; pilha.clear(); pilha.add(Tela.DeSecao(s)); camada(tela).refocar() }
    fun vizinha(n: Int) { if (gaveta == null) Secao.entries.let { ir(it[(secao.ordinal + n + it.size) % it.size]) } }
    fun abrir(t: Tela) { gaveta = null; if (t == tela) return; som(Som.CONFIRMAR); rumo = 2; nova(t); pilha.add(t) }
    /** Entrar numa tela é começar dela: sem o foco e a rolagem da última visita. */
    private fun nova(t: Tela) { camadas[t.toString()] = Camada(); rolagens.remove(t.toString()); lugares.keys.removeAll { it.startsWith(t.toString()) } }
    fun mostrar(g: Gaveta) { som(if (g is Gaveta.NaoAbriu) Som.ERRO else Som.CONFIRMAR); camadas["gaveta"] = Camada(); gaveta = g }
    fun inicio() { gaveta = null; antesDeFora = null; if (tela != Tela.DeSecao(Secao.INICIO)) { rumo = -2; pilha.clear(); pilha.add(Tela.DeSecao(Secao.INICIO)); camada(tela).refocar() } }
    /** O que estava aberto antes de outro app pedir uma página. Enquanto ela está na frente, voltar sai pro outro app. */
    private var antesDeFora: List<Tela>? = null
    /** Deixa o app que estava embaixo aparecer. */
    var sair: () -> Unit = {}
    /** Pedido de outro app: a página do jogo, com a recomp pedida escolhida. */
    fun mostrarDeFora(chave: String, id: String) {
        val antes = if (pilha.first() is Tela.DeSecao) pilha.toList() else antesDeFora
        escolhas[chave] = id; gaveta = null; rumo = 2
        val t = Tela.DoJogo(chave); nova(t); pilha.clear(); pilha.add(t); antesDeFora = antes
    }
    /** Com o outro app já na frente, aqui volta o que estava aberto. */
    fun saiu() { if (saindo) { saindo = false; antesDeFora?.let { pilha.clear(); pilha.addAll(it) }; antesDeFora = null; rumo = 0; camada(tela).refocar() } }
    private var saindo = false
    /** Aberto pelo ícone com a página pedida ainda na frente: ela vira uma página daqui, e voltar fica no app. */
    fun ficar() { antesDeFora?.let { a -> antesDeFora = null; pilha.addAll(0, a) } }
    val podeVoltar get() = gaveta != null || pilha.size > 1 || pilha.first() !is Tela.DeSecao || secao != Secao.INICIO
    fun voltar() {
        som(Som.VOLTAR)
        when {
            gaveta != null -> { gaveta = null; camada(tela).refocar() }
            pilha.size == 1 && pilha.first() !is Tela.DeSecao -> { saindo = true; sair() }
            pilha.size > 1 -> { rumo = -2; pilha.removeAt(pilha.lastIndex); camada(tela).refocar() }
            else -> ir(Secao.INICIO)
        }
    }
}

/** Onde uma lista parou: o primeiro item à vista e quanto dele já passou. Enquanto ela está na tela, pergunta a ela. */
class Lugar(private var parado: Pair<Int, Int> = 0 to 0) {
    private var vivo: (() -> Pair<Int, Int>)? = null
    private var subir: (() -> Unit)? = null
    val agora get() = vivo?.invoke() ?: parado
    /** Lista nova começa do começo, esteja ela na tela ou não. */
    fun doTopo() { parado = 0 to 0; subir?.invoke() }
    @Composable fun <E> usar(e: E, ler: (E) -> Pair<Int, Int>, topo: (E) -> Unit): E {
        DisposableEffect(this, e) {
            val f = { ler(e) }; val t = { topo(e) }; vivo = f; subir = t
            onDispose { parado = f(); if (vivo === f) { vivo = null; subir = null } }
        }
        return e
    }
}

/** O que as telas pedem; quem faz é a Activity. */
interface Acoes {
    fun jogar(id: String)
    /** A peça encaixou: agora o jogo abre de verdade. */
    fun abrirAgora(id: String)
    fun instalar(id: String)
    /** Instala ou atualiza o app de vários jogos inteiro, sem pôr jogo nenhum na biblioteca. */
    fun instalarApp(a: AppNaTela)
    fun cancelar(id: String)
    /** Abre a gaveta que pergunta o que sai. Um jogo de app de vários jogos só sai da biblioteca. */
    fun remover(id: String)
    fun removerApp(id: String)
    /** Pede ao Android o acesso à pasta; `aoTerminar` só recebe a que é mesmo a do jogo. */
    fun pedirPasta(p: app.ports.core.PastaDoJogo, aoTerminar: (android.net.Uri?) -> Unit)
    /** Uma pasta qualquer de jogo (a Ports, ou a que a recomp usa), aberta em `inicial`. `aoTerminar` recebe o caminho, ou nulo. */
    fun escolherPasta(inicial: String?, aoTerminar: (String?) -> Unit)
    fun pagina(url: String)
    fun atualizarTodos()
    fun recarregar()
    /** Entrar no site do SteamGridDB pra pegar a chave. */
    fun entrarNoSteamGrid()
}
val LocalAcoes = compositionLocalOf<Acoes> { error("Acoes não entregues") }
val LocalNav = compositionLocalOf<Navegacao> { error("Navegacao não entregue") }
/** Aparelho em pé: menu embaixo, uma coluna. */
val LocalEmPe = compositionLocalOf { false }
