package app.ports.launcher

import app.ports.core.PastaDoJogo
import androidx.activity.result.contract.ActivityResultContracts
import kotlinx.coroutines.withContext
import kotlinx.coroutines.Dispatchers
import androidx.compose.runtime.produceState
import androidx.compose.ui.semantics.clearAndSetSemantics
import androidx.compose.ui.Modifier
import androidx.compose.foundation.layout.Box
import android.view.accessibility.AccessibilityManager
import android.accessibilityservice.AccessibilityServiceInfo
import android.app.ActivityOptions
import android.content.ActivityNotFoundException
import android.content.Intent
import android.content.pm.ActivityInfo
import android.media.AudioManager
import android.net.Uri
import android.os.Bundle
import android.os.SystemClock
import android.provider.Settings
import android.view.InputDevice
import android.view.KeyEvent
import android.view.MotionEvent
import android.view.WindowManager
import androidx.activity.ComponentActivity
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.collectAsState
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.core.view.WindowCompat
import androidx.core.view.WindowInsetsCompat
import androidx.core.view.WindowInsetsControllerCompat
import androidx.lifecycle.lifecycleScope
import app.ports.core.Jogos
import app.ports.launcher.dados.AppNaTela
import app.ports.launcher.dados.BotoesNaTela
import app.ports.launcher.dados.EstadoCatalogo
import app.ports.launcher.dados.Repositorio
import app.ports.launcher.dados.ResultadoInstalacao
import app.ports.launcher.dados.Som
import app.ports.launcher.dados.Sons
import app.ports.launcher.ui.Acoes
import app.ports.launcher.ui.Claro
import app.ports.launcher.ui.Dados
import app.ports.launcher.ui.Entrada
import app.ports.launcher.ui.Escuro
import app.ports.launcher.ui.EstadoEntrada
import app.ports.launcher.ui.Gaveta
import app.ports.launcher.ui.LocalAcoes
import app.ports.launcher.ui.LocalCores
import app.ports.launcher.ui.LocalEntrada
import app.ports.launcher.ui.LocalRepositorio
import app.ports.launcher.ui.LocalSons
import app.ports.launcher.ui.LocalVibrar
import app.ports.launcher.ui.Moldura
import app.ports.launcher.ui.Navegacao
import app.ports.launcher.ui.PERMISSAO
import app.ports.launcher.ui.Secao
import app.ports.launcher.ui.Tela
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch

class MainActivity : ComponentActivity(), Acoes {
    private val entrada = EstadoEntrada()
    private val nav = Navegacao()
    private lateinit var repo: Repositorio
    private lateinit var sons: Sons
    private var dados: Dados? = null
    private var aviso by mutableStateOf<String?>(null)
    private var avisoBom by mutableStateOf(false)

    /** Sobe a cada volta ao app: a ordem dos instalados muda com o uso. */
    private var voltas by mutableIntStateOf(0)
    private var naTela by mutableStateOf(false)
    private var semAnimacao = false
    /** Recomp aberta e quando, pra perceber se ela fechou na hora. */
    private var aberta: Pair<String, Long>? = null
    /** Recomp que outro app pediu pra ver (`ports://port/<id>`), até a lista estar pronta. */
    private var pedido by mutableStateOf<String?>(null)
    /** Instalação parada à espera da permissão do Android. */
    private var esperando: String? = null

    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        enableEdgeToEdge()
        window.attributes = window.attributes.also { it.layoutInDisplayCutoutMode = WindowManager.LayoutParams.LAYOUT_IN_DISPLAY_CUTOUT_MODE_SHORT_EDGES }
        esconderBarras()
        repo = Repositorio.obter(applicationContext)
        requestedOrientation = repo.ajustes.orientacao.doAndroid
        savedInstanceState?.let { b -> b.getBundle("nav")?.let(nav::restaurar); esperando = b.getString("esperando") }
        nav.sair = { moveTaskToBack(true) }
        volumeControlStream = AudioManager.STREAM_MUSIC
        sons = Sons(applicationContext).also { it.usar(repo.ajustes.sons); nav.som = it::pedir }
        if (savedInstanceState == null) { sons.pedir(Som.ABRIR); lerPedido(intent) }
        repo.limparSobras()
        semAnimacao = Settings.Global.getFloat(contentResolver, Settings.Global.ANIMATOR_DURATION_SCALE, 1f) == 0f

        setContent {
            val estado by repo.estado.collectAsState()
            // a cada volta: só vai à rede se a lista tem mais de 6 h
            LaunchedEffect(voltas) {
                val antes = pedido
                repo.atualizar()
                // nem na lista nova: fica no Início, sem erro
                if (antes != null && pedido == antes) { delay(500); if (pedido == antes) { pedido = null; nav.inicio() } }
            }
            val orientacao = repo.ajustes.orientacao
            LaunchedEffect(orientacao) { requestedOrientation = orientacao.doAndroid }
            LaunchedEffect(Unit) { repo.avisos.collect { avisoBom = false; aviso = it } }
            LaunchedEffect(Unit) { repo.conectados.collect { avisoBom = true; aviso = it } }
            LaunchedEffect(Unit) { repo.instalados.collect { sons.pedir(Som.PRONTO) } }
            // o aviso espera o jogador voltar pra começar a contar
            LaunchedEffect(aviso, naTela) { if (aviso != null && naTela) { sons.pedir(if (avisoBom) Som.PRONTO else Som.ERRO); delay(5000); aviso = null; avisoBom = false } }
            val pronto = estado as? EstadoCatalogo.Pronto
            // agrupar e ordenar os 549 jogos acontece a cada logo que chega: fora da linha que desenha a tela
            val mostrarIA = repo.ajustes.mostrarIA
            val d by produceState<Dados?>(null, pronto, mostrarIA, voltas) { value = pronto?.let { p -> withContext(Dispatchers.Default) { preparar(p, mostrarIA) } } }
            dados = d
            LaunchedEffect(pedido, d) { val id = pedido ?: return@LaunchedEffect; d?.jogoDe(id)?.let { pedido = null; if (nav.encaixando == null) nav.mostrarDeFora(it.chave, id) } }
            // primeiro uso: com a lista pronta, e não quando outro app pediu uma página
            LaunchedEffect(d != null) { if (d != null && !repo.ajustes.boasVindas && pedido == null && nav.gaveta == null && nav.pilha.first() is Tela.DeSecao) nav.mostrar(Gaveta.BoasVindas) }
            BackHandler(enabled = nav.podeVoltar) { nav.voltar() }
            CompositionLocalProvider(
                LocalCores provides if (repo.ajustes.escuro) Escuro else Claro, LocalEntrada provides entrada, LocalRepositorio provides repo,
                LocalAcoes provides this, LocalVibrar provides repo.ajustes.vibrar, LocalSons provides sons,
            ) {
                val lida = remember(voltas) { alguemLeATela() }
                Box(if (lida) Modifier else Modifier.clearAndSetSemantics { }) { Moldura(nav, estado, d, aviso, avisoBom, semAnimacao) }
            }
        }
    }

    /**
     * Algum serviço de acessibilidade pode ler a tela (leitor de tela, acesso por botão)? O assistente de jogos
     * do Odin fica sempre ligado mas não pode. Sem esta conferência, o Compose descreve a tela inteira pra ele
     * a cada mudança: um quinto do trabalho de abrir uma gaveta, medido no Odin 2.
     */
    private fun alguemLeATela(): Boolean = (getSystemService(ACCESSIBILITY_SERVICE) as AccessibilityManager).let { m ->
        m.isTouchExplorationEnabled || m.getEnabledAccessibilityServiceList(AccessibilityServiceInfo.FEEDBACK_ALL_MASK).any { it.capabilities and AccessibilityServiceInfo.CAPABILITY_CAN_RETRIEVE_WINDOW_CONTENT != 0 }
    }

    private fun preparar(p: EstadoCatalogo.Pronto, mostrarIA: Boolean): Dados {
        // o que já está instalado nunca some da lista por causa de um filtro
        val visiveis = p.ports.filter { mostrarIA || !it.port.aiFlag || it.versaoInstalada != null }
        val jogos = Jogos.agrupar(visiveis, repo::usoDe)
        return Dados(jogos, p.apps, jogos.filter { it.principal.versaoInstalada != null }.sortedByDescending { repo.usoDe(it.principal.port.id) }, p.atualizadoEm).also { it.sugeridos; it.consoles }
    }

    override fun onResume() {
        super.onResume()
        voltas++; nav.voltas++
        naTela = true; sons.naTela = true
        if (nav.encaixando != null && aberta != null) soltarPeca()
        esconderBarras()
        repo.entrouNaTela()
        esperando?.let { id -> if (repo.podeInstalar()) { esperando = null; nav.gaveta = null; nav.camada(nav.tela).refocar(); if (id == TODAS) atualizarTodos() else pedirInstalacao(id.removePrefix(DO_APP), !id.startsWith(DO_APP)) } }
        aberta?.let { (id, quando) ->
            aberta = null
            if (SystemClock.elapsedRealtime() - quando < FECHOU_LOGO_MS) nav.mostrar(Gaveta.NaoAbriu(id)) else nav.camada(nav.tela).refocar()
        }
    }

    override fun onNewIntent(intent: Intent) { super.onNewIntent(intent); setIntent(intent); if (intent.action == Intent.ACTION_MAIN) nav.ficar(); lerPedido(intent) }

    private fun lerPedido(i: Intent?) { val u = i?.takeIf { it.action == Intent.ACTION_VIEW }?.data ?: return; if (u.scheme == "ports" && u.host == "port") pedido = u.lastPathSegment }

    override fun onPause() { super.onPause(); naTela = false; sons.naTela = false; repo.saiuDaTela() }

    /** O jogo já cobriu a tela: a volta encontra o launcher como ele era, e não o fim escuro do encaixe. */
    override fun onStop() { super.onStop(); nav.saiu(); if (nav.encaixando != null && aberta != null) soltarPeca() }

    override fun onTrimMemory(level: Int) { super.onTrimMemory(level); if (level >= TRIM_MEMORY_UI_HIDDEN) repo.imagens.aliviar() }

    override fun onDestroy() { super.onDestroy(); sons.soltar() }

    override fun onSaveInstanceState(b: Bundle) { super.onSaveInstanceState(b); b.putBundle("nav", nav.guardar()); b.putString("esperando", esperando) }

    override fun onWindowFocusChanged(hasFocus: Boolean) { super.onWindowFocusChanged(hasFocus); if (hasFocus) esconderBarras() }

    private fun esconderBarras() = WindowCompat.getInsetsController(window, window.decorView).run {
        hide(WindowInsetsCompat.Type.systemBars()); systemBarsBehavior = WindowInsetsControllerCompat.BEHAVIOR_SHOW_TRANSIENT_BARS_BY_SWIPE
    }

    /* ------------------------------------------------------------ ações das telas */

    override fun jogar(id: String) {
        if (nav.encaixando != null) return
        val p = dados?.recomp(id)?.port
        // sem a peça na tela, ou com as animações do Android desligadas, abre direto
        if (p == null || !repo.ajustes.encaixe || semAnimacao || nav.pecas.lugarDe(id) == null) abrirAgora(id) else { sons.pedir(Som.CALADO); nav.gaveta = null; nav.encaixando = p }
    }

    override fun abrirAgora(id: String) {
        // a tela já está preta: o jogo aparece de dentro dela, sem a transição do Android
        val transicao = if (nav.encaixando != null) ActivityOptions.makeCustomAnimation(this, android.R.anim.fade_in, android.R.anim.fade_out).toBundle() else null
        if (repo.abrir(id) { startActivity(it, transicao) }) aberta = id to SystemClock.elapsedRealtime() else { soltarPeca(); aviso = "O app não abriu" }
    }
    private fun soltarPeca() { nav.encaixando = null; nav.pecas.voando = null; nav.camada(nav.tela).refocar() }

    override fun instalar(id: String) = pedirInstalacao(id, true)
    override fun instalarApp(a: AppNaTela) { a.jogos.firstOrNull()?.let { pedirInstalacao(it.port.id, false) } }

    private fun pedirInstalacao(id: String, escolhido: Boolean) {
        if (!repo.podeInstalar()) return pedirPermissao(if (escolhido) id else DO_APP + id)
        lifecycleScope.launch { (repo.instalar(id, escolhido) as? ResultadoInstalacao.Falhou)?.let { aviso = it.mensagem } }
    }
    private fun pedirPermissao(paraQue: String) { esperando = paraQue; nav.mostrar(Gaveta.Permissao) }
    override fun cancelar(id: String) = repo.cancelar(id)
    override fun remover(id: String) {
        val p = dados?.recomp(id) ?: return
        if (p.port.appMulti != null) repo.tirarDaBiblioteca(id) else dados?.jogoDe(id)?.let { nav.mostrar(Gaveta.Desinstalar(it.chave, id)) }
    }
    override fun removerApp(id: String) = nav.mostrar(Gaveta.DesinstalarApp(id))

    private var pastaPedida: Pair<PastaDoJogo, (Uri?) -> Unit>? = null
    private val escolherPasta = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val (p, aoTerminar) = pastaPedida ?: return@registerForActivityResult
        pastaPedida = null
        val uri = r.data?.data
        val acesso = uri?.let { repo.pastas.recebida(it, p) }
        if (acesso != null) aoTerminar(acesso) else { if (uri != null) { avisoBom = false; aviso = "Essa não é a pasta ${p.caminho}. Nada mudou." }; aoTerminar(null) }
    }
    override fun pedirPasta(p: PastaDoJogo, aoTerminar: (Uri?) -> Unit) {
        pastaPedida = p to aoTerminar
        try { escolherPasta.launch(repo.pastas.pedido(p)) } catch (_: ActivityNotFoundException) { pastaPedida = null; avisoBom = false; aviso = "Este aparelho não tem o seletor de pastas do Android" }
    }
    private var livrePedida: ((String?) -> Unit)? = null
    private val escolherLivre = registerForActivityResult(ActivityResultContracts.StartActivityForResult()) { r ->
        val aoTerminar = livrePedida ?: return@registerForActivityResult
        livrePedida = null
        val uri = r.data?.data
        val caminho = uri?.let { repo.pastas.escolhida(it) }
        if (uri != null && caminho == null) { avisoBom = false; aviso = "Essa pasta não serve. Escolha uma pasta só do jogo." }
        aoTerminar(caminho)
    }
    override fun escolherPasta(inicial: String?, aoTerminar: (String?) -> Unit) {
        livrePedida = aoTerminar
        try { escolherLivre.launch(repo.pastas.pedido(inicial)) } catch (_: ActivityNotFoundException) { livrePedida = null; avisoBom = false; aviso = "Este aparelho não tem o seletor de pastas do Android" }
    }
    override fun atualizarTodos() { if (repo.podeInstalar()) lifecycleScope.launch { repo.atualizarTodos() } else pedirPermissao(TODAS) }
    override fun entrarNoSteamGrid() = EntrarActivity.abrirSteamGrid(this)
    override fun recarregar() { lifecycleScope.launch { repo.atualizar(forcar = true) } }
    override fun pagina(url: String) {
        val i = if (url == PERMISSAO) Intent(Settings.ACTION_MANAGE_UNKNOWN_APP_SOURCES, Uri.parse("package:$packageName")) else Intent(Intent.ACTION_VIEW, Uri.parse(url))
        try { startActivity(i) } catch (_: ActivityNotFoundException) { aviso = "Nenhum app abre essa página" }
    }

    /* ------------------------------------------------------------ controle
       A vira confirmar e B vira voltar. Teclado, pra testar: Enter, Esc, Q e E
       trocam de seção, X busca, Y detalhes, O opções, F filtros. */
    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        if (nav.encaixando != null && e.keyCode != KeyEvent.KEYCODE_VOLUME_UP && e.keyCode != KeyEvent.KEYCODE_VOLUME_DOWN) return true
        val controle = e.isFromSource(InputDevice.SOURCE_GAMEPAD) || e.isFromSource(InputDevice.SOURCE_JOYSTICK)
        // volume e afins não contam como "voltei pro controle"
        if (e.action == KeyEvent.ACTION_DOWN && (controle || !nav.digitando && (e.keyCode in KeyEvent.KEYCODE_DPAD_UP..KeyEvent.KEYCODE_DPAD_CENTER || e.keyCode == KeyEvent.KEYCODE_ENTER))) usarControle(e.device)
        val letra = !nav.digitando
        val atalho: (() -> Unit)? = when (e.keyCode) {
            KeyEvent.KEYCODE_BUTTON_L1 -> ({ nav.vizinha(-1) })
            KeyEvent.KEYCODE_BUTTON_R1 -> ({ nav.vizinha(1) })
            KeyEvent.KEYCODE_BUTTON_L2 -> ({ sons.andou(); nav.pular(-1) })
            KeyEvent.KEYCODE_BUTTON_R2 -> ({ sons.andou(); nav.pular(1) })
            KeyEvent.KEYCODE_BUTTON_X -> ::teclaX
            KeyEvent.KEYCODE_BUTTON_Y -> ::teclaY
            KeyEvent.KEYCODE_BUTTON_START, KeyEvent.KEYCODE_MENU -> ::teclaMenu
            KeyEvent.KEYCODE_BUTTON_SELECT -> ::teclaSelect
            KeyEvent.KEYCODE_Q -> if (letra) ({ nav.vizinha(-1) }) else null
            KeyEvent.KEYCODE_E -> if (letra) ({ nav.vizinha(1) }) else null
            KeyEvent.KEYCODE_X -> if (letra) ::teclaX else null
            KeyEvent.KEYCODE_Y -> if (letra) ::teclaY else null
            KeyEvent.KEYCODE_O -> if (letra) ::teclaMenu else null
            KeyEvent.KEYCODE_F -> if (letra) ::teclaSelect else null
            else -> null
        }
        if (atalho != null) { if (e.action == KeyEvent.ACTION_DOWN && e.repeatCount == 0) atalho(); return true }
        val trocado = when (e.keyCode) {
            KeyEvent.KEYCODE_BUTTON_A -> KeyEvent.KEYCODE_DPAD_CENTER
            KeyEvent.KEYCODE_BUTTON_B, KeyEvent.KEYCODE_ESCAPE -> KeyEvent.KEYCODE_BACK
            KeyEvent.KEYCODE_DPAD_UP, KeyEvent.KEYCODE_DPAD_DOWN, KeyEvent.KEYCODE_DPAD_LEFT, KeyEvent.KEYCODE_DPAD_RIGHT -> {
                val desceu = e.action == KeyEvent.ACTION_DOWN
                if (desceu) sons.andou()
                val r = super.dispatchKeyEvent(e)
                // ninguém quis a tecla: não há nada praquele lado
                if (desceu && !r && e.repeatCount == 0) sons.pedir(Som.LIMITE)
                return r
            }
            else -> return super.dispatchKeyEvent(e)
        }
        return super.dispatchKeyEvent(KeyEvent(e.downTime, e.eventTime, e.action, trocado, e.repeatCount, e.metaState, e.deviceId, e.scanCode, e.flags, e.source))
    }

    override fun dispatchGenericMotionEvent(e: MotionEvent): Boolean {
        if (e.isFromSource(InputDevice.SOURCE_JOYSTICK) && (kotlin.math.abs(e.getAxisValue(MotionEvent.AXIS_X)) > .5f || kotlin.math.abs(e.getAxisValue(MotionEvent.AXIS_Y)) > .5f)) usarControle(e.device)
        if (e.isFromSource(InputDevice.SOURCE_JOYSTICK)) {
            fun eixo(a: Int, b: Int) = e.getAxisValue(a).let { if (kotlin.math.abs(it) > .14f) it else e.getAxisValue(b).takeIf { v -> b >= 0 && kotlin.math.abs(v) > .14f } ?: 0f }
            nav.giro = androidx.compose.ui.geometry.Offset(eixo(MotionEvent.AXIS_Z, MotionEvent.AXIS_RX), eixo(MotionEvent.AXIS_RZ, MotionEvent.AXIS_RY))
        }
        return super.dispatchGenericMotionEvent(e)
    }

    private fun usarControle(d: InputDevice?) {
        val antes = entrada.atual
        entrada.atual = when (repo.ajustes.botoes) {
            BotoesNaTela.XBOX -> Entrada.XBOX
            BotoesNaTela.PLAYSTATION -> Entrada.PLAYSTATION
            BotoesNaTela.NINTENDO -> Entrada.NINTENDO
            BotoesNaTela.AUTOMATICO -> when (d?.vendorId) { SONY -> Entrada.PLAYSTATION; NINTENDO -> Entrada.NINTENDO; else -> Entrada.XBOX }
        }
        if (antes == Entrada.TOQUE) nav.camada(if (nav.gaveta != null) "gaveta" else nav.tela).refocar()
    }

    private fun teclaX() { if (nav.gaveta != null) return; if (nav.tela == Tela.Busca) { sons.pedir(Som.MOVER); nav.buscar(nav.busca.dropLast(1)) } else nav.abrir(Tela.Busca) }
    private fun teclaY() {
        if (nav.gaveta != null) return
        if (nav.tela == Tela.Busca) { sons.pedir(Som.MOVER); nav.buscar(nav.busca + " "); return }
        jogoEmFoco()?.let { nav.abrir(Tela.DoJogo(it)) }
    }
    /** Select abre os filtros do Descobrir (D-035), o mesmo botão que a Lista usa no Catálogo. */
    private fun teclaSelect() {
        if (nav.gaveta == Gaveta.Filtros) return nav.voltar()
        if (nav.gaveta == null && nav.tela == Tela.DeSecao(Secao.DESCOBRIR)) nav.mostrar(Gaveta.Filtros)
    }
    private fun teclaMenu() {
        if (nav.gaveta != null) return nav.voltar()
        val chave = jogoEmFoco() ?: return
        val j = dados?.jogo(chave) ?: return
        // na Biblioteca e na página do jogo, as opções são da recomp que está na tela
        val id = nav.foco?.drop(2)?.takeIf { f -> nav.tela == Tela.DeSecao(Secao.BIBLIOTECA) && j.fontes.any { it.port.id == f } }
            ?: nav.escolhas[chave]?.takeIf { nav.tela is Tela.DoJogo } ?: j.principal.port.id
        nav.mostrar(Gaveta.Opcoes(chave, id))
    }

    /** O jogo a que Y e menu se referem, pelo item em foco. */
    private fun jogoEmFoco(): String? {
        (nav.tela as? Tela.DoJogo)?.let { return it.chave }
        val f = nav.foco ?: return null
        return when {
            f.startsWith("j-") -> f.removePrefix("j-")
            nav.tela == Tela.DeSecao(Secao.INICIO) -> f.removePrefix("peca-").takeIf { dados?.jogo(it) != null } ?: nav.destaque?.takeIf { dados?.jogo(it) != null }
            nav.tela == Tela.DeSecao(Secao.BIBLIOTECA) -> dados?.jogoDe(f.drop(2))?.chave
            else -> null
        }
    }

    override fun dispatchTouchEvent(e: MotionEvent): Boolean {
        if (e.actionMasked == MotionEvent.ACTION_DOWN && e.getToolType(0) == MotionEvent.TOOL_TYPE_FINGER) entrada.atual = Entrada.TOQUE
        return super.dispatchTouchEvent(e)
    }

    private companion object { const val SONY = 0x054C; const val NINTENDO = 0x057E; const val FECHOU_LOGO_MS = 4000L; const val TODAS = "*"; const val DO_APP = "app|" }
}
