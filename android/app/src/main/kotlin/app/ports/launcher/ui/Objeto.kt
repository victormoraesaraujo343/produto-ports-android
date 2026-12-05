package app.ports.launcher.ui

import android.graphics.BitmapFactory
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.BiasAlignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.Shape
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.layout.boundsInWindow
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.platform.LocalContext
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
import app.ports.launcher.R
import app.ports.launcher.dados.Repositorio
import java.util.concurrent.ConcurrentHashMap

val LocalRepositorio = compositionLocalOf<Repositorio> { error("Repositorio não entregue à tela") }

/* O JOGO COMO OBJETO (D-012) — cartucho, cartão ou CD na capinha. As peças são
   modeladas no Blender (ferramentas/3d) numa grade de 120 × 150; parada, a peça
   é uma imagem, e a capa entra na etiqueta com a luz do render por cima. */

/** A janela da etiqueta na grade: onde a capa entra. */
class Janela(val x: Float, val y: Float, val l: Float, val a: Float, val canto: Float)
fun janelaDe(f: Forma) = when (f) {
    Forma.CARTUCHO -> Janela(13.8f, 16.5f, 92.4f, 84f, 9f)
    Forma.CARTAO -> Janela(16.8f, 18.8f, 86.4f, 108f, 5f)
    Forma.DISCO -> Janela(14.5f, 9.5f, 80.5f, 131f, 2f)
}

/** As imagens das peças, lidas uma vez só. Com mipmap, pra ficarem limpas em qualquer tamanho. */
private val imagens = ConcurrentHashMap<Int, ImageBitmap>()
@Composable
private fun peca(id: Int): ImageBitmap {
    val ctx = LocalContext.current
    return imagens.getOrPut(id) { BitmapFactory.decodeResource(ctx.resources, id).also { it.setHasMipMap(true) }.asImageBitmap() }
}

/** Onde cada peça está na tela: é de lá que ela sai voando ao jogar. */
class PecasNaTela {
    internal val onde = HashMap<String, androidx.compose.ui.layout.LayoutCoordinates>()
    /** Medido na hora: a peça pode ter andado sem a tela ser montada de novo. */
    fun lugarDe(id: String): Rect? = onde[id]?.takeIf { it.isAttached }?.boundsInWindow()
    var voando by mutableStateOf<String?>(null)
}
val LocalPecasNaTela = compositionLocalOf { PecasNaTela() }

/** `destaque`: peça em foco. No CD, ele sai um pouco mais da capinha. `origem`: é desta que a peça sai ao jogar. */
@Composable
fun Objeto(p: Port, largura: Dp, modifier: Modifier = Modifier, destaque: Boolean = false, origem: Boolean = false, previa: String? = null) {
    val repo = LocalRepositorio.current
    val c = cores
    val capas = repo.ajustes.capas
    val forma = Formas.de(p.plataforma)
    val j = janelaDe(forma)
    val titulo = remember(p.titulo) { Titulo.semParenteses(p.titulo) }
    val tom = remember(titulo) { Formas.tom(Jogos.chave(titulo)).toFloat() }
    val u = largura / 120f // unidade da grade
    val px = with(LocalDensity.current) { largura.roundToPx() }
    LaunchedEffect(p.id, capas) { if (capas) repo.pedirCapa(p.id) }
    val url = previa ?: p.capaUrl.takeIf { capas }
    // cada endereço tem o próprio estado: a capa do jogo anterior nunca aparece na peça do novo
    var img by remember(url, px) { mutableStateOf(url?.let { repo.imagens.pronta(it, px) }) }
    LaunchedEffect(url, px) { if (img == null && url != null) img = repo.imagens.carregarInsistindo(url, px) }
    val luz = acende(url to px, img != null)
    val acesa = { luz.value }
    // a capa desenhada fica embaixo só enquanto a imagem acende; o sim/não muda duas vezes, e não a cada quadro
    val acendendo by remember(luz) { androidx.compose.runtime.derivedStateOf { luz.value < 1f } }
    val pecas = LocalPecasNaTela.current
    // a tela que sai não apaga o lugar que a que entrou já marcou
    val meu = remember(p.id) { arrayOfNulls<androidx.compose.ui.layout.LayoutCoordinates>(1) }
    if (origem) DisposableEffect(p.id) { onDispose { if (pecas.onde[p.id] === meu[0]) pecas.onde.remove(p.id) } }
    if (repo.ajustes.capasSimples) return Box(
        modifier.size(largura, largura * 1.25f).graphicsLayer { alpha = if (origem && pecas.voando == p.id) 0f else 1f }, contentAlignment = Alignment.Center,
    ) { CapaPlana(p, titulo, tom, img, url, largura * 1.25f, acesa, acendendo, if (origem) Modifier.onGloballyPositioned { meu[0] = it; pecas.onde[p.id] = it } else Modifier) }
    Box(
        modifier.size(largura, largura * 1.25f)
            .then(if (origem) Modifier.onGloballyPositioned { meu[0] = it; pecas.onde[p.id] = it } else Modifier)
            .graphicsLayer { alpha = if (origem && pecas.voando == p.id) 0f else 1f }
            // sombra de contato: prende a peça no plano em que ela está
            .drawBehind {
                val k = size.width / 120f
                scale(1f, .14f, Offset(size.width / 2, size.height * .985f)) {
                    drawCircle(Brush.radialGradient(listOf(Color.Black.copy(alpha = if (c.escuro) .55f else .26f), Color.Transparent), Offset(size.width / 2, size.height * .985f), 66f * k), 66f * k, Offset(size.width / 2, size.height * .985f))
                }
            },
    ) {
        if (forma == Forma.DISCO) {
            val sai by animateFloatAsState(if (destaque) 15f else 4f, spring(.62f, 260f), label = "cd")
            Box(Modifier.offset { androidx.compose.ui.unit.IntOffset((sai * size(largura)).toInt(), 0) }.size(largura, u * 150f).graphicsLayer { rotationZ = sai * 7f }) {
                Image(peca(if (c.escuro) R.drawable.peca_cd_escuro else R.drawable.peca_cd_claro), null, Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium)
                Anel(Modifier.offset(u * 6f, u * 21f).size(u * 108f)) { Capa(p, titulo, tom, img, u, 0f, forma, acesa, acendendo); Image(peca(R.drawable.peca_luz_cd), null, Modifier.fillMaxSize()) }
            }
        }
        Image(peca(cascaDe(forma, c.escuro)), null, Modifier.fillMaxSize(), filterQuality = FilterQuality.Medium)
        Box(Modifier.offset(u * j.x, u * j.y).size(u * j.l, u * j.a).clip(RoundedCornerShape(if (forma == Forma.CARTUCHO) u * 9f else u * j.canto, if (forma == Forma.CARTUCHO) u * 9f else u * j.canto, u * minOf(j.canto, 4f), u * minOf(j.canto, 4f)))) {
            Capa(p, titulo, tom, img, u, j.a, forma, acesa, acendendo)
            Image(peca(when (forma) { Forma.CARTUCHO -> R.drawable.peca_luz_cartucho; Forma.CARTAO -> R.drawable.peca_luz_cartao; Forma.DISCO -> R.drawable.peca_luz_capinha }), null, Modifier.fillMaxSize(), contentScale = ContentScale.FillBounds)
            // a borda do rebaixo faz sombra na etiqueta
            Box(Modifier.fillMaxSize().drawBehind { drawRect(Brush.verticalGradient(listOf(Color.Black.copy(alpha = .34f), Color.Transparent), endY = 3.4f * size.width / j.l)); drawRect(Color.Black.copy(alpha = .2f), style = Stroke(.8f * size.width / j.l)) })
        }
    }
}

private fun androidx.compose.ui.unit.Density.size(largura: Dp) = largura.toPx() / 120f

private fun cascaDe(f: Forma, escuro: Boolean) = when (f) {
    Forma.CARTUCHO -> if (escuro) R.drawable.peca_cartucho_escuro else R.drawable.peca_cartucho_claro
    Forma.CARTAO -> if (escuro) R.drawable.peca_cartao_escuro else R.drawable.peca_cartao_claro
    Forma.DISCO -> if (escuro) R.drawable.peca_capinha_escuro else R.drawable.peca_capinha_claro
}

/** Recorta o conteúdo na área impressa do CD. */
@Composable
private fun Anel(modifier: Modifier, conteudo: @Composable () -> Unit) = Box(modifier.clip(FormaDeAnel)) { conteudo() }
private val FormaDeAnel: Shape = object : Shape {
    override fun createOutline(size: Size, layoutDirection: androidx.compose.ui.unit.LayoutDirection, density: androidx.compose.ui.unit.Density) = androidx.compose.ui.graphics.Outline.Generic(
        androidx.compose.ui.graphics.Path().apply {
            val k = size.width / 108f
            fillType = androidx.compose.ui.graphics.PathFillType.EvenOdd
            addOval(Rect(Offset(size.width / 2, size.height / 2), 52.6f * k)); addOval(Rect(Offset(size.width / 2, size.height / 2), 12.5f * k))
        },
    )
}

@Composable
private fun Capa(p: Port, titulo: String, tom: Float, img: ImageBitmap?, u: Dp, altura: Float, forma: Forma, acesa: () -> Float, acendendo: Boolean) = Box(Modifier.fillMaxSize()) {
    // a desenhada só fica embaixo enquanto a imagem acende
    if (img == null || acendendo) Desenho(p, titulo, tom, u, altura, forma)
    if (img != null) Image(
        img, null, Modifier.fillMaxSize().graphicsLayer { alpha = acesa() }, contentScale = ContentScale.Crop,
        // caixa deitada (N64, SNES): a faixa do console fica à direita, o desenho à esquerda
        alignment = if (img.width > img.height) BiasAlignment(-1f, 0f) else Alignment.Center, filterQuality = FilterQuality.Medium,
    )
}

/** A capa feita de cor e nome, enquanto não há imagem (ou sem capas). */
@Composable
private fun Desenho(p: Port, titulo: String, tom: Float, u: Dp, altura: Float, forma: Forma) {
    Column(Modifier.fillMaxSize().background(oklch(.82f, .085f, tom))) {
        if (altura == 0f) return@Column // a face do CD fica só na cor: o nome está na capinha
        val dens = LocalDensity.current
        if (u >= .66f.dp) {
            // a palavra mais longa cabe inteira: 0,65 é a largura média da letra nesse peso
            val letra = minOf(14.6f, (janelaDe(forma).l - 13f) / (titulo.split(' ', '-').maxOf { it.length } * .65f)).coerceAtLeast(8.5f)
            Texto(titulo, Tipo.forte.copy(fontSize = with(dens) { (u * letra).toSp() }, lineHeight = with(dens) { (u * letra * 1.06f).toSp() }, fontWeight = FontWeight(750)), Modifier.weight(1f).padding(u * 7f, u * 7f, u * 5f, 0.dp), cor = oklch(.24f, .05f, tom), linhas = if (altura > 90f) 6 else 3)
            Texto(if (p.plataforma == Plataformas.OUTROS) "" else p.plataforma, Tipo.miudo.copy(fontSize = with(dens) { (u * 10f).toSp() }, lineHeight = with(dens) { (u * 12f).toSp() }, fontWeight = FontWeight(600)), Modifier.fillMaxWidth().background(oklch(.34f, .06f, tom)).padding(u * 7f, u * 3.2f), cor = oklch(.95f, .03f, tom), linhas = 1)
        } else { Box(Modifier.weight(1f)); Box(Modifier.fillMaxWidth().height(u * 20f).background(oklch(.34f, .06f, tom))) }
    }
}
