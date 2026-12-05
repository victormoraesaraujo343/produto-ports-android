package app.ports.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.horizontalScroll
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.GridItemSpan
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.ports.core.JogoNaTela
import app.ports.core.Situacao
import app.ports.launcher.R
import app.ports.launcher.dados.AppNaTela

/** O que o projeto diz que dá pra jogar e o que o jogador já viu funcionar. */
fun funciona(j: JogoNaTela) = j.principal.selo?.situacao.let { it == Situacao.FUNCIONA || it == Situacao.DEVE_FUNCIONAR }

fun filtrados(d: Dados, nav: Navegacao) = d.sugeridos.filter { j -> (nav.filtro != FiltroLista.FUNCIONA || funciona(j)) && (nav.console == null || j.fontes.any { it.port.plataforma == nav.console }) }

/** Em pé: filtros em linha e uma coluna de cartões. Deitado é `DescobrirDeitado`. */
@Composable
fun DescobrirEmPe(d: Dados) {
    val nav = LocalNav.current
    val lista = remember(d, nav.filtro, nav.console) { filtrados(d, nav) }
    val folga = PaddingValues(18.dp, 12.dp, 18.dp, 30.dp)
    Column(Modifier.fillMaxSize().padding(top = 20.dp)) {
        Busca(Modifier.fillMaxWidth().padding(horizontal = 18.dp))
        Row(Modifier.horizontalScroll(rememberScrollState()).padding(18.dp, 8.dp, 18.dp, 0.dp), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            Filtro("Todos", "f-todos", nav.filtro == FiltroLista.TODOS) { nav.filtrar(FiltroLista.TODOS) }
            Filtro("Deve funcionar", "f-funciona", nav.filtro == FiltroLista.FUNCIONA) { nav.filtrar(FiltroLista.FUNCIONA) }
            Filtro("Vários jogos", "f-varios", nav.filtro == FiltroLista.VARIOS) { nav.filtrar(FiltroLista.VARIOS) }
            Filtro(nav.console ?: "Console", "f-console", nav.console != null, R.drawable.ph_caret_down) { nav.mostrar(Gaveta.Consoles) }
        }
        if (nav.filtro == FiltroLista.VARIOS) LazyVerticalGrid(GridCells.Fixed(1), state = nav.grade("varios"), contentPadding = folga, verticalArrangement = Arrangement.spacedBy(12.dp)) { items(d.apps, key = { it.id }) { a -> CartaoApp(a, a == d.apps.first()) } }
        else if (lista.isEmpty()) Vazio(R.drawable.ph_magnifying_glass_duotone, "Nada com esses filtros", Modifier.fillMaxSize()) { BotaoTexto("Limpar filtros", "limpar", inicial = true) { nav.filtrar(FiltroLista.TODOS, null) } }
        else LazyVerticalGrid(GridCells.Fixed(1), state = nav.grade("jogos"), contentPadding = folga, verticalArrangement = Arrangement.spacedBy(12.dp)) { items(lista, key = { it.chave }) { j -> CartaoJogo(j, "j-${j.chave}", j == lista.first()) } }
    }
}

@Composable
private fun Busca(modifier: Modifier) {
    val nav = LocalNav.current
    Row(
        modifier.height(52.dp).apertavel("busca") { nav.abrir(Tela.Busca) }.cavado().padding(horizontal = 14.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically,
    ) { Icone(R.drawable.ph_magnifying_glass, 22.dp, cores.texto2); Texto("Buscar", Tipo.corpo, Modifier.weight(1f), cor = cores.texto2, linhas = 1); Glifo(Botao.X, cor = cores.texto2) }
}

@Composable
fun CartaoJogo(j: JogoNaTela, foco: String, inicial: Boolean = false) {
    val nav = LocalNav.current
    val p = j.principal
    Row(
        Modifier.fillMaxWidth().heightIn(min = 88.dp).apertavel(foco, inicial, raio = 20.dp, folga = 0.dp, aoSegurar = { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }) { nav.abrir(Tela.DoJogo(j.chave)) }.relevo().padding(12.dp, 9.dp, 16.dp, 9.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Objeto(p.port, 56.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(p.titulo, Tipo.forte, linhas = 1)
            p.origem?.let { Texto(it, Tipo.miudo, cor = cores.texto2, linhas = 1) }
            EtiquetaDoSelo(p.selo)
        }
        if (p.progresso != null) Texto("${p.progresso}%", Tipo.miudo, cor = cores.texto2)
        else if (p.instalado) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { Icone(R.drawable.ph_check, 16.dp, cores.texto2); Texto("Instalado", Tipo.miudo, cor = cores.texto2) }
    }
}

/** O que pesa pra todos os jogos de um app de vários jogos: o aparelho não atende, ou falta memória. Cada jogo tem o próprio selo lá dentro. */
@Composable
fun oQueSaberDoApp(a: AppNaTela): Pair<Color, String>? = a.jogos.firstOrNull()?.let { p -> p.selo?.takeIf { it.impede }?.motivo?.let { cores.ruim to it } ?: p.aviso?.let { cores.meio to it } }

@Composable
fun CartaoApp(a: AppNaTela, inicial: Boolean) {
    val nav = LocalNav.current
    Row(
        Modifier.fillMaxWidth().heightIn(min = 88.dp).apertavel("app-${a.id}", inicial, raio = 20.dp, folga = 0.dp) { nav.abrir(Tela.DoApp(a.id)) }.relevo().padding(14.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
    ) {
        Box(Modifier.size(56.dp).relevo(14.dp, cores.sobeAlto, cores.sobe, 5.dp), contentAlignment = Alignment.Center) { Icone(R.drawable.ph_stack_duotone, 32.dp) }
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
            Texto(a.nome, Tipo.forte, linhas = 1)
            Texto("${a.jogos.size} jogos de ${a.plataforma.removePrefix("Nintendo ")}", Tipo.miudo, cor = cores.texto2, linhas = 1)
            oQueSaberDoApp(a)?.let { (cor, t) -> Texto(t, Tipo.miudo, cor = cor, linhas = 2) }
        }
        if (a.instalado) Icone(R.drawable.ph_check, 18.dp, cores.texto2)
    }
}

@Composable
fun TelaApp(a: AppNaTela, d: Dados) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val emPe = LocalEmPe.current
    val primeiro = a.jogos.firstOrNull() ?: return
    val jogos = remember(a, d) { a.jogos.mapNotNull { d.jogoDe(it.port.id) }.distinctBy { it.chave } }
    Box(Modifier.fillMaxSize()) {
        LazyVerticalGrid(
            GridCells.Fixed(if (emPe) 1 else 2), state = nav.grade("app-${a.id}"), contentPadding = PaddingValues(if (emPe) 18.dp else MargemLado, 22.dp, if (emPe) 18.dp else MargemLado, 60.dp),
            horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp),
        ) {
            item(span = { GridItemSpan(maxLineSpan) }) {
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                        BotaoIcone(R.drawable.ph_arrow_left, "Voltar", "voltar") { nav.voltar() }
                        Column(Modifier.weight(1f)) { Texto(a.nome, Tipo.titulo, linhas = 1); oQueSaberDoApp(a)?.let { (cor, t) -> Texto(t, Tipo.corpo, cor = cor) } }
                        if (!emPe) BotoesDoApp(a, primeiro, acoes)
                    }
                    if (emPe) Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BotoesDoApp(a, primeiro, acoes) }
                }
            }
            items(jogos, key = { it.chave }) { j -> CartaoJogo(j, "j-${j.chave}", j == jogos.first()) }
        }
        RodapeDicas(Botao.A to "Abrir", Botao.B to "Voltar")
    }
}

@Composable
private fun BotoesDoApp(a: AppNaTela, primeiro: app.ports.core.PortNaTela, acoes: Acoes) {
    when {
        a.progresso != null -> { BarraDownload(if (a.progresso < 100) "Baixando" else "Instalando", a.progresso, Modifier.width(240.dp)); BotaoIcone(R.drawable.ph_x, "Cancelar", "instalar") { acoes.cancelar(primeiro.port.id) } }
        !a.instalavel -> BotaoTexto("Página do projeto", "pagina", icone = R.drawable.ph_arrow_square_out) { acoes.pagina(a.pagina) }
        else -> {
            if (!a.instalado || a.atualizar) BotaoTexto(if (a.instalado) "Atualizar" else "Instalar, ${a.tamanho}", "instalar", estilo = Estilo.PRIMARIO, icone = R.drawable.ph_download_simple) { acoes.instalarApp(a) }
            BotaoIcone(R.drawable.ph_github_logo, "GitHub", "github") { acoes.pagina(a.pagina) }
            if (a.instalado) BotaoIcone(R.drawable.ph_trash, "Desinstalar", "remover", reserva = "instalar") { acoes.removerApp(a.id) }
        }
    }
}
