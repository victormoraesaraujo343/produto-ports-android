package app.ports.launcher.ui

import androidx.compose.ui.draw.shadow
import androidx.compose.foundation.border
import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
import androidx.compose.animation.core.Animatable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.animation.core.animateDpAsState
import androidx.compose.animation.core.animateFloat
import androidx.compose.animation.core.infiniteRepeatable
import androidx.compose.animation.core.rememberInfiniteTransition
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.layout.positionInParent
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.graphics.Brush
import androidx.compose.runtime.remember
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.drawBehind
import androidx.compose.ui.draw.drawWithContent
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ports.core.Selo
import app.ports.core.Situacao
import app.ports.launcher.R

/* ------------------------------------------------------------ botões do controle (Kenney, CC0) */
enum class Botao { A, B, X, Y, L, R, MENU, SELECT }

private fun desenho(b: Botao, e: Entrada): Int = when (e) {
    Entrada.PLAYSTATION -> when (b) { Botao.A -> R.drawable.bt_playstation_a; Botao.B -> R.drawable.bt_playstation_b; Botao.X -> R.drawable.bt_playstation_x; Botao.Y -> R.drawable.bt_playstation_y; Botao.L -> R.drawable.bt_playstation_l; Botao.R -> R.drawable.bt_playstation_r; Botao.MENU -> R.drawable.bt_playstation_menu; Botao.SELECT -> R.drawable.bt_playstation_select }
    Entrada.NINTENDO -> when (b) { Botao.A -> R.drawable.bt_nintendo_a; Botao.B -> R.drawable.bt_nintendo_b; Botao.X -> R.drawable.bt_nintendo_x; Botao.Y -> R.drawable.bt_nintendo_y; Botao.L -> R.drawable.bt_nintendo_l; Botao.R -> R.drawable.bt_nintendo_r; Botao.MENU -> R.drawable.bt_nintendo_menu; Botao.SELECT -> R.drawable.bt_nintendo_select }
    else -> when (b) { Botao.A -> R.drawable.bt_xbox_a; Botao.B -> R.drawable.bt_xbox_b; Botao.X -> R.drawable.bt_xbox_x; Botao.Y -> R.drawable.bt_xbox_y; Botao.L -> R.drawable.bt_xbox_l; Botao.R -> R.drawable.bt_xbox_r; Botao.MENU -> R.drawable.bt_xbox_menu; Botao.SELECT -> R.drawable.bt_xbox_select }
}

/** Some quando o jogador está tocando a tela (P-23). */
@Composable
fun Glifo(b: Botao, tam: Dp = 25.dp, cor: Color = cores.texto) {
    val e = LocalEntrada.current.atual
    if (e != Entrada.TOQUE) Icone(desenho(b, e), tam, cor)
}

@Composable
fun Dicas(vararg itens: Pair<Botao, String>, modifier: Modifier = Modifier) {
    if (!comControle) return
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        itens.forEach { (b, t) -> Row(horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) { Glifo(b); Texto(t, Tipo.miudo, cor = cores.texto2) } }
    }
}

/* ------------------------------------------------------------ superfícies */

/** Uma superfície que se destaca do fundo: luz em cima, corpo em degradê, sombra embaixo. A sombra é a do sistema, feita pela GPU. */
@Composable
fun Modifier.relevo(raio: Dp = 20.dp, alto: Color = cores.planoAlto, baixo: Color = cores.plano, sombra: Dp = 8.dp): Modifier {
    val c = cores
    val forma = RoundedCornerShape(raio)
    // no modo leve, sem sombra borrada: o relevo fica no degradê e no fio de luz (#15)
    return then(if (sombra == 0.dp || LocalRepositorio.current.ajustes.leve) Modifier else Modifier.shadow(sombra, forma, clip = false, ambientColor = c.sombra, spotColor = c.sombra))
        .clip(forma).background(Brush.verticalGradient(listOf(alto, baixo))).border(1.dp, Brush.verticalGradient(listOf(c.brilho, Color.Transparent)), forma)
}

/** Um lugar cavado: campo de texto, trilho de segmentos. */
@Composable
fun Modifier.cavado(raio: Dp = 14.dp): Modifier {
    val c = cores
    val forma = RoundedCornerShape(raio)
    return clip(forma).background(c.afunda.copy(alpha = if (c.escuro) .72f else .9f)).border(1.dp, Brush.verticalGradient(listOf(c.sombra.copy(alpha = if (c.escuro) .35f else .12f), c.fio)), forma)
}

enum class Estilo { PRIMARIO, COMUM, PERIGO }

@Composable
fun BotaoTexto(
    texto: String, foco: String, modifier: Modifier = Modifier, estilo: Estilo = Estilo.COMUM, icone: Int? = null,
    tecla: Botao? = null, inicial: Boolean = false, acima: FocusRequester? = null, reserva: String? = null, ligado: Boolean = true, aoApertar: () -> Unit,
) {
    val c = cores
    val prim = estilo == Estilo.PRIMARIO
    val tinta = when (estilo) { Estilo.PRIMARIO -> c.naPrim; Estilo.PERIGO -> c.ruim; Estilo.COMUM -> c.texto }
    Row(
        modifier.heightIn(min = 50.dp).graphicsLayer { alpha = if (ligado) 1f else .45f }.apertavel(foco, inicial, ligado = ligado, acima = acima, reserva = reserva, aoApertar = aoApertar).relevo(14.dp, if (prim) c.primAlto else c.sobeAlto, if (prim) c.prim else c.sobe, if (prim) 10.dp else 5.dp)
            // o pé mais escuro dá corpo ao botão principal
            .drawBehind { if (prim) drawRect(c.primPe, topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 3.dp.toPx())) }
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) Icone(icone, 22.dp, tinta)
        Texto(texto, Tipo.botao, Modifier.weight(1f, fill = false), cor = tinta, linhas = 1)
        if (tecla != null) Glifo(tecla, 25.dp, tinta)
    }
}

@Composable
fun BotaoIcone(icone: Int, rotulo: String, foco: String, modifier: Modifier = Modifier, fundo: Boolean = true, inicial: Boolean = false, conta: Int = 0, reserva: String? = null, aoApertar: () -> Unit) = Box(
    modifier.size(50.dp).apertavel(foco, inicial, rotulo = rotulo, reserva = reserva, aoApertar = aoApertar).then(if (fundo) Modifier.relevo(14.dp, cores.sobeAlto, cores.sobe, 5.dp) else Modifier),
    contentAlignment = Alignment.Center,
) {
    Icone(icone)
    if (conta > 0) Box(Modifier.align(Alignment.TopEnd).padding(3.dp).heightIn(min = 17.dp).widthIn(min = 17.dp).clip(CircleShape).background(cores.prim).padding(horizontal = 3.dp), contentAlignment = Alignment.Center) { Texto("$conta", Tipo.trilho, cor = cores.naPrim, linhas = 1) }
}

/** Linha que se aperta: ícone, texto e o que houver à direita. */
@Composable
fun Linha(
    titulo: String, foco: String, modifier: Modifier = Modifier, icone: Int? = null, sub: String? = null, cor: Color = cores.texto, corIcone: Color = cor, inicial: Boolean = false,
    papel: Role = Role.Button, selecionado: Boolean? = null, aoApertar: () -> Unit, fim: @Composable RowScope.() -> Unit = {},
) = Row(
    modifier.fillMaxWidth().heightIn(min = 54.dp).apertavel(foco, inicial, papel = papel, selecionado = selecionado, folga = (-2).dp, aoApertar = aoApertar).padding(horizontal = 14.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (icone != null) Icone(icone, 24.dp, corIcone)
    Column(Modifier.weight(1f)) {
        Texto(titulo, Tipo.forte, cor = cor, linhas = 2)
        if (sub != null) Texto(sub, Tipo.miudo, cor = cores.texto2, linhas = 2)
    }
    fim()
}

@Composable
fun Chave(titulo: String, foco: String, ligada: Boolean, icone: Int? = null, sub: String? = null, inicial: Boolean = false, aoMudar: (Boolean) -> Unit) {
    val c = cores
    val x by animateDpAsState(if (ligada) 20.dp else 0.dp, spring(.6f, 600f), label = "chave")
    val trilha by animateColorAsState(if (ligada) c.bom else c.afunda, tween(180), label = "trilha")
    Linha(titulo, foco, icone = icone, sub = sub, inicial = inicial, papel = Role.Switch, selecionado = ligada, aoApertar = { aoMudar(!ligada) }) {
        Box(Modifier.size(52.dp, 32.dp).clip(CircleShape).background(trilha).border(1.dp, c.fio, CircleShape).padding(4.dp)) {
            Box(Modifier.offset(x = x).size(24.dp).shadow(3.dp, CircleShape).clip(CircleShape).background(if (ligada) c.planoAlto else c.texto2), contentAlignment = Alignment.Center) { if (ligada) Icone(R.drawable.ph_check, 14.dp, c.bom) }
        }
    }
}

class Opcao<T>(val valor: T, val nome: String, val icone: Int? = null, val iconeAtivo: Int? = icone)

@Composable
fun <T> Segmentos(foco: String, opcoes: List<Opcao<T>>, atual: T?, modifier: Modifier = Modifier, aoEscolher: (T) -> Unit) {
    val c = cores
    val lugares = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
    val dens = LocalDensity.current
    Box(modifier.cavado(15.dp).padding(4.dp)) {
        val qual = opcoes.indexOfFirst { it.valor == atual }
        lugares[qual]?.let { (x, l) ->
            val px by animateDpAsState(with(dens) { x.toDp() }, spring(.75f, 520f), label = "segX")
            val pl by animateDpAsState(with(dens) { l.toDp() }, spring(.75f, 520f), label = "segL")
            Box(Modifier.offset(x = px).size(pl, 44.dp).relevo(11.dp, c.sobeAlto, c.sobe, 3.dp))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            opcoes.forEachIndexed { i, o ->
                val sel = i == qual
                Row(
                    Modifier.weight(o.nome.length + 5f).onGloballyPositioned { lugares[i] = it.positionInParent().x.toInt() to it.size.width }.height(44.dp)
                        .apertavel("$foco-${o.nome}", raio = 11.dp, folga = (-3).dp, papel = Role.RadioButton, selecionado = sel) { aoEscolher(o.valor) }.padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                ) {
                    (if (sel) o.iconeAtivo else o.icone)?.let { Icone(it, 20.dp, if (sel) c.texto else c.texto2) }
                    Texto(o.nome, Tipo.miudoForte, cor = if (sel) c.texto else c.texto2, linhas = 1)
                }
            }
        }
    }
}

@Composable
fun Filtro(nome: String, foco: String, ativo: Boolean, fim: Int? = null, aoApertar: () -> Unit) = Row(
    Modifier.height(52.dp).apertavel(foco, selecionado = ativo, aoApertar = aoApertar).then(if (ativo) Modifier.relevo(14.dp, cores.sobeAlto, cores.sobe, 3.dp) else Modifier).padding(horizontal = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) { Texto(nome, Tipo.forte.copy(fontSize = Tipo.corpo.fontSize), cor = if (ativo) cores.texto else cores.texto2, linhas = 1); if (fim != null) Icone(fim, 16.dp, cores.texto2) }

/* ------------------------------------------------------------ selo: funciona neste aparelho? Ícone e palavra, nunca só cor (P-42) */
fun iconeDe(s: Situacao): Int = when (s) {
    Situacao.FUNCIONA -> R.drawable.ph_seal_check_fill
    Situacao.DEVE_FUNCIONAR -> R.drawable.ph_check_circle
    Situacao.EM_PARTE -> R.drawable.ph_warning_circle_fill
    Situacao.EXPERIMENTAL -> R.drawable.ph_flask_fill
    Situacao.NAO_FUNCIONA -> R.drawable.ph_prohibit_fill
}

/** `comQuem`: diz também quem falou. Sem informação, não há selo. */
@Composable
fun EtiquetaDoSelo(s: Selo?, modifier: Modifier = Modifier, comQuem: Boolean = false) {
    if (s == null) return
    val cor = cores.de(s.situacao)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icone(iconeDe(s.situacao), 18.dp, cor)
        Texto(s.situacao.nome, Tipo.miudoForte, cor = cor, linhas = 1)
        if (comQuem) s.quem.texto?.let { Texto(it, Tipo.miudo, Modifier.padding(start = 5.dp), cor = cores.texto2, linhas = 1) }
    }
}

/* ------------------------------------------------------------ progresso e espera */
@Composable
fun BarraDownload(texto: String, pct: Int, modifier: Modifier = Modifier) {
    val c = cores
    val ate by animateFloatAsState(pct / 100f, tween(300), label = "pct")
    Row(
        modifier.height(50.dp).cavado().drawBehind { drawRect(Brush.verticalGradient(listOf(c.sobeAlto, c.sobe)), size = size.copy(width = size.width * ate)); if (ate > .01f) drawRect(c.bom, androidx.compose.ui.geometry.Offset(size.width * ate - 2.dp.toPx(), 0f), size.copy(width = 2.dp.toPx())) }.padding(horizontal = 18.dp),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Texto(texto, Tipo.botao, Modifier.weight(1f), linhas = 1)
        if (pct < 100) Texto("$pct%", Tipo.botao.copy(fontFeatureSettings = "tnum")) else Girando(22.dp)
    }
}

@Composable
fun Girando(tam: Dp = 28.dp) {
    val g by rememberInfiniteTransition(label = "espera").animateFloat(0f, 360f, infiniteRepeatable(tween(900, easing = LinearEasing)), label = "giro")
    Icone(R.drawable.ph_arrows_clockwise, tam, cores.texto2, Modifier.graphicsLayer { rotationZ = g })
}

/** Vazio ou erro: um ícone, o que houve e a saída. */
@Composable
fun Vazio(icone: Int, texto: String, modifier: Modifier = Modifier, acao: (@Composable ColumnScope.() -> Unit)? = null) =
    Column(modifier.padding(24.dp), verticalArrangement = Arrangement.spacedBy(14.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) {
        Icone(icone, 52.dp, cores.texto2); Texto(texto, Tipo.secao); acao?.invoke(this)
    }

@Composable
fun FioHorizontal(modifier: Modifier = Modifier) = Box(modifier.fillMaxWidth().height(1.dp).background(cores.fio))

/** Uma etiqueta que leva a um lugar ou liga uma escolha. */
@Composable
fun Etiqueta(nome: String, foco: String, modifier: Modifier = Modifier, ligada: Boolean = false, icone: Int? = null, inicial: Boolean = false, aoApertar: () -> Unit) = Row(
    modifier.height(40.dp).apertavel(foco, inicial, raio = 20.dp, selecionado = if (ligada) true else null, aoApertar = aoApertar)
        .relevo(20.dp, if (ligada) cores.primAlto else cores.sobeAlto, if (ligada) cores.prim else cores.sobe, 3.dp).padding(horizontal = 15.dp),
    horizontalArrangement = Arrangement.spacedBy(7.dp), verticalAlignment = Alignment.CenterVertically,
) {
    val tinta = if (ligada) cores.naPrim else cores.texto
    if (icone != null) Icone(icone, 18.dp, if (ligada) tinta else cores.texto2)
    Texto(nome, Tipo.miudoForte, cor = tinta, linhas = 1)
}

/** Uma linha da coluna da esquerda: seção, filtro ou grupo. */
@Composable
fun ItemLateral(nome: String, foco: String, ativo: Boolean, icone: Int? = null, n: Int? = null, inicial: Boolean = false, aoFocar: () -> Unit = {}, aoApertar: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 46.dp).apertavel(foco, inicial, raio = 14.dp, folga = 0.dp, papel = Role.Tab, selecionado = ativo, aoFocar = aoFocar, aoApertar = aoApertar)
        .then(if (ativo) Modifier.relevo(14.dp, cores.sobeAlto, cores.sobe, 4.dp) else Modifier).padding(horizontal = 13.dp, vertical = 7.dp),
    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(11.dp),
) {
    val tinta = if (ativo) cores.texto else cores.texto2
    if (icone != null) Icone(icone, 21.dp, tinta)
    Texto(nome, Tipo.corpo.copy(fontWeight = Tipo.forte.fontWeight), Modifier.weight(1f), cor = tinta, linhas = 2)
    if (n != null) Texto(java.text.NumberFormat.getInstance(java.util.Locale("pt", "BR")).format(n), Tipo.miudo.copy(fontFeatureSettings = "tnum"), cor = cores.texto2)
}

/**
 * Imagem que chega depois acende no lugar, em vez de pular na tela (#14). Já pronta no primeiro
 * quadro, aparece direto. Ler `.value` dentro de `graphicsLayer` só redesenha, sem recompor.
 */
@Composable
fun acende(chave: Any?, pronta: Boolean): Animatable<Float, androidx.compose.animation.core.AnimationVector1D> {
    val a = remember(chave) { Animatable(if (pronta) 1f else 0f) }
    val desde = remember(chave) { android.os.SystemClock.uptimeMillis() }
    // a que vem do cache em instantes entra direto: ninguém viu a vazia, e acender todas pesaria a grade (#15)
    LaunchedEffect(chave, pronta) { if (pronta && a.value < 1f) { if (android.os.SystemClock.uptimeMillis() - desde < 150) a.snapTo(1f) else a.animateTo(1f, tween(220)) } }
    return a
}
