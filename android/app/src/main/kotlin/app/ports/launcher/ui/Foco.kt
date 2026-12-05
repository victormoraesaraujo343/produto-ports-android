package app.ports.launcher.ui

import androidx.compose.runtime.snapshotFlow
import android.view.HapticFeedbackConstants
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.focusable
import androidx.compose.foundation.gestures.BringIntoViewSpec
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.compositionLocalOf
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.setValue
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier
import androidx.compose.ui.composed
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusProperties
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.focus.onFocusChanged
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.layout.onGloballyPositioned
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.platform.LocalView
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.onClick
import androidx.compose.ui.semantics.role
import androidx.compose.ui.semantics.selected
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ports.launcher.dados.Som
import app.ports.launcher.dados.Sons
import kotlinx.coroutines.delay

/* FOCO — controle primeiro, toque de igual pra igual.
   O anel só existe com controle. Cada tela (e cada gaveta) é uma camada que
   lembra o último item focado e o devolve quando se volta pra ela (P-17). */

enum class Entrada { XBOX, PLAYSTATION, NINTENDO, TOQUE }
class EstadoEntrada { var atual by mutableStateOf(Entrada.XBOX) }
val LocalEntrada = compositionLocalOf { EstadoEntrada() }
val comControle: Boolean @Composable get() = LocalEntrada.current.atual != Entrada.TOQUE

/** O foco da tela, sem mudar quando ele passa pra gaveta: o que está atrás fica como estava. */
@Composable
fun focoDaTela(): String? {
    val nav = LocalNav.current
    val guardado = remember { arrayOfNulls<String>(1) }
    if (LocalCamadaAtiva.current) guardado[0] = nav.foco
    return guardado[0]
}

/**
 * Este item está em foco? Diferente de [focoDaTela], só redesenha o item que ganhou o foco e o que perdeu:
 * numa grade, ler o foco da tela em cada item redesenharia todos a cada passo.
 */
@Composable
fun emFoco(foco: String): Boolean {
    val nav = LocalNav.current
    val aqui = remember(foco) { mutableStateOf(nav.foco == foco) }
    LaunchedEffect(foco) { snapshotFlow { if (nav.gaveta == null) nav.foco == foco else aqui.value }.collect { aqui.value = it } }
    return aqui.value
}

class Camada {
    var ultimo: String? = null
    var pedido by mutableIntStateOf(1)
    var atendido = 0

    /** Devolve o foco ao último item (ou a `id`). */
    fun refocar(id: String? = ultimo) { ultimo = id; pedido++ }
}
val LocalCamada = compositionLocalOf { Camada() }

/** Falso na tela de trás quando há uma gaveta aberta: nada ali recebe foco. */
val LocalCamadaAtiva = compositionLocalOf { true }
val LocalNavOpcional = compositionLocalOf<Navegacao?> { null }
val LocalVibrar = compositionLocalOf { false }
val LocalSons = staticCompositionLocalOf<Sons?> { null }

/** Se o item lembrado não existe mais (desinstalou, filtrou), o foco cai no inicial da tela. */
@Composable
fun GuardaDeFoco(camada: Camada) {
    val ativa = LocalCamadaAtiva.current
    LaunchedEffect(camada.pedido, ativa) {
        if (!ativa) return@LaunchedEffect
        delay(450)
        if (camada.atendido != camada.pedido && camada.ultimo != null) camada.refocar(null)
    }
}

/**
 * Tudo que se aperta no app. `foco` é o nome do item na camada; `inicial` é
 * quem recebe o foco quando não há o que lembrar. Segurar o dedo chama
 * `aoSegurar`; com controle, o mesmo vem do botão de menu. `reserva` herda o
 * foco se este item sumir; sem ela, ele vai pro inicial da camada.
 */
fun Modifier.apertavel(
    foco: String,
    inicial: Boolean = false,
    raio: Dp = 14.dp,
    rotulo: String? = null,
    papel: Role = Role.Button,
    selecionado: Boolean? = null,
    folga: Dp = 3.dp,
    ligado: Boolean = true,
    lembrar: Boolean = true,
    chamada: FocusRequester? = null,
    acima: FocusRequester? = null,
    anelado: Boolean = true,
    reserva: String? = null,
    som: Som = Som.CONFIRMAR,
    aoFocar: () -> Unit = {},
    aoSegurar: (() -> Unit)? = null,
    aoApertar: () -> Unit,
): Modifier = composed {
    val camada = LocalCamada.current
    val ativa = LocalCamadaAtiva.current
    val vibrar = LocalVibrar.current
    val sons = LocalSons.current
    val vista = LocalView.current
    val nav = LocalNavOpcional.current
    val proprio = remember { FocusRequester() }
    val pedir = chamada ?: proprio
    var focado by remember { mutableStateOf(false) }
    var dedo by remember { mutableStateOf(false) }
    var tecla by remember { mutableStateOf(false) }
    val escala by animateFloatAsState(if (dedo || tecla) .965f else 1f, spring(.55f, 700f), label = "aperto")
    val anel = LocalAnel.current
    val (caixa, lugar) = rememberLugar(raio, folga)
    val apertar by rememberUpdatedState { if (vibrar) vista.performHapticFeedback(HapticFeedbackConstants.VIRTUAL_KEY); sons?.pedir(som); aoApertar() }
    val segurar by rememberUpdatedState(aoSegurar)

    LaunchedEffect(camada, camada.pedido, ativa, foco) {
        // quem está escrevendo não perde o campo de texto
        if (!ativa || camada.atendido == camada.pedido || nav?.digitando == true) return@LaunchedEffect
        if (if (camada.ultimo != null) camada.ultimo == foco else inicial) {
            // o item de uma lista preguiçosa pode demorar uns quadros pra aceitar foco
            repeat(20) {
                if (runCatching { pedir.requestFocus() }.getOrDefault(false)) { camada.atendido = camada.pedido; return@LaunchedEffect }
                delay(16)
            }
        }
    }
    // o item em foco sumiu da tela (virou outro botão, foi desinstalado): o foco vai pra `reserva` ou pro inicial
    val focadoAgora by rememberUpdatedState(focado)
    DisposableEffect(camada) { onDispose { if (focadoAgora && nav != null && nav.camadaAtual === camada) camada.refocar(reserva ?: foco) } }
    DisposableEffect(anel, lugar) { if (focadoAgora && anelado) anel?.pousar(lugar); onDispose { anel?.sair(lugar) } }
    this
        .onGloballyPositioned { caixa[0] = it; if (focado) anel?.let { a -> a.rolou++ } }
        .graphicsLayer { scaleX = escala; scaleY = escala; clip = false }
        .semantics(mergeDescendants = true) {
            role = papel
            if (rotulo != null) contentDescription = rotulo
            if (selecionado != null) selected = selecionado
            onClick { apertar(); true }
        }
        .focusRequester(pedir)
        // quem está em foco segura até a gaveta o receber; solto antes, ele andaria pela tela de trás e a rolaria
        .focusProperties { canFocus = (ativa || focado) && ligado; if (acima != null) up = acima }
        .onFocusChanged {
            // ao abrir a gaveta ou trocar de tela, o Compose passeia o foco pela de trás antes de soltar: não conta
            if (it.isFocused && nav != null && nav.camadaAtual !== camada) return@onFocusChanged
            if (it.isFocused && !focado) { if (lembrar) camada.ultimo = foco; nav?.foco = foco; sons?.focou(); aoFocar() }
            if (it.isFocused != focado && anelado) { if (it.isFocused) anel?.pousar(lugar) else anel?.sair(lugar) }
            focado = it.isFocused
            if (!focado) tecla = false
        }
        .onKeyEvent { e ->
            if (e.key != Key.DirectionCenter && e.key != Key.Enter && e.key != Key.NumPadEnter) return@onKeyEvent false
            // só vale se apertou aqui: soltar o A que veio de outro app não aciona nada
            if (e.type == KeyEventType.KeyDown) tecla = true else if (tecla) { tecla = false; apertar() }
            true
        }
        .focusable()
        .then(if (!ligado) Modifier else Modifier.pointerInput(Unit) {
            detectTapGestures(
                onPress = { dedo = true; tryAwaitRelease(); dedo = false },
                onLongPress = { segurar?.let { vista.performHapticFeedback(HapticFeedbackConstants.LONG_PRESS); it() } },
                onTap = { if (lembrar) camada.ultimo = foco; apertar() },
            )
        })
}

/** Ao andar com o direcional, sobra margem pro anel e pro próximo item aparecer. */
@OptIn(ExperimentalFoundationApi::class)
class RolagemComFolga(private val folga: Float, private val fim: Float) : BringIntoViewSpec {
    override fun calculateScrollDistance(offset: Float, size: Float, containerSize: Float): Float {
        val sobra = ((containerSize - size) / 2).coerceAtLeast(0f)
        val f = minOf(folga, sobra)
        val b = minOf(fim, sobra)
        return when {
            offset < f -> offset - f
            offset + size > containerSize - b -> offset + size - containerSize + b
            else -> 0f
        }
    }
}
