package app.ports.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.VectorConverter
import androidx.compose.animation.core.spring
import androidx.compose.foundation.gestures.detectDragGestures
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.requiredSize
import androidx.compose.foundation.layout.size
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.viewinterop.AndroidView
import app.ports.core.Forma
import app.ports.core.Formas
import app.ports.core.Port
import kotlinx.coroutines.launch

/**
 * A peça que se pega na mão: o dedo ou o analógico direito giram; ao soltar, ela volta.
 * Parada, é só a imagem: o palco 3D existe enquanto há giro, e não gasta nada no resto do tempo.
 */
@Composable
fun PecaGiravel(p: Port, largura: Dp) {
    if (LocalRepositorio.current.ajustes.capasSimples) return Objeto(p, largura, destaque = true, origem = true)
    val nav = LocalNav.current
    val ctx = LocalContext.current
    val c = cores
    val forma = Formas.de(p.plataforma)
    val escopo = rememberCoroutineScope()
    val giro = remember(p.id) { Animatable(Offset.Zero, Offset.VectorConverter) }
    var girando by remember(p.id) { mutableStateOf(false) }
    var pronto by remember(p.id) { mutableStateOf(false) }
    LaunchedEffect(p.id) {
        snapshotFlow { nav.giro }.collect { g -> if (g != Offset.Zero) { girando = true; giro.animateTo(Offset(g.x * 170f, g.y * 55f), spring(.9f, 130f)) } else if (girando) { giro.animateTo(Offset.Zero, spring(.62f, 150f)); girando = false; pronto = false } }
    }
    val repo = LocalRepositorio.current
    val etiquetas by produceState<Map<String, android.graphics.Bitmap>?>(null, p.id, girando) { if (girando && value == null) value = etiquetasDe(ctx, repo, p, forma) }
    Box(
        Modifier.size(largura, largura * 1.25f).pointerInput(p.id) {
            detectDragGestures(
                onDragStart = { girando = true },
                onDragEnd = { escopo.launch { giro.animateTo(Offset.Zero, spring(.6f, 120f)); girando = false; pronto = false } },
                onDragCancel = { escopo.launch { giro.animateTo(Offset.Zero, spring(.6f, 120f)); girando = false; pronto = false } },
            ) { m, v -> m.consume(); escopo.launch { giro.snapTo(Offset(giro.value.x + v.x * .55f, (giro.value.y + v.y * .35f).coerceIn(-60f, 60f))) } }
        },
        contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.graphicsLayer { alpha = if (girando && pronto) 0f else 1f }) { Objeto(p, largura, destaque = true, origem = true) }
        val e = etiquetas
        if (girando && e != null) {
            val lado = largura * 2f
            val px = with(LocalDensity.current) { lado.toPx() }; val alt = with(LocalDensity.current) { (largura * 1.25f).toPx() }
            val quadro = remember(e, px) { { parada(forma, px / 2, px / 2, alt, giro.value) } }
            AndroidView({ Palco3D(it, c.escuro, e, quadro) { pronto = true } }, Modifier.requiredSize(lado))
        }
    }
}

/** A peça como está parada na tela, com o giro por cima. */
private fun parada(f: Forma, x: Float, y: Float, alt: Float, g: Offset): List<Instancia> {
    val k = alt / 150f
    return when (f) {
        Forma.CARTUCHO -> listOf(Instancia("cartucho", x, y, 0f, alt, g.y, g.x, 0f))
        Forma.CARTAO -> listOf(Instancia("cartao", x, y, 0f, alt, g.y, g.x, 0f))
        Forma.DISCO -> {
            // o CD acompanha a capinha: fica preso 15 unidades à direita do centro dela
            val r = Math.toRadians(g.x.toDouble())
            listOf(Instancia("cd", x + 15f * k * kotlin.math.cos(r).toFloat(), y, -15f * k * kotlin.math.sin(r).toFloat(), alt, g.y, g.x, -105f), Instancia("capinha", x, y, 0f, alt, g.y, g.x, 0f))
        }
    }
}
