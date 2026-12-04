package app.ports.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.text.BasicText
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.ColorFilter
import androidx.compose.ui.graphics.colorspace.ColorSpaces
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import app.ports.core.Nivel
import app.ports.launcher.R
import kotlin.math.cos
import kotlin.math.sin

/* TEMA — os mesmos valores de laboratorio/v2/estilo.css (D-012), em OKLCH.
   Petróleo quase neutro no fundo, creme no que se aperta, cor só quando é estado. */

fun oklch(l: Float, c: Float, h: Float, alfa: Float = 1f): Color {
    val r = Math.toRadians(h.toDouble())
    return Color(l, (c * cos(r)).toFloat(), (c * sin(r)).toFloat(), alfa, ColorSpaces.Oklab).convert(ColorSpaces.Srgb)
}

class Cores(
    val escuro: Boolean,
    val fundo: Color, val plano: Color, val sobe: Color, val afunda: Color,
    val texto: Color, val texto2: Color, val fio: Color, val brilho: Color,
    val prim: Color, val naPrim: Color, val primPe: Color,
    val bom: Color, val meio: Color, val ruim: Color, val neutro: Color,
    val casca: Color, val cascaFio: Color, val sulco: Color,
) {
    fun de(n: Nivel): Color = when (n) {
        Nivel.VALE -> bom
        Nivel.RESSALVAS, Nivel.PEDE_MAIS -> meio
        Nivel.CEDO, Nivel.SEM_AVALIACAO -> neutro
        Nivel.NAO_VALE, Nivel.NAO_RODA -> ruim
    }
}

val Escuro = Cores(
    true,
    fundo = oklch(.2f, .022f, 205f), plano = oklch(.252f, .024f, 205f), sobe = oklch(.318f, .026f, 205f), afunda = oklch(.17f, .02f, 205f),
    texto = oklch(.965f, .012f, 95f), texto2 = oklch(.79f, .018f, 200f), fio = oklch(.95f, .02f, 200f, .1f), brilho = Color.White.copy(alpha = .06f),
    prim = oklch(.95f, .024f, 95f), naPrim = oklch(.22f, .03f, 205f), primPe = oklch(.8f, .035f, 95f),
    bom = oklch(.85f, .13f, 168f), meio = oklch(.85f, .13f, 82f), ruim = oklch(.77f, .13f, 25f), neutro = oklch(.84f, .03f, 230f),
    casca = oklch(.43f, .022f, 205f), cascaFio = oklch(.56f, .022f, 205f), sulco = oklch(.31f, .022f, 205f),
)
val Claro = Cores(
    false,
    fundo = oklch(.915f, .009f, 200f), plano = oklch(.972f, .005f, 200f), sobe = oklch(.885f, .012f, 200f), afunda = oklch(.86f, .013f, 200f),
    texto = oklch(.25f, .032f, 205f), texto2 = oklch(.45f, .026f, 205f), fio = oklch(.25f, .03f, 205f, .13f), brilho = Color.White.copy(alpha = .8f),
    prim = oklch(.31f, .04f, 205f), naPrim = oklch(.975f, .012f, 95f), primPe = oklch(.2f, .035f, 205f),
    bom = oklch(.46f, .1f, 165f), meio = oklch(.49f, .1f, 65f), ruim = oklch(.5f, .17f, 25f), neutro = oklch(.45f, .04f, 240f),
    casca = oklch(.78f, .014f, 200f), cascaFio = oklch(.9f, .01f, 200f), sulco = oklch(.66f, .018f, 200f),
)
val LocalCores = staticCompositionLocalOf { Escuro }
val cores: Cores @Composable get() = LocalCores.current

@OptIn(ExperimentalTextApi::class)
private fun peso(p: Int) = Font(R.font.onest, FontWeight(p), variationSettings = FontVariation.Settings(FontVariation.weight(p)))
val Onest = FontFamily(peso(450), peso(500), peso(600), peso(650), peso(700), peso(750))

/** Os papéis de texto do app. Nada define tamanho solto na tela. */
object Tipo {
    private fun t(tam: Float, p: Int, linha: Float, entre: Float = 0f) =
        TextStyle(fontFamily = Onest, fontSize = tam.sp, fontWeight = FontWeight(p), lineHeight = (tam * linha).sp, letterSpacing = (tam * entre).sp)
    val titulo = t(28f, 700, 1.1f, -.022f)
    val subtitulo = t(20f, 700, 1.15f, -.01f)
    val secao = t(15.5f, 650, 1.25f)
    val forte = t(16f, 650, 1.25f)
    val corpo = t(15f, 500, 1.35f)
    val miudo = t(13.5f, 450, 1.3f)
    val botao = t(15.5f, 650, 1.2f)
    val trilho = t(11.5f, 600, 1.2f)
}

@Composable
fun Texto(t: String, estilo: TextStyle = Tipo.corpo, modifier: Modifier = Modifier, cor: Color = cores.texto, linhas: Int = Int.MAX_VALUE, alinhar: TextAlign = TextAlign.Start) =
    BasicText(t, modifier, style = estilo.copy(color = cor, textAlign = alinhar), maxLines = linhas, overflow = TextOverflow.Ellipsis)

@Composable
fun Icone(id: Int, tam: Dp = 24.dp, cor: Color = cores.texto, modifier: Modifier = Modifier) =
    Image(painterResource(id), null, modifier.size(tam), colorFilter = ColorFilter.tint(cor))
