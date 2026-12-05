package app.ports.launcher.ui

import androidx.compose.ui.unit.IntSize
import androidx.compose.ui.unit.IntOffset
import androidx.compose.ui.graphics.drawscope.DrawScope
import androidx.compose.runtime.setValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.Animatable
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.Alignment
import androidx.compose.foundation.layout.fillMaxHeight
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.ui.platform.LocalConfiguration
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
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.drawIntoCanvas
import androidx.compose.ui.graphics.lerp
import androidx.compose.ui.graphics.luminance
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import kotlin.random.Random

/* MATÉRIA — o ambiente: a luz que vem do jogo, a arte atrás da tela e a prateleira.
   As superfícies (relevo, cavado) estão em Pecas.kt. */

fun clarear(c: Color, k: Float) = lerp(c, Color.White, k)
fun escurecer(c: Color, k: Float) = lerp(c, Color.Black, k)

/** Grão quase invisível: sem ele, degradê escuro vira faixas na tela. */
private val grao by lazy {
    val n = 128; val b = Bitmap.createBitmap(n, n, Bitmap.Config.ARGB_8888); val r = Random(7)
    for (y in 0 until n) for (x in 0 until n) { val v = r.nextInt(256); b.setPixel(x, y, android.graphics.Color.argb(9, v, v, v)) }
    ShaderBrush(BitmapShader(b, Shader.TileMode.REPEAT, Shader.TileMode.REPEAT))
}

/** `oficial`: arte feita pra isso, que aparece nítida. Gameplay só dá a cor. */
data class Fundo(val url: String, val oficial: Boolean)

/** O fundo do app. `tomDoJogo`: matiz do jogo em foco; a luz do ambiente muda com ele, devagar. `rolou`: quanto a página já subiu por cima da arte, de 0 a 1. */
@Composable
fun Ambiente(tomDoJogo: Float?, arte: Fundo?, rolou: () -> Float, conteudo: @Composable BoxScope.() -> Unit) {
    val c = cores
    val repo = LocalRepositorio.current
    // com arte, a luz é da cor dela; sem arte, a do jogo
    val daArte by produceState<Float?>(null, arte) { value = arte?.let { a -> repo.imagens.carregar(a.url, 24)?.let { tomDe(it) } } }
    val tom = daArte ?: tomDoJogo
    // a cor anda por 900 ms: lida só no desenho desta camada, ela não remonta nem redesenha o resto da tela
    val x = animateFloatAsState(tom?.let { kotlin.math.cos(Math.toRadians(it.toDouble())).toFloat() } ?: 0f, tween(900), label = "tomX")
    val y = animateFloatAsState(tom?.let { kotlin.math.sin(Math.toRadians(it.toDouble())).toFloat() } ?: 0f, tween(900), label = "tomY")
    Box(Modifier.fillMaxSize().background(c.fundo)) {
        Arte(arte, rolou)
        Box(
            Modifier.fillMaxSize().graphicsLayer().drawBehind {
                val forca = kotlin.math.hypot(x.value, y.value).coerceAtMost(1f)
                val matiz = if (forca > .05f) Math.toDegrees(kotlin.math.atan2(y.value, x.value).toDouble()).toFloat() else 205f
                val luz = if (c.escuro) oklch(.40f, .03f + .045f * forca, matiz) else oklch(.99f, .004f + .02f * forca, matiz)
                drawRect(Brush.radialGradient(listOf(luz.copy(alpha = if (c.escuro) .62f else .95f), Color.Transparent), Offset(size.width * .26f, -size.height * .12f), size.maxDimension * .78f))
                drawRect(Brush.radialGradient(listOf(luz.copy(alpha = if (c.escuro) .20f else .4f), Color.Transparent), Offset(size.width * 1.02f, size.height * .5f), size.maxDimension * .5f))
            },
        )
        val leve = repo.ajustes.leve
        Box(Modifier.fillMaxSize().graphicsLayer().drawBehind {
            drawRect(Brush.verticalGradient(0f to Color.Transparent, .55f to Color.Transparent, 1f to Color.Black.copy(alpha = if (c.escuro) .34f else .05f)))
            if (!leve) drawRect(grao)
        })
        Box(Modifier.fillMaxSize().graphicsLayer(), content = conteudo)
    }
}

/** O matiz que domina a imagem, com as cores vivas pesando mais. Nulo em imagem sem cor. */
private suspend fun tomDe(img: ImageBitmap): Float? = withContext(Dispatchers.Default) {
    val b = Bitmap.createScaledBitmap(img.asAndroidBitmap(), 16, 9, true)
    var x = 0f; var y = 0f
    for (j in 0 until b.height) for (i in 0 until b.width) { val o = Color(b.getPixel(i, j)).convert(ColorSpaces.Oklab); val f = kotlin.math.hypot(o.green, o.blue); x += o.green * f; y += o.blue * f }
    if (kotlin.math.hypot(x, y) / (b.width * b.height) < .0006f) null else Math.toDegrees(kotlin.math.atan2(y, x).toDouble()).toFloat()
}

/** Uma imagem do fundo, e quanto ela aparece. Gameplay (`clima`) entra desfocado: placar, menu e botão brigariam com o texto. */
private class Quadro(val img: ImageBitmap, val clima: Boolean)

/**
 * A arte do jogo: acesa à direita, apagada onde há texto, e some aos poucos quando a página sobe por
 * cima dela. A passagem de uma pra outra é conta de transparência num desenho só: com o Crossfade do
 * Compose, cada uma era uma tela inteira pintada à parte, e a prateleira engasgava (#15, medido no Odin 2).
 */
@Composable
private fun Arte(f: Fundo?, rolou: () -> Float) {
    val repo = LocalRepositorio.current
    val c = cores
    val emPe = LocalConfiguration.current.let { it.screenHeightDp > it.screenWidthDp }
    var antes by remember { mutableStateOf<Quadro?>(null) }
    var agora by remember { mutableStateOf<Quadro?>(null) }
    val passou = remember { Animatable(1f) }
    LaunchedEffect(f) {
        // só troca com a imagem pronta: o fundo não pisca vazio no meio
        val nova = f?.let { a -> if (a.oficial) repo.imagens.grande(a.url, 1600)?.let { Quadro(it, false) } else repo.imagens.carregar(a.url, 24)?.let { Quadro(it, true) } }
        if (nova == null && agora == null) return@LaunchedEffect
        // interrompida no meio, a passagem segue de quem mais aparece
        if (passou.value > .5f) antes = agora
        agora = nova; passou.snapTo(0f); passou.animateTo(1f, tween(620)); antes = null
    }
    Box(Modifier.fillMaxWidth().fillMaxHeight(if (emPe) .462f else 1f).graphicsLayer().drawBehind {
        val velha = antes; val nova = agora; val k = passou.value
        if (velha == null && nova == null) return@drawBehind
        fun forca(q: Quadro?) = if (q == null) 0f else (if (c.escuro) .78f else .5f) * (if (q.clima) .6f else 1f)
        val an = forca(nova) * k
        // a velha por baixo, na medida em que as duas somadas dão a mistura certa sobre o fundo
        if (velha != null && k < 1f) imagemNoAlto(velha, (forca(velha) * (1 - k) / (1 - an)).coerceIn(0f, 1f))
        if (nova != null) imagemNoAlto(nova, an)
        val v = c.fundo; val r = rolou().coerceIn(0f, 1f)
        if (!emPe) drawRect(Brush.horizontalGradient(0f to v.copy(alpha = .9f), .5f to v.copy(alpha = .6f), 1f to v.copy(alpha = .12f)))
        drawRect(Brush.verticalGradient(0f to v.copy(alpha = .1f + .75f * r), (if (emPe) .55f else .42f) to v.copy(alpha = .26f + .64f * r), 1f to v.copy(alpha = if (emPe) 1f else .97f)))
    })
}

/** Cobre a área, cortando o que sobra dos lados e embaixo. */
private fun DrawScope.imagemNoAlto(q: Quadro, alfa: Float) {
    val i = q.img; val escala = maxOf(size.width / i.width, size.height / i.height)
    val l = (size.width / escala).toInt().coerceIn(1, i.width); val a = (size.height / escala).toInt().coerceIn(1, i.height)
    drawImage(i, IntOffset((i.width - l) / 2, 0), IntSize(l, a), IntOffset.Zero, IntSize(size.width.toInt(), size.height.toInt()), alfa, filterQuality = if (q.clima) FilterQuality.High else FilterQuality.Medium)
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
