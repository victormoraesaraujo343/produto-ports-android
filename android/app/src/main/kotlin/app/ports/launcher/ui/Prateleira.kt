package app.ports.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.derivedStateOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.key
import androidx.compose.runtime.mutableFloatStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusDirection
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.TransformOrigin
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp
import app.ports.core.Estado
import app.ports.core.JogoNaTela
import app.ports.launcher.R
import kotlinx.coroutines.launch
import kotlin.math.abs
import kotlin.math.floor
import kotlin.math.roundToInt

/* INÍCIO DEITADO — a prateleira. Tudo nela sai de um número só, `pos`: o jogo
   que está no lugar de destaque. Lugar, tamanho e luz de cada peça são conta
   em cima dele, feita no desenho: nada é medido de novo enquanto anda, e uma
   peça nunca passa por cima da outra. */

private val Peca = 182.dp
private const val Quieta = 120f / 182f
/** O cartão "Descobrir" no fim da prateleira, em `nav.destaque`. */
const val DESCOBRIR = "*descobrir"

@Composable
fun InicioDeitado(d: Dados) {
    val nav = LocalNav.current
    val temInstalado = d.instalados.isNotEmpty()
    // sem nada instalado, a prateleira já mostra por onde começar
    val lista = if (temInstalado) d.instalados else d.sugeridos.take(14)
    val noFim = nav.destaque == DESCOBRIR
    val alvo = if (noFim) lista.size else lista.indexOfFirst { it.chave == nav.destaque }.coerceAtLeast(0)
    // jogou outro: a ordem muda e a prateleira volta pro começo, onde ele está agora
    LaunchedEffect(lista.firstOrNull()?.chave) { val p = lista.firstOrNull()?.chave; if (nav.primeiraDaEstante != null && p != nav.primeiraDaEstante) nav.destaque = p; nav.primeiraDaEstante = p }
    val escolhida = remember { FocusRequester() }
    val principal = remember { FocusRequester() }
    Column(Modifier.fillMaxSize()) {
        Box(Modifier.fillMaxWidth().weight(1f)) {
            if (!temInstalado) Texto("Para começar", Tipo.secao, Modifier.padding(MargemLado, 2.dp), cor = cores.texto2)
            Prateleira(lista, alvo, escolhida, principal)
        }
        Legenda(lista.getOrNull(alvo), d, escolhida, principal)
        if (comControle) { if (alvo == lista.size) BarraDeDicas(Botao.X to "Buscar") else BarraDeDicas(Botao.Y to "Detalhes", Botao.MENU to "Opções", Botao.X to "Buscar") } else Spacer(Modifier.height(22.dp))
    }
}

@Composable
private fun Prateleira(lista: List<JogoNaTela>, alvo: Int, escolhida: FocusRequester, principal: FocusRequester) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val camada = LocalCamada.current
    val controle = comControle
    val simples = LocalRepositorio.current.ajustes.capasSimples
    val n = lista.size
    val c = cores
    val escopo = rememberCoroutineScope()
    val dens = LocalDensity.current
    // cada jogo ocupa um lugar; o de destaque é maior. No meio do caminho, a soma dos dois não muda
    val largaDp = if (simples) 196.dp else 228.dp; val curtaDp = if (simples) 126.dp else 140.dp
    val larga = with(dens) { largaDp.toPx() }; val curta = with(dens) { curtaDp.toPx() }
    val margem = with(dens) { (MargemLado - if (simples) 16.dp else 4.dp).toPx() }

    val pos = remember { Animatable(alvo.toFloat()) }
    var puxando by remember { mutableStateOf(false) }
    var solta by remember { mutableFloatStateOf(0f) }
    LaunchedEffect(alvo, puxando) { if (!puxando) { val v = solta; solta = 0f; if (v != 0f) pos.animateTo(alvo.toFloat(), spring(1f, 190f), v) else pos.animateTo(alvo.toFloat(), spring(1f, 300f)) } }
    val janela by remember(alvo, n) { derivedStateOf { val p = floor(pos.value).toInt(); (minOf(p, alvo) - 2).coerceAtLeast(0)..(maxOf(p, alvo) + 8).coerceAtMost(n) } }
    val chamadas = remember { HashMap<String, FocusRequester>() }
    fun chaveDe(i: Int) = lista.getOrNull(i)?.chave ?: DESCOBRIR
    val naPrateleira by remember { derivedStateOf { nav.foco?.startsWith("peca-") != false } }
    val aceso by animateFloatAsState(if (controle && naPrateleira && nav.encaixando == null && LocalCamadaAtiva.current) 1f else 0f, spring(1f, 500f), label = "aceso")

    Box(
        Modifier.fillMaxSize().then(if (simples) Modifier else Modifier.prateleira(13.dp))
            .drawWithContent {
                val x = margem + larga / 2; val chao = size.height - 8.dp.toPx()
                // o lugar de destaque é fixo: quem anda são os jogos
                if (aceso > .01f && !simples) {
                    val y = chao - size.height * .42f; val r = size.height * .6f
                    drawCircle(Brush.radialGradient(listOf(c.texto.copy(alpha = .17f * aceso), Color.Transparent), Offset(x, y), r), r, Offset(x, y))
                }
                drawContent()
                if (aceso < .01f) return@drawWithContent
                if (simples) {
                    val alta = (Peca * 1.25f).toPx(); val l = alta * PROPORCAO; val g = 5.5.dp.toPx() + (1 - aceso) * 6.dp.toPx()
                    val o = Offset(x - l / 2 - g, chao - 14.dp.toPx() - alta - g); val t = Size(l + 2 * g, alta + 2 * g); val canto = CornerRadius(12.dp.toPx() + g)
                    drawRoundRect(c.texto.copy(alpha = .08f * aceso), o, t, canto, Stroke(9.dp.toPx())); drawRoundRect(c.texto.copy(alpha = aceso), o, t, canto, Stroke(2.75.dp.toPx()))
                } else {
                    val l = larga * .86f * (.6f + .4f * aceso); val b = chao + 1.dp.toPx()
                    drawRoundRect(c.texto.copy(alpha = .22f * aceso), Offset(x - l / 2 - 5.dp.toPx(), b - 3.dp.toPx()), Size(l + 10.dp.toPx(), 10.dp.toPx()), CornerRadius(5.dp.toPx()))
                    drawRoundRect(c.texto.copy(alpha = aceso), Offset(x - l / 2, b), Size(l, 4.dp.toPx()), CornerRadius(2.dp.toPx()))
                }
            }
            .onPreviewKeyEvent { e ->
                val lado = when (e.key) { Key.DirectionRight -> 1; Key.DirectionLeft -> -1; else -> return@onPreviewKeyEvent false }
                val para = alvo + lado
                // na ponta a tecla segue sem dono, e o som de limite toca
                if (e.type != KeyEventType.KeyDown || para !in 0..n) return@onPreviewKeyEvent false
                runCatching { chamadas[chaveDe(para)]?.requestFocus() }.getOrNull() == true
            }
            .draggable(
                rememberDraggableState { v -> escopo.launch { pos.snapTo((pos.value - v / curta).coerceIn(-.35f, n + .35f)) } }, Orientation.Horizontal,
                onDragStarted = { puxando = true },
                onDragStopped = { v -> solta = -v / curta; val i = (pos.value + solta * .16f).roundToInt().coerceIn(0, n); nav.destaque = chaveDe(i); camada.ultimo = "peca-${chaveDe(i)}"; puxando = false },
            )
            .focusGroup(),
    ) {
        for (i in janela) key(chaveDe(i)) {
            val j = lista.getOrNull(i); val p = j?.principal; val chave = chaveDe(i); val sel = i == alvo
            Box(
                Modifier.align(Alignment.BottomStart).padding(bottom = if (simples) 22.dp else 8.dp).requiredSize(largaDp, Peca * 1.25f)
                    .graphicsLayer {
                        val d = i - pos.value; val a = abs(d).coerceAtMost(1f)
                        val meio = (if (d >= 0) minOf(d, 1f) * larga + (d - 1).coerceAtLeast(0f) * curta else d * curta) + lerp(larga, curta, a) / 2
                        translationX = margem + meio - larga / 2
                        val k = lerp(1f, Quieta, a); scaleX = k; scaleY = k; transformOrigin = TransformOrigin(.5f, 1f)
                        alpha = lerp(1f, .78f, a)
                    }
                    .focusProperties { left = FocusRequester.Cancel; right = FocusRequester.Cancel; down = principal }
                    .then(if (sel) Modifier.focusRequester(escolhida) else Modifier)
                    .apertavel(
                        "peca-$chave", inicial = i == 0, raio = 18.dp, rotulo = p?.titulo ?: "Descobrir", anelado = false, chamada = chamadas.getOrPut(chave) { FocusRequester() },
                        aoFocar = { nav.destaque = chave }, aoSegurar = j?.let { { nav.mostrar(Gaveta.Opcoes(chave, p!!.port.id)) } },
                    ) { if (!controle && !sel) nav.destaque = chave else if (p == null) nav.ir(Secao.DESCOBRIR) else if (p.instalado) acoes.jogar(p.port.id) else nav.abrir(Tela.DoJogo(chave)) },
                contentAlignment = Alignment.BottomCenter,
            ) {
                if (p != null) Objeto(p.port, Peca, destaque = sel, origem = sel)
                else Column(
                    Modifier.size(Peca * 1.25f * PROPORCAO, Peca * 1.25f).relevo(if (simples) 12.dp else 22.dp, cores.planoAlto, cores.plano, 5.dp),
                    verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) { Icone(R.drawable.ph_compass, 46.dp, c.texto2); Texto("Descobrir", Tipo.subtitulo, cor = c.texto2) }
                if (p?.progresso != null) Box(Modifier.padding(bottom = 14.dp).relevo(12.dp, c.sobeAlto, c.sobe, 5.dp).padding(12.dp, 6.dp)) { Texto(if (p.progresso!! < 100) "${p.progresso}%" else "Instalando", Tipo.forte) }
            }
        }
    }
}

/** O nome troca com o jogo; os botões ficam parados no lugar. */
@Composable
private fun Legenda(j: JogoNaTela?, d: Dados, escolhida: FocusRequester, principal: FocusRequester) {
    val nav = LocalNav.current
    val p = j?.principal
    Row(
        Modifier.fillMaxWidth().padding(start = MargemLado, end = MargemLado, top = 12.dp), verticalAlignment = Alignment.Bottom, horizontalArrangement = Arrangement.spacedBy(24.dp),
    ) {
        AnimatedContent(j, Modifier.weight(1f), contentKey = { it?.chave }, transitionSpec = { (fadeIn(tween(190, 50)) + slideInHorizontally(tween(240)) { it / 40 }) togetherWith fadeOut(tween(80)) }, label = "nome") { qual ->
            val q = qual?.principal; val titulo = q?.titulo ?: "Descobrir"
            Column(Modifier.fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                // título comprido diminui antes de ser cortado
                val k = (25f / titulo.length).coerceIn(.74f, 1.14f)
                val escrito = Tipo.titulo.copy(fontSize = Tipo.titulo.fontSize * k, lineHeight = Tipo.titulo.lineHeight * k)
                if (q == null) Box(Modifier.height(56.dp), contentAlignment = Alignment.BottomStart) { Texto(titulo, escrito) } else Titulo(q, 56.dp, escrito)
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) {
                    if (q == null) Texto("${d.jogos.size} jogos", Tipo.corpo, cor = cores.texto2) else {
                        q.origem?.let { Texto(it, Tipo.corpo, cor = cores.texto2, linhas = 1) }
                        if (!q.instalado) EtiquetaDoSelo(q.selo, comQuem = true) else if (q.estado == Estado.ATUALIZAR) Texto("Versão ${q.port.versaoMaisNova} disponível", Tipo.corpo, cor = cores.bom, linhas = 1)
                    }
                }
            }
        }
        // pra cima volta sempre ao jogo em destaque, e não a quem está em cima do botão
        Row(Modifier.focusProperties { onExit = { if (requestedFocusDirection == FocusDirection.Up) escolhida.requestFocus() } }.focusGroup(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
            if (j != null && p != null) {
                BotaoIcone(R.drawable.ph_dots_three, "Opções", "mais") { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }
                if (p.instalado) BotaoTexto("Detalhes", "detalhes") { nav.abrir(Tela.DoJogo(j.chave)) }
            }
            val glifo = Botao.A.takeIf { focoDaTela().let { it == null || it == "jogar" || it.startsWith("peca-") } }
            Box(Modifier.focusRequester(principal).focusGroup()) {
                if (j == null || p == null) BotaoTexto("Abrir", "jogar", Modifier.widthIn(min = 170.dp), Estilo.PRIMARIO, tecla = glifo) { nav.ir(Secao.DESCOBRIR) }
                else if (p.instalado) AcaoPrincipal(p, "jogar", Modifier.widthIn(min = 170.dp), glifo)
                else BotaoTexto("Detalhes", "jogar", Modifier.widthIn(min = 170.dp), Estilo.PRIMARIO, tecla = glifo) { nav.abrir(Tela.DoJogo(j.chave)) }
            }
        }
    }
}
