package app.ports.launcher.ui

import androidx.compose.foundation.Canvas
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.StrokeCap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.drawscope.translate
import androidx.compose.ui.graphics.vector.PathParser
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ports.core.Forma
import app.ports.core.Formas
import app.ports.core.Jogos
import app.ports.core.Plataformas
import app.ports.core.Port
import app.ports.core.Titulo
import app.ports.launcher.dados.Repositorio

val LocalRepositorio = compositionLocalOf<Repositorio> { error("Repositorio não entregue à tela") }

/* O JOGO COMO OBJETO (D-012) — cartucho, cartão ou estojo, desenhado numa grade
   de 120 × 150. A etiqueta funciona só com o título; a capa entra por cima. */
private class Desenho(casca: String, val sulcos: String, val seta: String?, val x: Float, val y: Float, val l: Float, val a: Float, val canto: Float) {
    val casca = PathParser().parsePathString(casca).toPath()
    val sulco = PathParser().parsePathString(sulcos).toPath()
    val marca = seta?.let { PathParser().parsePathString(it).toPath() }
}
private val desenhos by lazy {
    mapOf(
        Forma.CARTUCHO to Desenho("M8 26C8 11 18 4 32 4H88C102 4 112 11 112 26V120a6 6 0 0 1 -6 6H102V140a6 6 0 0 1 -6 6H24a6 6 0 0 1 -6 -6V126H14a6 6 0 0 1 -6 -6Z", "M38 132v8M49 132v8M60 132v8M71 132v8M82 132v8", null, 13.8f, 16.5f, 92.4f, 84f, 9f),
        Forma.CARTAO to Desenho("M17 4H91a6 6 0 0 1 4 1.6L108 17.4a6 6 0 0 1 2 4.5V138a8 8 0 0 1 -8 8H18a8 8 0 0 1 -8 -8V12a8 8 0 0 1 7 -8Z", "M22 12H80", "M53 133h14l-7 7.5z", 16.8f, 18.8f, 86.4f, 108f, 5f),
        Forma.DISCO to Desenho("M14 4H106a5 5 0 0 1 5 5V141a5 5 0 0 1 -5 5H14a5 5 0 0 1 -5 -5V9a5 5 0 0 1 5 -5Z", "M17 12V138", null, 22.8f, 8.3f, 85.2f, 133.4f, 3f),
    )
}

@Composable
fun Objeto(p: Port, largura: Dp, modifier: Modifier = Modifier) {
    val repo = LocalRepositorio.current
    val c = cores
    val capas = repo.ajustes.capas
    val d = desenhos.getValue(Formas.de(p.plataforma))
    val titulo = remember(p.titulo) { Titulo.semParenteses(p.titulo) }
    val tom = remember(titulo) { Formas.tom(Jogos.chave(titulo)).toFloat() }
    val u = largura / 120f // unidade da grade
    val px = with(LocalDensity.current) { largura.roundToPx() }
    LaunchedEffect(p.id, capas) { if (capas) repo.pedirCapa(p.id) }
    val url = p.capaUrl.takeIf { capas }
    val img by produceState<ImageBitmap?>(null, url, px) { value = url?.let { repo.imagens.carregar(it, px) } }
    Box(modifier.size(largura, largura * 1.25f)) {
        Canvas(Modifier.fillMaxSize()) {
            val k = size.width / 120f
            translate(0f, 2.5f * k) { scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) { drawPath(d.casca, Color.Black.copy(alpha = if (c.escuro) .22f else .12f)) } }
            scale(k, k, pivot = androidx.compose.ui.geometry.Offset.Zero) {
                drawPath(d.casca, c.casca)
                drawPath(d.casca, c.cascaFio, style = Stroke(1.5f))
                drawPath(d.sulco, c.sulco, style = Stroke(3f, cap = StrokeCap.Round))
                d.marca?.let { drawPath(it, c.sulco) }
            }
        }
        Box(Modifier.offset(u * d.x, u * d.y).size(u * d.l, u * d.a).clip(RoundedCornerShape(u * d.canto)).background(oklch(.82f, .085f, tom))) {
            val im = img
            if (im != null) Image(
                im, null, Modifier.fillMaxSize(), contentScale = ContentScale.Crop,
                // caixa deitada (N64, SNES): a faixa do console fica à direita, o desenho à esquerda
                alignment = if (im.width > im.height) BiasAlignment(-1f, 0f) else Alignment.Center, filterQuality = FilterQuality.Medium,
            ) else Column(Modifier.fillMaxSize()) {
                val dens = LocalDensity.current
                if (largura >= 80.dp) {
                    // a palavra mais longa cabe inteira: 0,6 é a largura média da letra nesse peso
                    val letra = minOf(14.6f, (d.l - 13f) / (titulo.split(' ', '-').maxOf { it.length } * .6f)).coerceAtLeast(8.5f)
                    Texto(titulo, Tipo.forte.copy(fontSize = with(dens) { (u * letra).toSp() }, lineHeight = with(dens) { (u * letra * 1.06f).toSp() }, fontWeight = FontWeight(750)), Modifier.weight(1f).padding(u * 7f, u * 7f, u * 5f, 0.dp), cor = oklch(.24f, .05f, tom), linhas = if (d.a > 90f) 6 else 3)
                    Texto(if (p.plataforma == Plataformas.OUTROS) "" else p.plataforma, Tipo.miudo.copy(fontSize = with(dens) { (u * 10f).toSp() }, lineHeight = with(dens) { (u * 12f).toSp() }, fontWeight = FontWeight(600)), Modifier.fillMaxWidth().background(oklch(.34f, .06f, tom)).padding(u * 7f, u * 3.2f), cor = oklch(.95f, .03f, tom), linhas = 1)
                } else { Box(Modifier.weight(1f)); Box(Modifier.fillMaxWidth().size(u * 20f).background(oklch(.34f, .06f, tom))) }
            }
        }
    }
}
