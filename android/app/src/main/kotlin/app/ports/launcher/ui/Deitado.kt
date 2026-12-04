package app.ports.launcher.ui

import android.content.BroadcastReceiver
import android.content.Context
import android.content.Intent
import android.content.IntentFilter
import android.os.BatteryManager
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.gestures.snapping.rememberSnapFlingBehavior
import androidx.compose.foundation.gestures.snapping.SnapPosition
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.items
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ports.core.Estado
import app.ports.core.JogoNaTela
import app.ports.core.Nivel
import app.ports.core.PortNaTela
import app.ports.core.Tamanhos
import app.ports.launcher.R
import app.ports.launcher.dados.AppNaTela
import kotlinx.coroutines.delay
import java.time.LocalTime
import java.time.format.DateTimeFormatter

/* DEITADO — o app como console. Uma barra fina em cima (seções, relógio, bateria),
   o conteúdo no meio e as dicas do controle embaixo. Nada aqui é a versão em pé
   esticada: cada seção tem a própria composição. Altura de projeto: 500. */

val MargemLado = 34.dp
private val AlturaBarra = 58.dp

/* ------------------------------------------------------------ barra de cima */
@Composable
fun BarraDeCima(nav: Navegacao, d: Dados?) {
    val c = cores
    val atualizar = d?.let { it.instalados.flatMap { j -> j.fontes }.count { p -> p.port.appMulti == null && p.estado == Estado.ATUALIZAR } + it.apps.count { a -> a.atualizar } } ?: 0
    Row(Modifier.fillMaxWidth().height(AlturaBarra).padding(horizontal = MargemLado), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp)) {
        Glifo(Botao.L, 30.dp, c.texto2)
        val lugares = remember { mutableStateMapOf<Secao, Pair<Int, Int>>() }
        val dens = LocalDensity.current
        Box(Modifier.rebaixo(23.dp).padding(4.dp)) {
            lugares[nav.secao]?.let { (x, l) ->
                val px by animateDpAsState(with(dens) { x.toDp() }, spring(.78f, 420f), label = "abaX")
                val pl by animateDpAsState(with(dens) { l.toDp() }, spring(.78f, 420f), label = "abaL")
                Box(Modifier.offset(x = px).size(pl, 38.dp).placa(c.sobe, 19.dp, .25f))
            }
            Row {
                Secao.entries.forEach { s ->
                    val ativa = s == nav.secao
                    Row(
                        Modifier.onGloballyPositioned { lugares[s] = it.positionInParent().x.toInt() to it.size.width }.height(38.dp)
                            .apertavel("s-${s.name}", raio = 19.dp, folga = 0.dp, papel = Role.Tab, selecionado = ativa, lembrar = false) { nav.ir(s) }.padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
                    ) { Icone(if (ativa) s.iconeAtivo else s.icone, 19.dp, if (ativa) c.texto else c.texto2); Texto(s.nome, Tipo.corpo.copy(fontWeight = Tipo.forte.fontWeight), cor = if (ativa) c.texto else c.texto2, linhas = 1) }
                }
            }
        }
        Glifo(Botao.R, 30.dp, c.texto2)
        Spacer(Modifier.weight(1f))
        if (atualizar > 0 && nav.secao != Secao.BIBLIOTECA) Row(
            Modifier.height(40.dp).apertavel("barra-atualizar", raio = 20.dp, folga = 0.dp, rotulo = "$atualizar atualizações", lembrar = false) { nav.ir(Secao.BIBLIOTECA) }.padding(horizontal = 12.dp),
            horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
        ) { Icone(R.drawable.ph_arrows_clockwise, 18.dp, c.bom); Texto("$atualizar", Tipo.forte, cor = c.bom) }
        Box(Modifier.size(44.dp).apertavel("barra-buscar", raio = 22.dp, folga = 0.dp, rotulo = "Buscar", lembrar = false) { nav.abrir(Tela.Busca) }, contentAlignment = Alignment.Center) { Icone(R.drawable.ph_magnifying_glass, 21.dp, c.texto2) }
        Relogio()
    }
}

@Composable
private fun Relogio() {
    val ctx = LocalContext.current
    var hora by remember { mutableStateOf("") }
    var bateria by remember { mutableIntStateOf(-1) }
    var carregando by remember { mutableStateOf(false) }
    DisposableEffect(Unit) {
        val r = object : BroadcastReceiver() {
            override fun onReceive(c: Context, i: Intent) {
                if (i.action == Intent.ACTION_BATTERY_CHANGED) { bateria = i.getIntExtra(BatteryManager.EXTRA_LEVEL, 0) * 100 / i.getIntExtra(BatteryManager.EXTRA_SCALE, 100).coerceAtLeast(1); carregando = i.getIntExtra(BatteryManager.EXTRA_PLUGGED, 0) != 0 }
                hora = LocalTime.now().format(DateTimeFormatter.ofPattern("HH:mm"))
            }
        }
        ctx.registerReceiver(r, IntentFilter().apply { addAction(Intent.ACTION_BATTERY_CHANGED); addAction(Intent.ACTION_TIME_TICK); addAction(Intent.ACTION_TIME_CHANGED) })
        onDispose { ctx.unregisterReceiver(r) }
    }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        Texto(hora, Tipo.forte.copy(fontFeatureSettings = "tnum"))
        if (bateria >= 0) Row(horizontalArrangement = Arrangement.spacedBy(5.dp), verticalAlignment = Alignment.CenterVertically) { Pilha(bateria, carregando); Texto("$bateria%", Tipo.miudo.copy(fontFeatureSettings = "tnum"), cor = cores.texto2) }
    }
}

@Composable
private fun Pilha(nivel: Int, carregando: Boolean) {
    val c = cores
    val cor = if (carregando) c.bom else if (nivel <= 15) c.ruim else c.texto2
    androidx.compose.foundation.Canvas(Modifier.size(24.dp, 12.dp)) {
        val e = 1.4.dp.toPx(); val w = size.width - 3.dp.toPx(); val r = androidx.compose.ui.geometry.CornerRadius(3.2.dp.toPx())
        drawRoundRect(c.texto2, androidx.compose.ui.geometry.Offset(e / 2, e / 2), androidx.compose.ui.geometry.Size(w - e, size.height - e), r, androidx.compose.ui.graphics.drawscope.Stroke(e))
        val f = e + 1.4.dp.toPx(); drawRoundRect(cor, androidx.compose.ui.geometry.Offset(f, f), androidx.compose.ui.geometry.Size((w - 2 * f) * (nivel / 100f).coerceIn(.06f, 1f), size.height - 2 * f), androidx.compose.ui.geometry.CornerRadius(1.6.dp.toPx()))
        drawRoundRect(c.texto2, androidx.compose.ui.geometry.Offset(w + .8.dp.toPx(), size.height * .3f), androidx.compose.ui.geometry.Size(1.8.dp.toPx(), size.height * .4f), androidx.compose.ui.geometry.CornerRadius(1.dp.toPx()))
    }
}

/** Faixa de baixo. Some no toque, e o conteúdo ganha o espaço. */
@Composable
fun BarraDeDicas(vararg itens: Pair<Botao, String>, antes: @Composable () -> Unit = {}) {
    if (!comControle) return
    Row(Modifier.fillMaxWidth().height(46.dp).padding(horizontal = MargemLado), verticalAlignment = Alignment.CenterVertically) { Box(Modifier.weight(1f)) { antes() }; Dicas(*itens) }
}

/* ------------------------------------------------------------ descobrir: consoles à esquerda, jogos em grade */
@Composable
fun DescobrirDeitado(d: Dados) {
    val nav = LocalNav.current
    val lista = remember(d, nav.filtro, nav.console) { filtrados(d, nav) }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth().desbota()) {
            LazyColumn(Modifier.width(204.dp).fillMaxHeight(), nav.lista("filtros"), contentPadding = PaddingValues(MargemLado - 12.dp, 4.dp, 12.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                item { FiltroLateral("Todos", "f-todos", nav.filtro == FiltroLista.TODOS && nav.console == null, d.jogos.size) { nav.filtrar(FiltroLista.TODOS, null) } }
                item { FiltroLateral("Vale a pena", "f-vale", nav.filtro == FiltroLista.VALE, d.jogos.count { it.principal.veredito?.nivel == Nivel.VALE }) { nav.filtrar(FiltroLista.VALE, null) } }
                item { FiltroLateral("Vários jogos", "f-varios", nav.filtro == FiltroLista.VARIOS, d.apps.size) { nav.filtrar(FiltroLista.VARIOS, null) } }
                item { Box(Modifier.padding(12.dp, 8.dp)) { FioHorizontal() } }
                items(d.consoles, key = { it.first }) { (nome, n) -> FiltroLateral(nome, "c-$nome", nav.console == nome, n) { nav.filtrar(FiltroLista.TODOS, nome) } }
            }
            if (nav.filtro == FiltroLista.VARIOS) LazyVerticalGrid(GridCells.Fixed(2), Modifier.weight(1f), nav.grade("varios"), PaddingValues(8.dp, 8.dp, MargemLado, 20.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(d.apps, key = { it.id }) { a -> CartaoApp(a, a == d.apps.first()) } }
            else if (lista.isEmpty()) Vazio(R.drawable.ph_magnifying_glass_duotone, "Nada com esses filtros", Modifier.weight(1f).fillMaxHeight())
            else LazyVerticalGrid(GridCells.Fixed(5), Modifier.weight(1f), nav.grade("jogos"), PaddingValues(4.dp, 4.dp, MargemLado - 8.dp, 24.dp), horizontalArrangement = Arrangement.spacedBy(2.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
                items(lista, key = { it.chave }) { j -> PecaNaGrade(j, j == lista.first(), Modifier.animateItem()) }
            }
        }
        // o nome inteiro de quem está em foco: na grade ele não cabe
        val foco = focoDaTela()?.takeIf { it.startsWith("j-") }?.let { d.jogo(it.removePrefix("j-")) }
        BarraDeDicas(Botao.A to "Abrir", Botao.X to "Buscar", Botao.MENU to "Opções") { foco?.principal?.let { p -> Row(horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) { Texto(p.titulo, Tipo.forte, Modifier.weight(1f, fill = false), linhas = 1); p.origem?.let { Texto(it, Tipo.miudo, cor = cores.texto2, linhas = 1) } } } }
    }
}

@Composable
private fun FiltroLateral(nome: String, foco: String, ativo: Boolean, n: Int, aoApertar: () -> Unit) = Row(
    Modifier.fillMaxWidth().height(46.dp).apertavel(foco, raio = 13.dp, folga = 0.dp, papel = Role.Tab, selecionado = ativo, aoApertar = aoApertar).then(if (ativo) Modifier.placa(cores.sobe, 13.dp, .25f) else Modifier).padding(horizontal = 13.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp),
) { Texto(nome, Tipo.corpo.copy(fontWeight = Tipo.forte.fontWeight), Modifier.weight(1f), cor = if (ativo) cores.texto else cores.texto2, linhas = 1); Texto("$n", Tipo.miudo.copy(fontFeatureSettings = "tnum"), cor = cores.texto2) }

@Composable
fun PecaNaGrade(j: JogoNaTela, inicial: Boolean, modifier: Modifier = Modifier) {
    val nav = LocalNav.current
    val p = j.principal
    val foco = "j-${j.chave}"
    val focado = focoDaTela() == foco && comControle
    Column(
        modifier.fillMaxWidth().apertavel(foco, inicial, raio = 18.dp, rotulo = "${p.titulo}, ${p.veredito?.rotulo.orEmpty()}", folga = (-3).dp, aoSegurar = { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }) { nav.abrir(Tela.DoJogo(j.chave)) }.padding(8.dp, 10.dp, 8.dp, 9.dp),
        horizontalAlignment = Alignment.CenterHorizontally,
    ) {
        Box(contentAlignment = Alignment.BottomEnd) {
            Objeto(p.port, 94.dp, destaque = focado)
            // o veredito fica na peça: ícone com cor; a palavra vem no foco e na página do jogo
            p.veredito?.let { v -> Box(Modifier.offset(6.dp, 5.dp).placa(cores.sobe, 14.dp, .5f).padding(5.dp)) { Icone(iconeDe(v.nivel), 18.dp, cores.de(v.nivel)) } }
            if (p.instalado) Box(Modifier.align(Alignment.TopEnd).offset(6.dp, (-4).dp).placa(cores.prim, 12.dp, .4f).padding(4.dp)) { Icone(R.drawable.ph_check, 14.dp, cores.naPrim) }
        }
        Texto(p.titulo, Tipo.miudo.copy(fontWeight = Tipo.forte.fontWeight), Modifier.padding(top = 9.dp), linhas = 1)
        Texto(p.console ?: p.port.ano?.toString().orEmpty(), Tipo.trilho.copy(fontWeight = Tipo.miudo.fontWeight), cor = cores.texto2, linhas = 1)
    }
}

/* ------------------------------------------------------------ biblioteca: lista à esquerda, ficha à direita */
@Composable
fun BibliotecaDeitada(d: Dados) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val repo = LocalRepositorio.current
    val recomps = d.instalados.flatMap { j -> j.fontes.filter { it.instalado }.map { j to it } }
    val apps = d.apps.filter { it.instalado }
    if (recomps.isEmpty() && apps.isEmpty()) return Vazio(R.drawable.ph_package_duotone, "Nada instalado", Modifier.fillMaxSize()) { BotaoTexto("Descobrir", "descobrir", estilo = Estilo.PRIMARIO, inicial = true) { nav.ir(Secao.DESCOBRIR) } }
    val n = recomps.count { it.second.port.appMulti == null && it.second.estado == Estado.ATUALIZAR } + apps.count { it.atualizar }
    // a ficha acompanha a linha em foco e continua nela quando o foco vai pros botões
    var id by remember { mutableStateOf(recomps.firstOrNull()?.second?.port?.id ?: apps.first().id) }
    val par = recomps.find { it.second.port.id == id }; val app = apps.find { it.id == id }
    if (par == null && app == null) LaunchedEffect(recomps.size, apps.size) { id = recomps.firstOrNull()?.second?.port?.id ?: apps.first().id }
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth().padding(end = MargemLado), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.weight(1f)) {
                Row(Modifier.fillMaxWidth().height(52.dp).padding(start = MargemLado), verticalAlignment = Alignment.CenterVertically) {
                    Texto("${Tamanhos.formatar(repo.livre()).replace('.', ',')} livres", Tipo.corpo, Modifier.weight(1f), cor = cores.texto2)
                    if (n > 0) BotaoTexto("Atualizar $n", "todas", icone = R.drawable.ph_arrows_clockwise) { acoes.atualizarTodos() }
                }
                LazyColumn(state = nav.lista("biblioteca"), contentPadding = PaddingValues(MargemLado - 10.dp, 6.dp, 4.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                    items(recomps, key = { it.second.port.id }) { (j, p) ->
                        LinhaDaLista("b-${p.port.id}", p.port.id == id, p == recomps.first().second, { id = p.port.id }, { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }, Modifier.animateItem(), { if (it) acoes.jogar(p.port.id) else id = p.port.id }) {
                            Objeto(p.port, 42.dp)
                            Column(Modifier.weight(1f)) { Texto(p.titulo, Tipo.forte, linhas = 1); Texto(p.port.appMulti?.nome ?: p.port.nomePort, Tipo.miudo, cor = cores.texto2, linhas = 1) }
                            if (p.progresso != null) Texto(if (p.progresso!! < 100) "${p.progresso}%" else "Instalando", Tipo.miudo, cor = cores.bom) else if (p.port.appMulti == null && p.estado == Estado.ATUALIZAR) Icone(R.drawable.ph_arrows_clockwise, 19.dp, cores.bom)
                        }
                    }
                    items(apps, key = { "app-${it.id}" }) { a ->
                        LinhaDaLista("b-${a.id}", a.id == id, recomps.isEmpty() && a == apps.first(), { id = a.id }, null, Modifier.animateItem(), { if (it) nav.abrir(Tela.DoApp(a.id)) else id = a.id }) {
                            Box(Modifier.size(42.dp, 52.dp).placa(cores.sobe, 11.dp, .3f), contentAlignment = Alignment.Center) { Icone(R.drawable.ph_stack_duotone, 25.dp) }
                            Column(Modifier.weight(1f)) { Texto(a.nome, Tipo.forte, linhas = 1); Texto("App de vários jogos", Tipo.miudo, cor = cores.texto2, linhas = 1) }
                            if (a.progresso != null) Texto("${a.progresso}%", Tipo.miudo, cor = cores.bom) else if (a.atualizar) Icone(R.drawable.ph_arrows_clockwise, 19.dp, cores.bom)
                        }
                    }
                }
            }
            Box(Modifier.width(372.dp).fillMaxHeight().padding(bottom = if (comControle) 0.dp else 18.dp).placa(nivel = .7f).padding(20.dp)) {
                AnimatedContent(id, transitionSpec = { fadeIn(tween(180, 30)) togetherWith fadeOut(tween(80)) }, label = "ficha") { qual -> recomps.find { it.second.port.id == qual }?.let { (j, p) -> FichaDaRecomp(j, p) } ?: apps.find { it.id == qual }?.let { FichaDoApp(it) } }
            }
        }
        BarraDeDicas(Botao.A to "Jogar", Botao.Y to "Detalhes", Botao.MENU to "Opções")
    }
}

/** `aoAgir(true)`: já estava escolhida (ou é controle), então age; senão só mostra a ficha. */
@Composable
private fun LinhaDaLista(foco: String, escolhida: Boolean, inicial: Boolean, aoFocar: () -> Unit, aoSegurar: (() -> Unit)?, modifier: Modifier, aoAgir: (Boolean) -> Unit, conteudo: @Composable RowScope.() -> Unit) {
    val controle = comControle
    Row(
        modifier.fillMaxWidth().apertavel(foco, inicial, raio = 16.dp, folga = 0.dp, aoFocar = aoFocar, aoSegurar = aoSegurar) { aoAgir(controle || escolhida) }.then(if (escolhida) Modifier.placa(cores.sobe, 16.dp, .25f) else Modifier).padding(10.dp, 8.dp, 16.dp, 8.dp),
        horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically, content = conteudo,
    )
}

@Composable
private fun FichaDaRecomp(j: JogoNaTela, p: PortNaTela) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val agora = System.currentTimeMillis()
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp)) {
            Objeto(p.port, 112.dp, destaque = true, origem = true)
            Column(Modifier.weight(1f).padding(top = 6.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
                Texto(p.titulo, Tipo.subtitulo, linhas = 3)
                p.origem?.let { Texto(it, Tipo.corpo, cor = cores.texto2, linhas = 1) }
                SeloVeredito(p.veredito)
            }
        }
        val fatos = listOfNotNull(
            "Versão" to p.versaoInstalada.orEmpty(), if (p.port.appMulti == null) "Tamanho" to p.port.tamanho.replace('.', ',') else null,
            LocalRepositorio.current.jogadoEm(p.port.id).takeIf { it > 0 }?.let { "Última vez" to app.ports.core.Quando.jogado(it, agora, java.time.ZoneId.systemDefault()).removePrefix("Jogado ").replaceFirstChar { c -> c.uppercase() } },
        )
        Column(verticalArrangement = Arrangement.spacedBy(5.dp)) { fatos.forEach { (a, b) -> Row { Texto(a, Tipo.corpo, Modifier.weight(1f), cor = cores.texto2); Texto(b, Tipo.corpo.copy(fontWeight = Tipo.forte.fontWeight), linhas = 1) } } }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            AcaoPrincipal(p, "f-jogar", Modifier.weight(1f))
            if (p.port.appMulti == null && p.estado == Estado.ATUALIZAR) BotaoIcone(R.drawable.ph_arrows_clockwise, "Atualizar", "f-atualizar", reserva = "f-jogar") { acoes.instalar(p.port.id) }
            BotaoIcone(R.drawable.ph_info, "Detalhes", "f-detalhes") { nav.escolhas[j.chave] = p.port.id; nav.abrir(Tela.DoJogo(j.chave)) }
            BotaoIcone(R.drawable.ph_trash, if (p.port.appMulti == null) "Desinstalar" else "Tirar da biblioteca", "f-remover", reserva = "b-${p.port.id}") { acoes.remover(p.port.id) }
        }
    }
}

@Composable
private fun FichaDoApp(a: AppNaTela) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    Column(Modifier.fillMaxSize(), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(84.dp).placa(cores.sobe, 20.dp, .4f), contentAlignment = Alignment.Center) { Icone(R.drawable.ph_stack_duotone, 46.dp) }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) { Texto(a.nome, Tipo.subtitulo, linhas = 2); Texto("${a.jogos.size} jogos, ${a.tamanho.replace('.', ',')}", Tipo.corpo, cor = cores.texto2); SeloVeredito(vereditoDoApp(a)) }
        }
        Spacer(Modifier.weight(1f))
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            BotaoTexto("Ver os jogos", "f-jogar", Modifier.weight(1f), Estilo.PRIMARIO) { nav.abrir(Tela.DoApp(a.id)) }
            if (a.atualizar) BotaoIcone(R.drawable.ph_arrows_clockwise, "Atualizar", "f-atualizar", reserva = "f-jogar") { acoes.instalarApp(a) }
            BotaoIcone(R.drawable.ph_trash, "Desinstalar", "f-remover", reserva = "b-${a.id}") { acoes.removerApp(a.id) }
        }
    }
}

/* ------------------------------------------------------------ ajustes: grupos à esquerda, opções à direita */
@Composable
fun AjustesDeitado(d: Dados?) {
    val nav = LocalNav.current
    val grupos = gruposDeAjustes(d)
    Column(Modifier.fillMaxSize()) {
        Row(Modifier.weight(1f).fillMaxWidth().padding(end = MargemLado), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
            Column(Modifier.width(250.dp).padding(start = MargemLado - 12.dp, top = 6.dp), verticalArrangement = Arrangement.spacedBy(3.dp)) {
                grupos.forEachIndexed { i, g ->
                    val ativo = i == nav.ajuste
                    Row(
                        Modifier.fillMaxWidth().height(54.dp).apertavel("g-$i", inicial = i == nav.ajuste, raio = 16.dp, folga = 0.dp, papel = Role.Tab, selecionado = ativo, aoFocar = { nav.ajuste = i }) { nav.ajuste = i }.then(if (ativo) Modifier.placa(cores.sobe, 16.dp, .25f) else Modifier).padding(horizontal = 14.dp),
                        horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically,
                    ) { Icone(g.icone, 24.dp, if (ativo) cores.texto else cores.texto2); Texto(g.nome, Tipo.forte, cor = if (ativo) cores.texto else cores.texto2, linhas = 1) }
                }
            }
            Box(Modifier.weight(1f).fillMaxHeight().padding(bottom = if (comControle) 0.dp else 18.dp).placa(nivel = .7f)) {
                AnimatedContent(nav.ajuste.coerceIn(grupos.indices), transitionSpec = { (fadeIn(tween(180, 30)) + slideInVertically(tween(220)) { it / 24 }) togetherWith fadeOut(tween(80)) }, label = "ajuste") { i ->
                    LazyColumn(Modifier.fillMaxSize(), rememberLazyListState(), PaddingValues(12.dp, 12.dp, 12.dp, 16.dp), verticalArrangement = Arrangement.spacedBy(2.dp)) { items(grupos[i].itens.size) { grupos[i].itens[it]() } }
                }
            }
        }
        BarraDeDicas(Botao.A to "Mudar")
    }
}
