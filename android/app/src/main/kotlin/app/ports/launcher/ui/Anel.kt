package app.ports.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.geometry.CornerRadius
import androidx.compose.ui.geometry.Rect
import androidx.compose.ui.geometry.lerp
import androidx.compose.ui.graphics.drawscope.Stroke
import androidx.compose.ui.layout.LayoutCoordinates
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.util.lerp

/**
 * O anel do foco é um só por tela (ou gaveta): ele anda de um item pro outro,
 * em vez de apagar num e acender no outro. Assim o olho segue pra onde foi.
 */
@Stable
class Anel {
    internal class Lugar(val onde: () -> LayoutCoordinates?, val raio: Dp, val folga: Dp)
    internal var casa: LayoutCoordinates? = null
    internal var lugar by mutableStateOf<Lugar?>(null)
    /** Sobe quando o item em foco muda de posição (a lista rolou). */
    internal var rolou by mutableIntStateOf(0)
    internal var de: Rect? = null
    internal var deRaio = 0f
    internal var visto: Rect? = null
    internal var vistoRaio = 0f

    /** Acabou de mudar de item e o passo ainda não começou: este quadro é desenhado no ponto de partida. */
    internal var recem = false

    internal fun pousar(l: Lugar) { de = visto; deRaio = vistoRaio; recem = true; lugar = l }
    internal fun sair(l: Lugar?) { if (lugar === l) lugar = null }
}
val LocalAnel = staticCompositionLocalOf<Anel?> { null }

/** O recipiente em que o anel anda. Tudo que se aperta dentro dele usa o mesmo anel. */
fun Modifier.comAnel(anel: Anel): Modifier = composed {
    val c = cores
    val controle = comControle
    val passo = remember { Animatable(1f) }
    val l = anel.lugar
    // quem some guarda o último lugar, pra apagar onde estava
    val ultimo = remember { arrayOfNulls<Anel.Lugar>(1) }
    if (l != null) ultimo[0] = l
    val luz by animateFloatAsState(if (l != null && controle) 1f else 0f, if (l != null) spring(1f, 900f) else tween(110), label = "anel") { if (it == 0f) anel.visto = null }
    LaunchedEffect(l) { if (l != null) { passo.snapTo(0f); anel.recem = false; passo.animateTo(1f, spring(.86f, 620f)) } }
    onGloballyPositioned { anel.casa = it }.drawWithContent {
        drawContent()
        // lidos antes de qualquer saída: quem sai sem ler não é chamado de novo quando eles mudam
        anel.rolou; val luzAgora = luz; val passoAgora = passo.value
        val casa = anel.casa?.takeIf { it.isAttached } ?: return@drawWithContent
        val alvo = ultimo[0] ?: return@drawWithContent
        val item = alvo.onde()?.takeIf { it.isAttached } ?: return@drawWithContent
        if (luzAgora < .01f) return@drawWithContent
        val g = (alvo.folga + 1.5.dp).toPx()
        val p = casa.localPositionOf(item, androidx.compose.ui.geometry.Offset.Zero)
        val fim = Rect(p.x - g, p.y - g, p.x + item.size.width + g, p.y + item.size.height + g)
        val fimRaio = alvo.raio.toPx() + g
        val de = anel.de
        // longe demais pra ser o mesmo passo: chega de fora e assenta, sem atravessar a tela
        val perto = de != null && (de.center - fim.center).getDistance() < 460.dp.toPx()
        val k = if (anel.recem) 0f else passoAgora
        val r = if (perto) lerp(de!!, fim, k) else fim.inflate((1 - k) * 7.dp.toPx())
        val raio = if (perto) lerp(anel.deRaio, fimRaio, k) else fimRaio + (1 - k) * 7.dp.toPx()
        anel.visto = r; anel.vistoRaio = raio
        val a = if (perto) luzAgora else luzAgora * k.coerceIn(0f, 1f)
        val canto = CornerRadius(raio.coerceAtMost(minOf(r.width, r.height) / 2))
        // um halo curto descola o anel do fundo
        drawRoundRect(c.texto.copy(alpha = .07f * a), r.topLeft, r.size, canto, Stroke(13.dp.toPx())); drawRoundRect(c.texto.copy(alpha = .10f * a), r.topLeft, r.size, canto, Stroke(7.dp.toPx()))
        drawRoundRect(c.texto.copy(alpha = a), r.topLeft, r.size, canto, Stroke(2.75.dp.toPx()))
    }
}

/** Avisa o anel onde o item está, enquanto ele tem o foco. */
@Composable
internal fun rememberLugar(raio: Dp, folga: Dp): Pair<Array<LayoutCoordinates?>, Anel.Lugar> = remember(raio, folga) { arrayOfNulls<LayoutCoordinates>(1).let { c -> c to Anel.Lugar({ c[0] }, raio, folga) } }
