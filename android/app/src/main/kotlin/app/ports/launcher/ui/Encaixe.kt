package app.ports.launcher.ui

import android.graphics.Bitmap
import android.graphics.Canvas
import android.graphics.Paint
import android.os.VibrationEffect
import android.os.Vibrator
import android.text.Layout
import android.text.StaticLayout
import android.text.TextPaint
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.BoxWithConstraints
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Offset
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.Size
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.drawscope.scale
import androidx.compose.ui.graphics.toArgb
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import androidx.core.content.res.ResourcesCompat
import app.ports.core.Forma
import app.ports.core.Formas
import app.ports.core.Jogos
import app.ports.core.Plataformas
import app.ports.core.Port
import app.ports.core.Titulo
import app.ports.launcher.R
import app.ports.launcher.dados.Som
import kotlin.math.PI
import kotlin.math.cos
import kotlin.math.pow
import kotlin.math.sin

/* O ENCAIXE — ao jogar, a peça sai de onde está, vem ao centro, dá uma volta e
   entra na fenda da borda de baixo, como num console. Depois dele o jogo abre.

   Tempo (s)   0 ── .46 vem ao centro ── 1.02 gira ── 1.22 respira ── 1.46 encaixa ── 1.78 abre o jogo */
private const val CHEGA = .46f
private const val GIRA = 1.04f
private const val RESPIRA = 1.22f
private const val ENCAIXA = 1.45f
private const val FIM = 1.80f

private fun suave(x: Float) = x.coerceIn(0f, 1f).let { it * it * (3 - 2 * it) }
private fun sai(x: Float) = 1 - (1 - x.coerceIn(0f, 1f)).pow(4)
private fun entra(x: Float) = x.coerceIn(0f, 1f).pow(2.6f)
private fun entre(t: Float, a: Float, b: Float) = ((t - a) / (b - a)).coerceIn(0f, 1f)
private fun mistura(a: Float, b: Float, k: Float) = a + (b - a) * k

/** `de`: onde a peça estava na tela. `aoEncaixar` é chamado quando o jogo pode abrir. */
@Composable
fun Encaixe(p: Port, de: Rect, aoComecar: () -> Unit, aoEncaixar: () -> Unit) {
    val ctx = LocalContext.current
    val repo = LocalRepositorio.current
    val c = cores
    val forma = Formas.de(p.plataforma)
    val etiquetas by produceState<Map<String, Bitmap>?>(null, p.id) { value = etiquetasDe(ctx, repo, p, forma) }
    val tempo = remember { Animatable(0f) }
    var pronto by remember { mutableStateOf(false) }
    val sons = LocalSons.current
    LaunchedEffect(pronto) {
        if (!pronto) return@LaunchedEffect
        aoComecar()
        sons?.pedir(Som.ENCAIXE)
        tempo.animateTo(ENCAIXA, tween((ENCAIXA * 1000).toInt(), easing = LinearEasing))
        if (repo.ajustes.vibrar) ctx.getSystemService(Vibrator::class.java)?.vibrate(VibrationEffect.createPredefined(VibrationEffect.EFFECT_HEAVY_CLICK))
        tempo.animateTo(FIM, tween(((FIM - ENCAIXA) * 1000).toInt(), easing = LinearEasing))
        aoEncaixar()
    }
    BoxWithConstraints(Modifier.fillMaxSize().pointerInput(Unit) { awaitPointerEventScope { while (true) awaitPointerEvent().changes.forEach { it.consume() } } }) {
        val l = constraints.maxWidth.toFloat(); val a = constraints.maxHeight.toFloat()
        val d = LocalDensity.current
        val grande = minOf(a * .62f, l * .8f)
        // a fenda tem a largura da peça com uma folga
        val rasgo = when (forma) { Forma.CARTUCHO -> .755f; Forma.CARTAO -> .735f; Forma.DISCO -> .85f }
        val fenda = with(d) { 34.dp.toPx() } // altura da boca, a partir da borda de baixo
        // fundo: a tela escurece e a luz se concentra na peça; a boca surge embaixo
        Box(Modifier.fillMaxSize().drawBehind {
            val t = tempo.value
            drawRect(c.fundo.copy(alpha = .84f * suave(t / CHEGA)))
            drawCircle(Brush.radialGradient(listOf(c.texto.copy(alpha = .10f * suave(t / CHEGA) * (1 - entre(t, RESPIRA, ENCAIXA))), Color.Transparent), Offset(l / 2, a * .44f), grande * .9f), grande * .9f, Offset(l / 2, a * .44f))
            boca(t, l, a, grande * rasgo, fenda, c, frente = false)
        })
        etiquetas?.let { e ->
            val quadro = remember(e) { { coreografia(tempo.value, forma, de, l, a, grande, fenda) } }
            AndroidView({ Palco3D(it, c.escuro, e, quadro) { pronto = true } }, Modifier.fillMaxSize())
        }
        // a borda do aparelho passa na frente da peça; no clique, a luz corre por ela
        Box(Modifier.fillMaxSize().drawBehind { val t = tempo.value; boca(t, l, a, grande * rasgo, fenda, c, frente = true); drawRect(Color.Black.copy(alpha = suave(entre(t, ENCAIXA + .12f, FIM)))) })
    }
}

private fun coreografia(t: Float, forma: Forma, de: Rect, l: Float, a: Float, grande: Float, fenda: Float): List<Instancia> {
    val vem = sai(t / CHEGA)
    val x0 = de.center.x; val y0 = de.center.y
    val centroY = a * .44f
    val mergulho = entra(entre(t, RESPIRA, ENCAIXA))
    // antes de descer, sobe um pouco; ao bater, afunda e volta (o clique)
    val respiro = -grande * .045f * sin(PI.toFloat() * entre(t, GIRA - .06f, RESPIRA + .04f))
    val clique = if (t > ENCAIXA) grande * .02f * cos((t - ENCAIXA) * 62f) * kotlin.math.exp(-(t - ENCAIXA) * 16f) else 0f
    val giro = suave(entre(t, .16f, GIRA))
    val inclina = 12f * sin(PI.toFloat() * entre(t, .05f, RESPIRA))
    val altura = mistura(de.height, grande, vem)
    val x = mistura(x0, l / 2, vem)
    val frente = grande * .10f * sin(PI.toFloat() * entre(t, .1f, RESPIRA))
    if (forma != Forma.DISCO) {
        // encaixada, ainda sobra um pedaço pra fora, como num portátil
        val sobra = if (forma == Forma.CARTUCHO) .20f else .12f
        val alvo = a - fenda * 1.2f + grande * (.5f - sobra)
        val y = mistura(mistura(y0, centroY, vem) + respiro, alvo, mergulho) + clique
        return listOf(Instancia(if (forma == Forma.CARTUCHO) "cartucho" else "cartao", x, y, frente, altura, inclina * (1 - mergulho), 360f * giro, 0f))
    }
    // CD: sai da capinha, que recua e some; vira, mostra o lado gravado, e entra girando
    val solta = suave(entre(t, .14f, .62f))
    val y = mistura(mistura(y0, centroY, vem) + respiro, a - fenda + grande * .52f, mergulho)
    val k = altura / 150f
    val cd = Instancia("cd", x + (15f * (1 - solta) + 40f * sin(PI.toFloat() * solta)) * k, y, frente + 14f * k * solta, altura * mistura(1f, 1.08f, solta), inclina * (1 - mergulho), 360f * suave(entre(t, .44f, GIRA)), -105f - 345f * suave(entre(t, .1f, ENCAIXA)))
    val some = 1 - suave(entre(t, .34f, .66f))
    if (some <= 0f) return listOf(cd)
    return listOf(cd, Instancia("capinha", x - 30f * k * solta, y + 10f * k * solta, frente - 60f * k * solta, altura * mistura(1f, .9f, solta), inclina, -24f * solta, 0f, some))
}

/** A fenda do aparelho: um rasgo escuro atrás da peça e, na frente dela, a borda do console. */
private fun androidx.compose.ui.graphics.drawscope.DrawScope.boca(t: Float, l: Float, a: Float, larg: Float, fenda: Float, c: Cores, frente: Boolean) {
    val surge = sai(entre(t, GIRA - .40f, GIRA))
    if (surge <= 0f) return
    val um = 1.dp.toPx(); val x = (l - larg) / 2; val desce = (1 - surge) * fenda * 1.6f; val y = a - fenda + desce
    val fundoBoca = fenda * .46f
    if (!frente) {
        // o tampo do aparelho, visto de cima, com a fenda aberta nele
        val topo = y - fundoBoca * 1.9f
        drawRect(Brush.verticalGradient(listOf(clarear(c.plano, .02f), clarear(c.sobe, .05f)), topo, y), Offset(0f, topo), Size(l, y - topo + um))
        drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = if (c.escuro) .22f else .9f), Color.Transparent)), Offset(0f, topo), Size(l, um))
        drawRoundRect(Color.White.copy(alpha = if (c.escuro) .10f else .7f), Offset(x - 2 * um, y - fundoBoca * 1.36f + 1.5f * um), Size(larg + 4 * um, fundoBoca + um), CornerRadius(fundoBoca * .5f))
        drawRoundRect(Brush.verticalGradient(listOf(Color.Black, Color(0xFF0B1112)), y - fundoBoca * 1.4f, y - fundoBoca * .3f), Offset(x - um, y - fundoBoca * 1.4f), Size(larg + 2 * um, fundoBoca), CornerRadius(fundoBoca * .5f))
        return
    }
    val face = y - fundoBoca * .92f
    // só o miolo da fenda é cortado pela frente do aparelho: é por ali que a peça some
    drawRect(Brush.verticalGradient(listOf(clarear(c.sobe, .05f), clarear(c.sobe, .02f)), face, y), Offset(0f, face + fundoBoca * .46f), Size(l, y - face))
    drawRect(Brush.verticalGradient(listOf(c.sobe, escurecer(c.plano, if (c.escuro) .3f else .06f)), y, a + desce), Offset(0f, y), Size(l, a - y + desce))
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, Color.White.copy(alpha = if (c.escuro) .34f else 1f), Color.White.copy(alpha = if (c.escuro) .34f else 1f), Color.Transparent)), Offset(0f, y), Size(l, 1.5f * um))
    if (t < ENCAIXA) return
    val bate = entre(t, ENCAIXA, ENCAIXA + .30f); val forca = (1 - bate).pow(1.5f); val corre = mistura(larg * .5f, l * .75f, sai(bate))
    drawRect(Brush.horizontalGradient(listOf(Color.Transparent, c.bom.copy(alpha = forca), c.texto.copy(alpha = forca), c.bom.copy(alpha = forca), Color.Transparent), l / 2 - corre, l / 2 + corre), Offset(l / 2 - corre, face + fundoBoca * .40f), Size(corre * 2, 3 * um))
    scale(1f, .3f, Offset(l / 2, y)) { drawCircle(Brush.radialGradient(listOf(c.bom.copy(alpha = .38f * forca), Color.Transparent), Offset(l / 2, y), corre), corre, Offset(l / 2, y)) }
}

/** As texturas das malhas de uma peça. */
suspend fun etiquetasDe(ctx: android.content.Context, repo: app.ports.launcher.dados.Repositorio, p: Port, forma: Forma): Map<String, Bitmap> = kotlinx.coroutines.withContext(kotlinx.coroutines.Dispatchers.Default) {
    val capa = p.capaUrl.takeIf { repo.ajustes.capas }?.let { repo.imagens.carregar(it, 700) }?.asAndroidBitmap()
    when (forma) {
        Forma.CARTUCHO -> mapOf("cartucho" to etiqueta(ctx, p, capa, forma))
        Forma.CARTAO -> mapOf("cartao" to etiqueta(ctx, p, capa, forma))
        Forma.DISCO -> mapOf("capinha" to etiqueta(ctx, p, capa, forma), "cd" to face(p, capa))
    }
}

/** A etiqueta como textura, igual à da peça parada. */
private fun etiqueta(ctx: android.content.Context, p: Port, capa: Bitmap?, forma: Forma): Bitmap {
    val j = janelaDe(forma); val k = 640f / j.a; val larg = (j.l * k).toInt(); val alt = 640
    val b = Bitmap.createBitmap(larg, alt, Bitmap.Config.ARGB_8888); val cv = Canvas(b); val tinta = Paint(Paint.ANTI_ALIAS_FLAG or Paint.FILTER_BITMAP_FLAG)
    if (capa != null) { recortar(cv, capa, larg, alt, tinta); return b }
    val titulo = Titulo.semParenteses(p.titulo); val tom = Formas.tom(Jogos.chave(titulo)).toFloat()
    cv.drawColor(oklch(.82f, .085f, tom).toArgb())
    val letra = minOf(14.6f, (j.l - 13f) / (titulo.split(' ', '-').maxOf { it.length } * .65f)).coerceAtLeast(8.5f) * k
    val t = TextPaint(Paint.ANTI_ALIAS_FLAG).apply { typeface = ResourcesCompat.getFont(ctx, R.font.onest); fontVariationSettings = "'wght' 750"; letterSpacing = -.01f; textSize = letra; color = oklch(.24f, .05f, tom).toArgb() }
    val caixa = StaticLayout.Builder.obtain(titulo, 0, titulo.length, t, larg - (12 * k).toInt()).setAlignment(Layout.Alignment.ALIGN_NORMAL).setLineSpacing(0f, .92f).setMaxLines(if (j.a > 90) 6 else 3).build()
    cv.save(); cv.translate(7 * k, 7 * k); caixa.draw(cv); cv.restore()
    val faixa = 18.4f * k; tinta.color = oklch(.34f, .06f, tom).toArgb(); cv.drawRect(0f, alt - faixa, larg.toFloat(), alt.toFloat(), tinta)
    if (p.plataforma != Plataformas.OUTROS) { t.fontVariationSettings = "'wght' 600"; t.textSize = 10 * k; t.color = oklch(.95f, .03f, tom).toArgb(); cv.drawText(p.plataforma, 7 * k, alt - faixa / 2 + 3.6f * k, t) }
    return b
}

private fun face(p: Port, capa: Bitmap?): Bitmap {
    val b = Bitmap.createBitmap(640, 640, Bitmap.Config.ARGB_8888); val cv = Canvas(b)
    if (capa != null) recortar(cv, capa, 640, 640, Paint(Paint.FILTER_BITMAP_FLAG)) else cv.drawColor(oklch(.82f, .085f, Formas.tom(Jogos.chave(Titulo.semParenteses(p.titulo))).toFloat()).toArgb())
    return b
}

/** Preenche cortando o que sobra; caixa deitada guarda o lado esquerdo, como na peça parada. */
private fun recortar(cv: Canvas, capa: Bitmap, l: Int, a: Int, tinta: Paint) {
    val macio = if (capa.config == Bitmap.Config.HARDWARE) capa.copy(Bitmap.Config.ARGB_8888, false) else capa
    val k = maxOf(l / macio.width.toFloat(), a / macio.height.toFloat()); val w = macio.width * k; val h = macio.height * k
    val x = if (macio.width > macio.height) 0f else (l - w) / 2
    cv.drawBitmap(macio, null, android.graphics.RectF(x, (a - h) / 2, x + w, (a + h) / 2), tinta)
}
