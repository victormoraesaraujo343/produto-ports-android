package app.ports.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardActions
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.platform.LocalSoftwareKeyboardController
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.unit.dp
import app.ports.core.Busca
import app.ports.launcher.R
import app.ports.launcher.dados.Som

private val TECLAS = listOf("ABCDEF", "GHIJKL", "MNOPQR", "STUVWX", "YZ1234", "567890")

/** Com controle, um teclado na tela; com o dedo, o teclado do Android. */
@Composable
fun TelaBusca(d: Dados) {
    val nav = LocalNav.current
    val emPe = LocalEmPe.current
    val controle = comControle
    val achados = remember(d, nav.busca) { if (nav.busca.isBlank()) emptyList() else Busca.filtrar(nav.busca, d.sugeridos) { j -> listOf(j.principal.titulo) + j.fontes.flatMap { listOf(it.port.nomePort, it.port.plataforma) } }.take(60) }
    val resultados: @Composable (Modifier) -> Unit = { m ->
        if (nav.busca.isNotBlank() && achados.isEmpty()) Vazio(R.drawable.ph_magnifying_glass_duotone, "Nada encontrado", m.fillMaxSize())
        else LazyColumn(m, state = nav.lista("busca"), contentPadding = PaddingValues(0.dp, 6.dp, 6.dp, 60.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) { items(achados, key = { it.chave }) { CartaoJogo(it, "j-${it.chave}") } }
    }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(if (emPe) 18.dp else MargemLado, 22.dp, if (emPe) 12.dp else MargemLado - 6.dp, 0.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp), modifier = Modifier.padding(end = 6.dp)) {
                BotaoIcone(R.drawable.ph_arrow_left, "Voltar", "voltar") { nav.voltar() }
                Campo(nav.busca, "Jogo, console ou recomp", Modifier.weight(1f), editavel = !controle) { nav.buscar(it) }
            }
            if (controle && !emPe) Row(horizontalArrangement = Arrangement.spacedBy(20.dp)) { Teclado(Modifier.width(330.dp)); resultados(Modifier.weight(1f)) }
            else { if (controle) Teclado(Modifier.fillMaxWidth()); resultados(Modifier.fillMaxWidth()) }
        }
        RodapeDicas(Botao.X to "Apagar", Botao.Y to "Espaço", Botao.B to "Voltar")
    }
}

@Composable
private fun Teclado(modifier: Modifier) {
    val nav = LocalNav.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
        TECLAS.forEach { fila ->
            Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                fila.forEach { l ->
                    Box(Modifier.weight(1f).height(41.dp).apertavel("t-$l", inicial = l == 'A', raio = 10.dp, folga = 0.dp, som = Som.MOVER) { nav.buscar(nav.busca + l.lowercase()) }.relevo(10.dp, cores.planoAlto, cores.plano, 3.dp), contentAlignment = Alignment.Center) { Texto("$l", Tipo.forte) }
                }
            }
        }
        Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
            BotaoTexto("Espaço", "t-espaco", Modifier.weight(1f)) { nav.buscar(nav.busca + " ") }
            BotaoIcone(R.drawable.ph_backspace, "Apagar", "t-apagar") { nav.buscar(nav.busca.dropLast(1)) }
        }
    }
}

@Composable
fun Campo(valor: String, dica: String, modifier: Modifier = Modifier, editavel: Boolean = true, primeiro: Boolean = true, aoConcluir: () -> Unit = {}, aoMudar: (String) -> Unit) {
    val nav = LocalNav.current
    val pedir = remember { FocusRequester() }
    val teclado = LocalSoftwareKeyboardController.current
    Row(modifier.height(52.dp).cavado().padding(start = 14.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
        Box(Modifier.weight(1f)) {
            if (valor.isEmpty()) Texto(dica, Tipo.corpo, cor = cores.texto2, linhas = 1)
            if (editavel) {
                BasicTextField(
                    valor, aoMudar, Modifier.fillMaxWidth().focusRequester(pedir), singleLine = true, textStyle = Tipo.forte.copy(color = cores.texto), cursorBrush = SolidColor(cores.texto),
                    keyboardOptions = KeyboardOptions(imeAction = ImeAction.Done, autoCorrectEnabled = false), keyboardActions = KeyboardActions(onDone = { teclado?.hide(); aoConcluir() }),
                )
                if (primeiro) LaunchedEffect(Unit) { runCatching { pedir.requestFocus() } }
                DisposableEffect(Unit) { nav.digitando = true; onDispose { nav.digitando = false } }
            } else Texto(valor, Tipo.forte, linhas = 1)
        }
        if (valor.isNotEmpty()) BotaoIcone(R.drawable.ph_x, "Limpar", "limpar", fundo = false, reserva = "voltar") { aoMudar("") }
    }
}
