package app.ports.launcher.ui

import android.graphics.Bitmap
import android.graphics.BitmapShader
import android.graphics.Shader
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxScope
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.remember
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithCache
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.BlendMode
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.CompositingStrategy
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.Paint
import androidx.compose.ui.graphics.ShaderBrush
import androidx.compose.animation.Crossfade
import androidx.compose.foundation.Image
import androidx.compose.runtime.produceState
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/* MATÉRIA — o que dá corpo à interface: uma luz só, de cima à esquerda (a mesma
   do render das peças). Superfície alta clareia em cima e faz sombra embaixo;
   superfície funda escurece em cima, onde a borda faz sombra nela. */

fun clarear(c: Color, k: Float) = lerp(c, Color.White, k)
fun escurecer(c: Color, k: Float) = lerp(c, Color.Black, k)

/** Sombra macia sob uma superfície, deslocada pra baixo. */
fun Modifier.sombra(raio: Dp, alta: Dp, forca: Float): Modifier = drawWithCache {
    val tinta = Paint().apply {
        asFrameworkPaint().apply { isAntiAlias = true; color = android.graphics.Color.TRANSPARENT; setShadowLayer(alta.toPx() * 1.5f, 0f, alta.toPx() * .7f, Color.Black.copy(alpha = forca).toArgb()) }
    }
    onDrawBehind { drawIntoCanvas { it.drawRoundRect(0f, 0f, size.width, size.height, raio.toPx(), raio.toPx(), tinta) } }
}

/** Placa alta: painéis e botões. `nivel` 0..1 regula quanto ela sai do fundo. */
@Composable
fun Modifier.placa(cor: Color = cores.plano, raio: Dp = 20.dp, nivel: Float = .5f, sombra: Boolean = true): Modifier {
    val c = cores
    // o ganho de luz depende da própria superfície, não do tema: botão escuro no tema claro não vira espelho
    val funda = cor.luminance() < .35f
    val topo = clarear(cor, if (funda) .035f + .04f * nivel else .45f)
    val pe = escurecer(cor, if (funda) .10f + .06f * nivel else .03f)
    val fio = Color.White
    return this
        .then(if (sombra) Modifier.sombra(raio, (3 + 9 * nivel).dp, if (c.escuro) .42f else .16f) else Modifier)
        .clip(RoundedCornerShape(raio))
        .background(Brush.verticalGradient(listOf(topo, pe)))
        .drawWithContent {
            drawContent()
            val e = 1.dp.toPx(); val r = CornerRadius(raio.toPx() - e / 2)
            // fio de luz: forte na quina de cima, some nos lados, sombra na de baixo
            drawRoundRect(Brush.verticalGradient(listOf(fio.copy(alpha = if (funda) .17f else .95f), fio.copy(alpha = if (funda) .035f else .3f), Color.Black.copy(alpha = if (c.escuro) .28f else .10f))), Offset(e / 2, e / 2), Size(size.width - e, size.height - e), r, style = Stroke(e))
        }
}

/** Rebaixo: campos, trilhas e seletores. */
@Composable
fun Modifier.rebaixo(raio: Dp = 14.dp, cor: Color = cores.afunda): Modifier {
    val c = cores
    return clip(RoundedCornerShape(raio)).background(cor).drawWithContent {
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (c.escuro) .34f else .13f), Color.Transparent), endY = 9.dp.toPx()))
        drawContent()
        val e = 1.dp.toPx(); val r = CornerRadius(raio.toPx() - e / 2)
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (c.escuro) .4f else .12f), Color.White.copy(alpha = if (c.escuro) .09f else .9f))), Offset(e / 2, e / 2), Size(size.width - e, size.height - e), r, style = Stroke(e))
    }
}

/** Grão quase invisível: sem ele, degradê escuro vira faixas na tela. */
private val grao by lazy {
    val n = 128; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val r = Random(7)
    for (y in 0 until n) for (x in 0 until n) { val v = r.nextInt(256); b.setPixel(x, y, android.graphics.Color.argb(9, v, v, v)) }
    ShaderBrush(BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
}

/** O fundo do app. `tom`: matiz do jogo em foco; a luz do ambiente muda com ele, devagar. */
@Composable
fun Ambiente(tom: Float?, arte: String?, longe: Boolean, conteudo: @Composable BoxScope.() -> Unit) {
    val c = cores
    val x by animateFloatAsState(tom?.let { kotlin.math.cos(Math.toRadians(it.toDouble())).toFloat() } ?: 0f, tween(900), label = "tomX")
    val y by animateFloatAsState(tom?.let { kotlin.math.sin(Math.toRadians(it.toDouble())).toFloat() } ?: 0f, tween(900), label = "tomY")
    val forca = kotlin.math.hypot(x, y).coerceAtMost(1f)
    val matiz = Math.toDegrees(kotlin.math.atan2(y, x).toDouble()).toFloat()
    val luz = if (c.escuro) oklch(.40f, .03f + .045f * forca, if (forca > .05f) matiz else 205f) else oklch(.99f, .004f + .02f * forca, if (forca > .05f) matiz else 205f)
    Box(Modifier.fillMaxSize().background(c.fundo)) {
    Arte(arte, longe)
    Box(
        Modifier.fillMaxSize().drawBehind {
            drawRect(Brush.radialGradient(listOf(luz.copy(alpha = if (c.escuro) .62f else .95f), Color.Transparent), Offset(size.width * .26f, -size.height * .12f), size.maxDimension * .78f))
            drawRect(Brush.radialGradient(listOf(luz.copy(alpha = if (c.escuro) .20f else .4f), Color.Transparent), Offset(size.width * 1.02f, size.height * .5f), size.maxDimension * .5f))
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .55f to Color.Transparent, 1f to Color.Black.copy(alpha = if (c.escuro) .34f else .05f)))
            drawRect(grao)
        },
        content = conteudo,
    )
    }
}

/** A arte do jogo, acesa em cima à direita e apagada onde há texto e peças. `longe`: há texto por toda a tela, e ela fica só de clima. */
@Composable
private fun Arte(url: String?, longe: Boolean) {
    val repo = LocalRepositorio.current
    val c = cores
    // a imagem nova só troca depois de pronta: o fundo não pisca vazio no meio
    val img by produceState<ImageBitmap?>(null, url) { value = url?.let { repo.imagens.carregar(it, 1280) } }
    val veu by animateFloatAsState(if (longe) 1f else 0f, tween(420), label = "veu")
    Crossfade(img, animationSpec = tween(620), label = "arte") { i ->
        if (i != null) Image(i, null, Modifier.fillMaxSize().drawWithContent {
            drawContent()
            val v = c.fundo
            // arte pequena, de jogo antigo, fica mais longe: ampliada, ela só serve de clima
            val base = (if (i.width < 700) .62f else .42f) + if (c.escuro) 0f else .22f
            drawRect(v.copy(alpha = (base + (.84f - base) * veu).coerceAtMost(.9f)))
            drawRect(Brush.horizontalGradient(0f to v.copy(alpha = .62f), .55f to Color.Transparent))
            drawRect(Brush.verticalGradient(0f to v.copy(alpha = .45f), .22f to Color.Transparent, .42f to Color.Transparent, .8f to v))
        }, contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
    }
}

/** A prateleira em que as peças ficam de pé: tampo com luz na quina e sombra por baixo. */
@Composable
fun Modifier.prateleira(altura: Dp): Modifier {
    val c = cores
    return drawBehind {
        val h = altura.toPx(); val y = size.height - h; val alem = 120.dp.toPx() // passa por baixo do recorte da câmera
        drawRect(Brush.verticalGradient(listOf(clarear(c.plano, if (c.escuro) .06f else .3f), escurecer(c.plano, if (c.escuro) .22f else .05f)), y, size.height), Offset(-alem, y), Size(size.width + 2 * alem, h))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = if (c.escuro) .26f else .95f), Color.White.copy(alpha = if (c.escuro) .10f else .7f), Color.Transparent)), Offset(0f, y), Size(size.width, 1.dp.toPx()))
        drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = if (c.escuro) .42f else .12f), Color.Transparent), size.height, size.height + 18.dp.toPx()), Offset(-alem, size.height), Size(size.width + 2 * alem, 18.dp.toPx()))
        // a parede de trás escurece perto do tampo
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black.copy(alpha = if (c.escuro) .20f else .05f)), y - 60.dp.toPx(), y), Offset(-alem, y - 60.dp.toPx()), Size(size.width + 2 * alem, 60.dp.toPx()))
    }
}

/** Lista que rola: some aos poucos nas duas pontas, em vez de ser cortada. */
fun Modifier.desbota(topo: Dp = 10.dp, pe: Dp = 26.dp): Modifier = this
    .graphicsLayer { compositingStrategy = CompositingStrategy.Offscreen }
    .drawWithContent {
        drawContent()
        drawRect(Brush.verticalGradient(listOf(Color.Transparent, Color.Black), endY = topo.toPx()), size = Size(size.width, topo.toPx()), blendMode = BlendMode.DstIn)
        val y = size.height - pe.toPx()
        drawRect(Brush.verticalGradient(listOf(Color.Black, Color.Transparent), y, size.height), Offset(0f, y), Size(size.width, pe.toPx()), blendMode = BlendMode.DstIn)
    }
