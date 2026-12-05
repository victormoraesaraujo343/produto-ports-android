package app.ports.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ports.core.Plataformas
import app.ports.core.Port
import app.ports.launcher.dados.Som

/* CAPAS SIMPLES — a alternativa às peças 3D, no desenho da Lista de jogos: a capa
   inteira, canto arredondado, um reflexo na diagonal e a lombada. Ocupa a mesma
   caixa que a peça ocuparia, então nenhuma tela muda de medida. */

/** Largura sobre altura de uma caixa de DVD: serve às caixas e às capas 2 por 3 quase sem corte. */
const val PROPORCAO = 5f / 7f

@Composable
fun CapaPlana(p: Port, titulo: String, tom: Float, img: ImageBitmap?, url: String?, altura: Dp, acesa: () -> Float = { 1f }, acendendo: Boolean = false, modifier: Modifier = Modifier) {
    val c = cores
    val raio = (altura * .053f).coerceIn(4.dp, 18.dp)
    val forma = RoundedCornerShape(raio)
    Box(
        modifier.size(altura * PROPORCAO, altura).then(if (LocalRepositorio.current.ajustes.leve) Modifier else Modifier.shadow((altura * .04f).coerceIn(2.dp, 10.dp), forma, clip = false, ambientColor = Color.Black, spotColor = Color.Black)).clip(forma).background(c.sobe)
            .drawWithContent {
                drawContent()
                drawRect(Brush.linearGradient(0f to Color.White.copy(alpha = .12f), .28f to Color.White.copy(alpha = .03f), .3f to Color.Transparent, end = Offset(size.width, size.height * .8f)))
                drawRect(Brush.horizontalGradient(0f to Color.White.copy(alpha = .16f), .012f to Color.Black.copy(alpha = .2f), .045f to Color.Transparent, endX = size.width))
            }
            .border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .24f), Color.White.copy(alpha = .04f))), forma),
    ) {
        // a desenhada só fica embaixo enquanto a imagem acende (#14)
        if (img == null || acendendo) Desenhada(p, titulo, tom, altura)
        if (img != null) Box(Modifier.fillMaxSize().graphicsLayer { alpha = acesa() }) { if (img.width.toFloat() / img.height in .6f..0.8f) Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop, filterQuality = FilterQuality.Medium)
        else {
            // caixa quadrada ou deitada aparece inteira, sobre ela mesma desfocada e escurecida
            val repo = LocalRepositorio.current
            val borrada by produceState<ImageBitmap?>(null, url) { value = url?.let { repo.imagens.carregar(it, 6) } }
            borrada?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { scaleX = 1.5f; scaleY = 1.5f }, contentScale = ContentScale.Crop, filterQuality = FilterQuality.High) }
            Box(Modifier.fillMaxSize().background(Color.Black.copy(alpha = .45f)))
            Image(img, null, Modifier.fillMaxSize(), contentScale = ContentScale.Fit, filterQuality = FilterQuality.Medium)
        } }
    }
}

/** Sem imagem: a cor do jogo, o nome e o console. */
@Composable
private fun Desenhada(p: Port, titulo: String, tom: Float, altura: Dp) {
    val claro = cores.escuro
    Column(
        Modifier.fillMaxSize().background(Brush.linearGradient(listOf(oklch(if (claro) .5f else .58f, .1f, tom), oklch(if (claro) .28f else .36f, .07f, tom)))).padding(altura * .06f),
        verticalArrangement = Arrangement.SpaceBetween,
    ) {
        if (altura < 80.dp) return@Column // pequena demais pra escrever
        val dens = LocalDensity.current
        val largura = altura * PROPORCAO * .86f
        val letra = minOf(altura * .085f, largura / (titulo.split(' ', '-').maxOf { it.length } * .62f)).coerceAtLeast(altura * .045f)
        Texto(titulo, Tipo.forte.copy(fontSize = with(dens) { letra.toSp() }, lineHeight = with(dens) { (letra * 1.12f).toSp() }, fontWeight = FontWeight(700)), cor = Color.White, linhas = 6)
        if (p.plataforma != Plataformas.OUTROS) Texto(p.plataforma, Tipo.trilho.copy(fontSize = with(dens) { (altura * .055f).toSp() }, lineHeight = with(dens) { (altura * .07f).toSp() }), cor = Color.White.copy(alpha = .82f), linhas = 1)
    }
}

/** Ao jogar, com capas simples: a capa vem ao centro enquanto a tela apaga, e o jogo abre. Meio segundo. */
@Composable
fun AberturaSimples(p: Port, de: Rect, aoComecar: () -> Unit, aoAbrir: () -> Unit) {
    val c = cores
    val sons = LocalSons.current
    val t = remember { Animatable(0f) }
    LaunchedEffect(Unit) { aoComecar(); sons?.pedir(Som.CONFIRMAR); t.animateTo(1f, tween(560, easing = LinearEasing)); aoAbrir() }
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
        val l = constraints.maxWidth.toFloat(); val a = constraints.maxHeight.toFloat()
        val altura = with(LocalDensity.current) { de.height.toDp() }.coerceAtLeast(40.dp)
        val cresce = minOf(a * .6f, l * .8f) / de.height.coerceAtLeast(1f)
        Box(Modifier.fillMaxSize().drawBehind { drawRect(c.fundo.copy(alpha = (t.value * 2.2f).coerceAtMost(1f))) })
        Box(
            Modifier.size(altura * .8f, altura).graphicsLayer {
                val k = 1 - (1 - (t.value / .8f).coerceAtMost(1f)).let { it * it * it * it }
                translationX = de.center.x + (l / 2 - de.center.x) * k - size.width / 2; translationY = de.center.y + (a / 2 - de.center.y) * k - size.height / 2
                val s = 1 + (cresce - 1) * k; scaleX = s; scaleY = s
            }, contentAlignment = Alignment.Center,
        ) { Objeto(p, altura * .8f) }
        Box(Modifier.fillMaxSize().drawBehind { drawRect(Color.Black.copy(alpha = ((t.value - .68f) / .32f).coerceIn(0f, 1f))) })
    }
}
