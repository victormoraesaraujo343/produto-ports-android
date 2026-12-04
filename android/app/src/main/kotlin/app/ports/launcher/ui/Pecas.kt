package app.ports.launcher.ui

import androidx.compose.animation.animateColorAsState
import androidx.compose.animation.core.LinearEasing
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
import app.ports.core.Nivel
import app.ports.core.Veredito
import app.ports.launcher.R

/* ------------------------------------------------------------ botões do controle (Kenney, CC0) */
enum class Botao { A, B, X, Y, L, R, MENU }

private fun desenho(b: Botao, e: Entrada): Int = when (e) {
    Entrada.PLAYSTATION -> when (b) { Botao.A -> R.drawable.bt_playstation_a; Botao.B -> R.drawable.bt_playstation_b; Botao.X -> R.drawable.bt_playstation_x; Botao.Y -> R.drawable.bt_playstation_y; Botao.L -> R.drawable.bt_playstation_l; Botao.R -> R.drawable.bt_playstation_r; Botao.MENU -> R.drawable.bt_playstation_menu }
    Entrada.NINTENDO -> when (b) { Botao.A -> R.drawable.bt_nintendo_a; Botao.B -> R.drawable.bt_nintendo_b; Botao.X -> R.drawable.bt_nintendo_x; Botao.Y -> R.drawable.bt_nintendo_y; Botao.L -> R.drawable.bt_nintendo_l; Botao.R -> R.drawable.bt_nintendo_r; Botao.MENU -> R.drawable.bt_nintendo_menu }
    else -> when (b) { Botao.A -> R.drawable.bt_xbox_a; Botao.B -> R.drawable.bt_xbox_b; Botao.X -> R.drawable.bt_xbox_x; Botao.Y -> R.drawable.bt_xbox_y; Botao.L -> R.drawable.bt_xbox_l; Botao.R -> R.drawable.bt_xbox_r; Botao.MENU -> R.drawable.bt_xbox_menu }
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

/** Painel: placa baixa. */
@Composable
fun Modifier.painel(cor: Color = cores.plano, raio: Dp = 20.dp): Modifier = placa(cor, raio, .35f)

enum class Estilo { PRIMARIO, COMUM, PERIGO }

@Composable
fun BotaoTexto(
    texto: String, foco: String, modifier: Modifier = Modifier, estilo: Estilo = Estilo.COMUM, icone: Int? = null,
    tecla: Botao? = null, inicial: Boolean = false, acima: FocusRequester? = null, reserva: String? = null, aoApertar: () -> Unit,
) {
    val c = cores
    val prim = estilo == Estilo.PRIMARIO
    val tinta = when (estilo) { Estilo.PRIMARIO -> c.naPrim; Estilo.PERIGO -> c.ruim; Estilo.COMUM -> c.texto }
    Row(
        modifier.heightIn(min = 52.dp).apertavel(foco, inicial, acima = acima, reserva = reserva, aoApertar = aoApertar).placa(if (prim) c.prim else c.sobe, 14.dp, if (prim) .75f else .4f)
            // o pé mais escuro dá corpo ao botão principal
            .drawBehind { if (prim) drawRect(Brush.verticalGradient(listOf(Color.Transparent, c.primPe), size.height - 7.dp.toPx(), size.height), topLeft = androidx.compose.ui.geometry.Offset(0f, size.height - 7.dp.toPx())) }
            .padding(horizontal = 18.dp),
        horizontalArrangement = Arrangement.spacedBy(10.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
    ) {
        if (icone != null) Icone(icone, 22.dp, tinta)
        Texto(texto, Tipo.botao, Modifier.weight(1f, fill = false), cor = tinta, linhas = 1)
        if (tecla != null) Glifo(tecla, 25.dp, tinta)
    }
}

@Composable
fun BotaoIcone(icone: Int, rotulo: String, foco: String, modifier: Modifier = Modifier, fundo: Boolean = true, inicial: Boolean = false, reserva: String? = null, aoApertar: () -> Unit) = Box(
    modifier.size(52.dp).apertavel(foco, inicial, rotulo = rotulo, reserva = reserva, aoApertar = aoApertar).then(if (fundo) Modifier.placa(cores.sobe, 14.dp, .4f) else Modifier),
    contentAlignment = Alignment.Center,
) { Icone(icone) }

/** Linha que se aperta: ícone, texto e o que houver à direita. */
@Composable
fun Linha(
    titulo: String, foco: String, modifier: Modifier = Modifier, icone: Int? = null, sub: String? = null, cor: Color = cores.texto, inicial: Boolean = false,
    papel: Role = Role.Button, selecionado: Boolean? = null, aoApertar: () -> Unit, fim: @Composable RowScope.() -> Unit = {},
) = Row(
    modifier.fillMaxWidth().heightIn(min = 56.dp).apertavel(foco, inicial, papel = papel, selecionado = selecionado, folga = (-2).dp, cresce = 1f, aoApertar = aoApertar).padding(horizontal = 14.dp, vertical = 8.dp),
    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
) {
    if (icone != null) Icone(icone, 24.dp, cor)
    Column(Modifier.weight(1f)) {
        Texto(titulo, Tipo.forte, cor = cor, linhas = 2)
        if (sub != null) Texto(sub, Tipo.miudo, cor = cores.texto2, linhas = 2)
    }
    fim()
}

@Composable
fun Chave(titulo: String, foco: String, ligada: Boolean, sub: String? = null, inicial: Boolean = false, aoMudar: (Boolean) -> Unit) {
    val c = cores
    val x by animateDpAsState(if (ligada) 22.dp else 0.dp, spring(.6f, 600f), label = "chave")
    val trilha by animateColorAsState(if (ligada) c.bom else c.afunda, tween(180), label = "trilha")
    Linha(titulo, foco, sub = sub, inicial = inicial, papel = Role.Switch, selecionado = ligada, aoApertar = { aoMudar(!ligada) }) {
        Box(Modifier.size(54.dp, 32.dp).rebaixo(16.dp, trilha).padding(4.dp)) {
            Box(Modifier.offset(x = x).size(24.dp).placa(if (ligada) (if (c.escuro) c.prim else c.plano) else c.texto2, 12.dp, .5f), contentAlignment = Alignment.Center) { if (ligada) Icone(R.drawable.ph_check, 14.dp, if (c.escuro) c.naPrim else c.bom) }
        }
    }
}

class Opcao<T>(val valor: T, val nome: String, val icone: Int? = null, val iconeAtivo: Int? = icone)

@Composable
fun <T> Segmentos(foco: String, opcoes: List<Opcao<T>>, atual: T?, modifier: Modifier = Modifier, aoEscolher: (T) -> Unit) {
    val c = cores
    val lugares = remember { mutableStateMapOf<Int, Pair<Int, Int>>() }
    val dens = LocalDensity.current
    Box(modifier.rebaixo().padding(4.dp)) {
        val qual = opcoes.indexOfFirst { it.valor == atual }
        lugares[qual]?.let { (x, l) ->
            val px by animateDpAsState(with(dens) { x.toDp() }, spring(.75f, 520f), label = "segX")
            val pl by animateDpAsState(with(dens) { l.toDp() }, spring(.75f, 520f), label = "segL")
            Box(Modifier.offset(x = px).size(pl, 48.dp).placa(if (c.escuro) c.sobe else c.plano, 10.dp, .3f))
        }
        Row(horizontalArrangement = Arrangement.spacedBy(3.dp)) {
            opcoes.forEachIndexed { i, o ->
                val sel = i == qual
                Row(
                    Modifier.weight(o.nome.length + 5f).onGloballyPositioned { lugares[i] = it.positionInParent().x.toInt() to it.size.width }.height(48.dp)
                        .apertavel("$foco-${o.nome}", raio = 10.dp, folga = (-3).dp, papel = Role.RadioButton, selecionado = sel, cresce = 1f) { aoEscolher(o.valor) }.padding(horizontal = 4.dp),
                    horizontalArrangement = Arrangement.spacedBy(7.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically,
                ) {
                    (if (sel) o.iconeAtivo else o.icone)?.let { Icone(it, 20.dp, if (sel) c.texto else c.texto2) }
                    Texto(o.nome, Tipo.miudo.copy(fontWeight = Tipo.forte.fontWeight), cor = if (sel) c.texto else c.texto2, linhas = 1)
                }
            }
        }
    }
}

@Composable
fun Filtro(nome: String, foco: String, ativo: Boolean, fim: Int? = null, aoApertar: () -> Unit) = Row(
    Modifier.height(52.dp).apertavel(foco, selecionado = ativo, aoApertar = aoApertar).then(if (ativo) Modifier.placa(cores.sobe, 14.dp, .3f) else Modifier).padding(horizontal = 14.dp),
    horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically,
) { Texto(nome, Tipo.forte.copy(fontSize = Tipo.corpo.fontSize), cor = if (ativo) cores.texto else cores.texto2, linhas = 1); if (fim != null) Icone(fim, 16.dp, cores.texto2) }

/* ------------------------------------------------------------ veredito: ícone e palavra, nunca só cor (P-42) */
fun iconeDe(n: Nivel): Int = when (n) {
    Nivel.VALE -> R.drawable.ph_seal_check_fill
    Nivel.RESSALVAS -> R.drawable.ph_warning_circle_fill
    Nivel.PEDE_MAIS -> R.drawable.ph_memory_fill
    Nivel.CEDO -> R.drawable.ph_hourglass_medium_fill
    Nivel.SEM_AVALIACAO -> R.drawable.ph_question_fill
    Nivel.NAO_VALE -> R.drawable.ph_thumbs_down_fill
    Nivel.NAO_RODA -> R.drawable.ph_prohibit_fill
}

@Composable
fun SeloVeredito(v: Veredito?, modifier: Modifier = Modifier, grande: Boolean = false) {
    if (v == null) return
    val cor = cores.de(v.nivel)
    Row(modifier, horizontalArrangement = Arrangement.spacedBy(6.dp), verticalAlignment = Alignment.CenterVertically) {
        Icone(iconeDe(v.nivel), if (grande) 24.dp else 18.dp, cor)
        Texto(v.rotulo, if (grande) Tipo.forte.copy(fontSize = Tipo.forte.fontSize * 1.06f) else Tipo.miudo.copy(fontWeight = Tipo.forte.fontWeight), cor = cor, linhas = 1)
    }
}

/* ------------------------------------------------------------ progresso e espera */
@Composable
fun BarraDownload(texto: String, pct: Int, modifier: Modifier = Modifier) {
    val c = cores
    val ate by animateFloatAsState(pct / 100f, tween(300), label = "pct")
    Row(
        modifier.height(56.dp).rebaixo().drawBehind { drawRect(Brush.verticalGradient(listOf(clarear(c.sobe, .10f), c.sobe)), size = size.copy(width = size.width * ate)); if (ate > .01f) drawRect(c.bom, androidx.compose.ui.geometry.Offset(size.width * ate - 2.dp.toPx(), 0f), size.copy(width = 2.dp.toPx())) }.padding(horizontal = 18.dp),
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
        Icone(icone, 48.dp, cores.texto2); Texto(texto, Tipo.forte); acao?.invoke(this)
    }

@Composable
fun FioHorizontal() = Box(Modifier.fillMaxWidth().height(1.dp).background(cores.fio))
