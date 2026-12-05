package app.ports.launcher.ui

import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.asPaddingValues
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyGridScope
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import app.ports.core.Estado
import app.ports.core.JogoNaTela
import app.ports.core.Plataformas
import app.ports.core.PortNaTela
import app.ports.core.Quando
import app.ports.core.Titulo
import app.ports.launcher.R
import java.time.ZoneId

/** Lido várias vezes por item a cada desenho: calcula uma vez por nome. */
private val titulos = java.util.concurrent.ConcurrentHashMap<String, String>()
val PortNaTela.titulo: String get() = titulos.getOrPut(port.titulo) { Titulo.semParenteses(port.titulo) }
/** Nulo quando o catálogo não sabe o console: "Outros" não ajuda ninguém. */
val PortNaTela.console: String? get() = port.plataforma.takeIf { it != Plataformas.OUTROS }
/** Console e ano, o que houver: é o ano que separa jogos de mesmo nome. */
val PortNaTela.origem: String? get() = listOfNotNull(console, port.ano?.toString()).joinToString(", ").ifEmpty { null }
val PortNaTela.instalado: Boolean get() = versaoInstalada != null

/*
 * INÍCIO EM PÉ — feito pro polegar, e não a prateleira deitada em outra posição: em cima, o jogo da vez,
 * com a arte dele ocupando o alto da tela; embaixo, os outros instalados em grade. Um toque numa peça
 * já joga, e segurar abre as opções. Deitado é `InicioDeitado`.
 */
@Composable
fun InicioEmPe(d: Dados) {
    val nav = LocalNav.current
    val instalados = d.instalados
    // jogou outro: ele vira o jogo da vez, e a tela volta pro alto
    LaunchedEffect(instalados.firstOrNull()?.chave) { val p = instalados.firstOrNull()?.chave; if (nav.primeiraDaEstante != null && p != nav.primeiraDaEstante) { nav.destaque = p; nav.doTopo("inicio") }; nav.primeiraDaEstante = p }
    // quem estava em destaque deitado continua em destaque ao girar o aparelho
    val daVez = instalados.find { it.chave == nav.destaque } ?: instalados.firstOrNull()
    val outros = instalados.filter { it.chave != daVez?.chave }
    val atualizar = instalados.flatMap { it.fontes }.count { it.port.appMulti == null && it.estado == Estado.ATUALIZAR } + d.apps.count { it.atualizar }
    // com pouca coisa instalada, a tela já mostra por onde continuar
    val sugeridos = if (instalados.size < 5) d.sugeridos.filter { !it.principal.instalado }.take(if (instalados.isEmpty()) 12 else 6) else emptyList()
    val grade = nav.grade("inicio")
    LaunchedEffect(grade) { snapshotFlow { if (grade.firstVisibleItemIndex > 0) .9f else grade.firstVisibleItemScrollOffset / 900f }.collect { nav.subiu = it } }
    LazyVerticalGrid(
        GridCells.Fixed(3), Modifier.fillMaxSize(), grade, PaddingValues(18.dp, 14.dp + WindowInsets.safeDrawing.asPaddingValues().calculateTopPadding(), 18.dp, 36.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalArrangement = Arrangement.spacedBy(18.dp),
    ) {
        if (daVez != null) item("vez", { GridItemSpan(maxLineSpan) }) { DaVez(daVez, atualizar) }
        else item("alto", { GridItemSpan(maxLineSpan) }) { Row(Modifier.fillMaxWidth().heightIn(min = 50.dp), verticalAlignment = Alignment.CenterVertically) { Texto("Nada instalado", Tipo.titulo, Modifier.weight(1f)); Atalhos(0) } }
        if (outros.isNotEmpty()) {
            secao("outros", if (outros.size == 1) "Outro jogo" else "Outros jogos", outros.size)
            items(outros, key = { it.chave }) { j -> PecaPraJogar(j, Modifier.animateItem()) }
        }
        if (sugeridos.isNotEmpty()) {
            secao("sugeridos", if (instalados.isEmpty()) "Para começar" else "Para conhecer", null)
            items(sugeridos, key = { "s-${it.chave}" }) { j -> PecaPraJogar(j, Modifier.animateItem()) }
            item("descobrir", { GridItemSpan(maxLineSpan) }) { BotaoTexto("Ver os ${d.jogos.size} jogos", "descobrir", Modifier.fillMaxWidth(), icone = R.drawable.ph_compass) { nav.ir(Secao.DESCOBRIR) } }
        }
    }
}

private fun LazyGridScope.secao(chave: String, nome: String, n: Int?) = item(chave, { GridItemSpan(maxLineSpan) }) {
    Row(Modifier.padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(9.dp)) { Texto(nome, Tipo.secao, Modifier.alignByBaseline()); if (n != null) Texto("$n", Tipo.corpo, Modifier.alignByBaseline(), cor = cores.texto2) }
}

@Composable
private fun Atalhos(atualizar: Int) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        if (atualizar > 0) BotaoIcone(R.drawable.ph_arrows_clockwise, "Atualizar $atualizar", "at-todas", conta = atualizar, reserva = "jogar") { acoes.atualizarTodos() }
        BotaoIcone(R.drawable.ph_magnifying_glass, "Buscar", "buscar") { nav.abrir(Tela.Busca) }
    }
}

/** O último que se jogou, pronto pra continuar. A peça começa no alto da tela, com os atalhos ao lado: sobra lugar pros outros jogos. */
@Composable
private fun DaVez(j: JogoNaTela, atualizar: Int) {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    val p = j.principal
    Column(verticalArrangement = Arrangement.spacedBy(18.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(28.dp), verticalAlignment = Alignment.Bottom) {
            Objeto(p.port, 158.dp, destaque = true, origem = true)
            Column(Modifier.weight(1f).heightIn(min = 197.dp), verticalArrangement = Arrangement.SpaceBetween) {
                Box(Modifier.fillMaxWidth(), contentAlignment = Alignment.TopEnd) { Atalhos(atualizar) }
                Column(Modifier.padding(top = 12.dp, bottom = 4.dp), verticalArrangement = Arrangement.spacedBy(7.dp)) {
                    Titulo(p, 66.dp, if (p.titulo.length > 22) Tipo.subtitulo else Tipo.titulo, linhas = 4)
                    p.origem?.let { Texto(it, Tipo.corpo, cor = cores.texto2, linhas = 1) }
                    repo.jogadoEm(p.port.id).takeIf { it > 0 }?.let { Texto(Quando.jogado(it, System.currentTimeMillis(), ZoneId.systemDefault()), Tipo.miudo, cor = cores.texto2, linhas = 1) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AcaoPrincipal(p, "jogar", Modifier.weight(1f).heightIn(min = 56.dp), inicial = true)
            BotaoIcone(R.drawable.ph_info, "Detalhes", "detalhes", Modifier.size(56.dp)) { nav.abrir(Tela.DoJogo(j.chave)) }
            BotaoIcone(R.drawable.ph_dots_three, "Opções", "mais", Modifier.size(56.dp)) { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }
        }
    }
}

/** Instalado, um toque joga; o triângulo na peça avisa. Os outros abrem a página. */
@Composable
private fun PecaPraJogar(j: JogoNaTela, modifier: Modifier) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val p = j.principal
    Column(
        modifier.fillMaxWidth().apertavel(
            "peca-${j.chave}", raio = 16.dp, folga = 2.dp, rotulo = if (p.instalado) "Jogar ${p.titulo}" else p.titulo, aoSegurar = { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) },
        ) { if (p.instalado && p.progresso == null) acoes.jogar(p.port.id) else nav.abrir(Tela.DoJogo(j.chave)) }.padding(vertical = 4.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Objeto(p.port, 100.dp, origem = p.instalado)
            when {
                p.progresso != null -> Box(Modifier.align(Alignment.BottomCenter).padding(bottom = 8.dp).relevo(11.dp, cores.sobeAlto, cores.sobe, 5.dp).padding(10.dp, 5.dp)) { Texto(if (p.progresso!! < 100) "${p.progresso}%" else "Instalando", Tipo.miudoForte, linhas = 1) }
                p.instalado -> Box(Modifier.offset(3.dp, 3.dp).size(32.dp).relevo(16.dp, cores.primAlto, cores.prim, 5.dp), contentAlignment = Alignment.Center) { Icone(R.drawable.ph_play_fill, 15.dp, cores.naPrim) }
                else -> p.selo?.let { v -> Box(Modifier.offset(3.dp, 3.dp).size(30.dp).relevo(15.dp, cores.sobeAlto, cores.sobe, 5.dp), contentAlignment = Alignment.Center) { Icone(iconeDe(v.situacao), 18.dp, cores.de(v.situacao)) } }
            }
            if (p.instalado && p.port.appMulti == null && p.estado == Estado.ATUALIZAR) Box(Modifier.align(Alignment.TopEnd).offset(3.dp, (-3).dp).size(26.dp).relevo(13.dp, cores.sobeAlto, cores.sobe, 5.dp), contentAlignment = Alignment.Center) { Icone(R.drawable.ph_arrows_clockwise, 15.dp, cores.bom) }
        }
        Texto(p.titulo, Tipo.miudoForte, Modifier.padding(top = 11.dp), linhas = 2, alinhar = TextAlign.Center)
        p.console?.let { Texto(it, Tipo.trilho.copy(fontWeight = Tipo.miudo.fontWeight), Modifier.padding(top = 2.dp), cor = cores.texto2, linhas = 1) }
    }
}
