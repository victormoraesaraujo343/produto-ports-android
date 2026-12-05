package app.ports.launcher.ui

import androidx.compose.ui.platform.LocalConfiguration
import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.AnimatedVisibility
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.scaleIn
import androidx.compose.animation.scaleOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideInVertically
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.slideOutVertically
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ports.core.Formas
import app.ports.core.Jogos
import app.ports.launcher.R
import app.ports.launcher.dados.EstadoCatalogo

private val Sai = CubicBezierEasing(.16f, 1f, .3f, 1f)

/** O app inteiro: ambiente, moldura da posição, tela, gaveta, encaixe e aviso. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Moldura(nav: Navegacao, estado: EstadoCatalogo, d: Dados?, aviso: String?, avisoBom: Boolean, semAnimacao: Boolean) {
    val foco = LocalFocusManager.current
    // L2 e R2 andam quatro linhas de uma vez
    SideEffect { nav.pular = { n -> repeat(4) { foco.moveFocus(if (n > 0) FocusDirection.Down else FocusDirection.Up) } } }
    val emPeAgora = LocalConfiguration.current.let { it.screenHeightDp > it.screenWidthDp }
    Ambiente(tomDoAmbiente(nav, d), arteDoFundo(nav, d), { if (nav.tela is Tela.DoJogo) nav.rolagem(nav.tela.toString()).value / 700f else if (emPeAgora && nav.tela == Tela.DeSecao(Secao.INICIO)) nav.subiu else 0f }) {
        BoxWithConstraints(Modifier.fillMaxSize()) {
            val emPe = maxHeight > maxWidth
            val base = LocalDensity.current
            // as telas deitadas foram desenhadas pra 500 de altura; o Odin 2 tem 468
            val k = if (emPe) (maxWidth / 412.dp).coerceIn(.9f, 1.15f) else (maxHeight / 500.dp).coerceIn(.86f, 1.6f)
            val densidade = Density(base.density * k, base.fontScale.coerceAtMost(1.15f))
            CompositionLocalProvider(
                LocalDensity provides densidade, LocalEmPe provides emPe, LocalNav provides nav, LocalNavOpcional provides nav, LocalPecasNaTela provides nav.pecas,
                LocalBringIntoViewSpec provides remember(densidade) { with(densidade) { RolagemComFolga(26.dp.toPx(), 26.dp.toPx()) } },
            ) {
                val encaixando = nav.encaixando != null
                // a tela recua um passo quando a peça vai pro encaixe ou a gaveta abre
                val recuo by animateFloatAsState(if (encaixando) .955f else if (nav.gaveta != null) .985f else 1f, spring(.9f, 260f), label = "recuo")
                Box(Modifier.fillMaxSize().graphicsLayer { scaleX = recuo; scaleY = recuo }) {
                    CompositionLocalProvider(LocalCamadaAtiva provides (nav.gaveta == null)) {
                        if (emPe) Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Horizontal + WindowInsetsSides.Bottom))) { Box(Modifier.weight(1f)) { Telas(nav, estado, d, semAnimacao, true) }; val anel = remember { Anel() }; CompositionLocalProvider(LocalCamada provides nav.camada(nav.tela), LocalAnel provides anel) { Box(Modifier.comAnel(anel)) { AbasDeBaixo(nav) } } }
                        else Column(Modifier.fillMaxSize().windowInsetsPadding(WindowInsets.displayCutout)) {
                            // página de jogo, app e busca usam a tela toda: têm o próprio caminho de volta
                            AnimatedVisibility(nav.tela is Tela.DeSecao, enter = slideInVertically(tween(260, easing = Sai)) { -it } + fadeIn(tween(160)) + androidx.compose.animation.expandVertically(tween(260, easing = Sai)), exit = slideOutVertically(tween(180)) { -it } + fadeOut(tween(120)) + androidx.compose.animation.shrinkVertically(tween(180))) { val anel = remember { Anel() }; CompositionLocalProvider(LocalCamada provides nav.camada(nav.tela), LocalAnel provides anel) { Box(Modifier.comAnel(anel)) { BarraDeCima(nav, d) } } }
                            Box(Modifier.weight(1f)) { Telas(nav, estado, d, semAnimacao, false) }
                        }
                    }
                }
                Gavetas(nav, d)
                nav.encaixando?.let { p ->
                    val acoes = LocalAcoes.current
                    val de = remember(p.id) { nav.pecas.lugarDe(p.id) ?: androidx.compose.ui.geometry.Rect.Zero }
                    val comecar = { nav.pecas.voando = p.id }; val abrir = { acoes.abrirAgora(p.id) }
                    if (LocalRepositorio.current.ajustes.let { it.capasSimples || it.leve }) AberturaSimples(p, de, comecar, abrir) else Encaixe(p, de, comecar, abrir)
                }
                Aviso(aviso, avisoBom, emPe)
            }
        }
    }
}

/** A luz do ambiente vem do jogo que está em primeiro plano. */
@Composable
private fun tomDoAmbiente(nav: Navegacao, d: Dados?): Float? {
    val chave = when (val t = nav.tela) { is Tela.DoJogo -> t.chave; is Tela.Capas -> t.chave; Tela.DeSecao(Secao.INICIO) -> nav.destaque ?: d?.instalados?.firstOrNull()?.chave; else -> null } ?: return null
    val j = d?.jogo(chave) ?: return null
    return remember(chave) { Formas.tom(Jogos.chave(j.principal.titulo)).toFloat() }
}

/** A arte atrás da tela, no Início e na página do jogo. Espera o jogador parar num jogo: quem passa rápido não carrega nada. */
@Composable
private fun arteDoFundo(nav: Navegacao, d: Dados?): Fundo? {
    val repo = LocalRepositorio.current
    val j = when (val t = nav.tela) { is Tela.DoJogo -> d?.jogo(t.chave); Tela.DeSecao(Secao.INICIO) -> d?.let { it.jogo(nav.destaque.orEmpty()) ?: it.instalados.firstOrNull().takeIf { _ -> nav.destaque == null } }; else -> null }
    val p = j?.let { q -> (nav.tela as? Tela.DoJogo)?.let { t -> q.fontes.find { it.port.id == nav.escolhas[t.chave] } } ?: q.principal }
    val url = p?.port?.let { q -> q.fundo?.let { Fundo(it, q.fundoOficial) } }?.takeIf { repo.ajustes.fundo }
    var pronta by remember { mutableStateOf<Fundo?>(null) }
    // a espera é só pra quem anda pela prateleira; voltando ao Início, a arte já vem (#14)
    LaunchedEffect(p?.port?.id, url) { if (pronta != null || url == null) kotlinx.coroutines.delay(220); p?.port?.id?.let(repo::pedirArtes); pronta = url }
    return pronta
}

@Composable
private fun Telas(nav: Navegacao, estado: EstadoCatalogo, d: Dados?, semAnimacao: Boolean, emPe: Boolean) {
    AnimatedContent(
        nav.tela, Modifier.fillMaxSize(), label = "tela",
        transitionSpec = {
            val t = if (semAnimacao) 0 else 300
            val troca = when (nav.rumo) {
                // entre seções, anda de lado, pro lado da seção
                // as duas se cruzam: a que sai não some antes de a nova aparecer, e a tela não escurece no meio (#14)
                1, -1 -> (slideInHorizontally(tween(t, easing = Sai)) { it / 9 * nav.rumo } + fadeIn(tween(t / 2))) togetherWith (slideOutHorizontally(tween(t / 2)) { -it / 14 * nav.rumo } + fadeOut(tween(t / 2)))
                // entrar num jogo aproxima; voltar afasta
                2 -> (scaleIn(tween(t, easing = Sai), .94f) + fadeIn(tween(t * 2 / 3))) togetherWith (scaleOut(tween(t * 2 / 3), 1.05f) + fadeOut(tween(t / 3)))
                else -> (scaleIn(tween(t, easing = Sai), 1.05f) + fadeIn(tween(t * 2 / 3))) togetherWith (scaleOut(tween(t * 2 / 3), .95f) + fadeOut(tween(t / 3)))
            }
            troca.using(null)
        },
    ) { t ->
        val camada = nav.camada(t)
        // a tela que está saindo não disputa foco com a que entra
        val anel = remember { Anel() }
        CompositionLocalProvider(LocalCamada provides camada, LocalCamadaAtiva provides (LocalCamadaAtiva.current && t == nav.tela), LocalAnel provides anel) { Box(Modifier.fillMaxSize().then(if (emPe && t != Tela.DeSecao(Secao.INICIO)) Modifier.windowInsetsPadding(WindowInsets.safeDrawing.only(WindowInsetsSides.Top)) else Modifier).comAnel(anel)) {
            when {
                t == Tela.DeSecao(Secao.AJUSTES) -> if (emPe) AjustesEmPe(d) else AjustesDeitado(d)
                d == null -> SemLista(estado)
                t is Tela.DeSecao -> when (t.secao) {
                    Secao.INICIO -> if (emPe) InicioEmPe(d) else InicioDeitado(d)
                    Secao.DESCOBRIR -> if (emPe) DescobrirEmPe(d) else DescobrirDeitado(d)
                    Secao.BIBLIOTECA -> if (emPe) BibliotecaEmPe(d) else BibliotecaDeitada(d)
                    Secao.AJUSTES -> Unit
                }
                // o jogo pode sumir da lista (filtro de IA, catálogo novo)
                t is Tela.DoJogo -> d.jogo(t.chave)?.let { TelaJogo(it, d) } ?: LaunchedEffect(Unit) { if (nav.tela == t) nav.voltar() }
                t is Tela.DoApp -> d.apps.find { it.id == t.id }?.let { TelaApp(it, d) } ?: LaunchedEffect(Unit) { if (nav.tela == t) nav.voltar() }
                t == Tela.Busca -> TelaBusca(d)
                t is Tela.Capas -> d.jogo(t.chave)?.let { j -> TelaCapas(j, j.fontes.find { it.port.id == t.id } ?: j.principal) } ?: LaunchedEffect(Unit) { if (nav.tela == t) nav.voltar() }
            }
            GuardaDeFoco(camada)
        } }
    }
}

@Composable
private fun SemLista(estado: EstadoCatalogo) {
    val acoes = LocalAcoes.current
    if (estado is EstadoCatalogo.Erro) Vazio(R.drawable.ph_wifi_slash_duotone, estado.mensagem, Modifier.fillMaxSize()) { BotaoTexto("Tentar de novo", "tentar", estilo = Estilo.PRIMARIO, inicial = true) { acoes.recarregar() } }
    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Girando() }
}

@Composable
private fun Aviso(aviso: String?, bom: Boolean, emPe: Boolean) {
    var texto by remember { mutableStateOf("") }
    if (aviso != null) texto = aviso
    Box(Modifier.fillMaxSize().padding(bottom = if (emPe) 100.dp else 56.dp, start = 18.dp, end = 18.dp), contentAlignment = Alignment.BottomCenter) {
        AnimatedVisibility(aviso != null, enter = slideInVertically(spring(.7f, 380f)) { it * 2 } + fadeIn(), exit = slideOutVertically(tween(180)) { it } + fadeOut(tween(140))) {
            Row(Modifier.relevo(16.dp, cores.texto, cores.texto, 18.dp).padding(18.dp, 13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Icone(if (bom) R.drawable.ph_check_circle_fill else R.drawable.ph_warning_circle, 20.dp, cores.fundo); Texto(texto, Tipo.forte.copy(fontSize = Tipo.corpo.fontSize), cor = cores.fundo) }
        }
    }
}

/** Em pé, as seções ficam embaixo, no alcance do polegar, presas na borda como na Lista de jogos. */
@Composable
private fun AbasDeBaixo(nav: Navegacao) {
    val c = cores
    Column {
        FioHorizontal()
        Row(Modifier.fillMaxWidth().height(76.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) {
            Secao.entries.forEach { s ->
                val ativa = s == nav.secao
                val sobe by animateFloatAsState(if (ativa) 1f else 0f, spring(.6f, 420f), label = "aba")
                Column(
                    Modifier.size(84.dp, 58.dp).apertavel("s-${s.name}", raio = 16.dp, folga = 0.dp, papel = Role.Tab, selecionado = ativa, lembrar = false) { nav.ir(s) }.then(if (ativa) Modifier.relevo(16.dp, c.sobeAlto, c.sobe, 5.dp) else Modifier),
                    verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) { Icone(if (ativa) s.iconeAtivo else s.icone, 25.dp, if (ativa) c.texto else c.texto2, Modifier.graphicsLayer { translationY = -sobe * 1.5.dp.toPx(); scaleX = 1 + .08f * sobe; scaleY = 1 + .08f * sobe }); Texto(s.nome, Tipo.trilho, cor = if (ativa) c.texto else c.texto2, linhas = 1) }
            }
        }
    }
}

/** Dicas por cima de uma lista: o fundo sobe pra elas não brigarem com o conteúdo. */
@Composable
fun BoxScope.RodapeDicas(vararg itens: Pair<Botao, String>) {
    if (!comControle || LocalEmPe.current) return
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, .5f to cores.fundo)).padding(top = 24.dp, end = MargemLado, bottom = 11.dp), contentAlignment = Alignment.CenterEnd) { Dicas(*itens) }
}
