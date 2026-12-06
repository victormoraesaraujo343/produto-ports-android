package app.ports.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.slideOutHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.spring
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.Orientation
import androidx.compose.foundation.gestures.detectHorizontalDragGestures
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.gestures.draggable
import androidx.compose.foundation.gestures.rememberDraggableState
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.lazy.rememberLazyListState
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.key.Key
import androidx.compose.ui.input.key.KeyEventType
import androidx.compose.ui.input.key.key
import androidx.compose.ui.input.key.onPreviewKeyEvent
import androidx.compose.ui.input.key.type
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ports.core.Estado
import app.ports.core.Nota
import app.ports.launcher.R
import app.ports.launcher.dados.Som
import kotlinx.coroutines.launch

/** Guarda a última gaveta enquanto ela sai, pra o conteúdo não sumir antes da animação. */
@Composable
fun Gavetas(nav: Navegacao, d: Dados?) {
    var ultima by remember { mutableStateOf<Gaveta?>(null) }
    if (nav.gaveta != null) ultima = nav.gaveta
    val abre by animateFloatAsState(if (nav.gaveta != null) 1f else 0f, if (nav.gaveta != null) spring(.82f, 380f) else tween(170), label = "gaveta") { if (it == 0f) ultima = null }
    val g = ultima ?: return
    val anel = remember { Anel() }
    CompositionLocalProvider(LocalCamada provides nav.camada("gaveta"), LocalCamadaAtiva provides (nav.gaveta != null), LocalAnel provides anel) { GavetaAberta(g, d, abre.coerceAtMost(1.02f)); if (nav.gaveta != null) GuardaDeFoco(nav.camada("gaveta")) }
}

/** Deitado, a gaveta vem da direita, perto do polegar; em pé, sobe de baixo. O dedo arrasta pra fechar. */
@Composable
private fun GavetaAberta(g: Gaveta, d: Dados?, abre: Float) {
    val nav = LocalNav.current
    val emPe = LocalEmPe.current
    val puxa = remember(g::class) { Animatable(0f) }
    val escopo = rememberCoroutineScope()
    val limite = with(LocalDensity.current) { 90.dp.toPx() }
    Box(Modifier.fillMaxSize().graphicsLayer { alpha = abre.coerceIn(0f, 1f) }.background(Color(0xB8040909)).pointerInput(Unit) { detectTapGestures { nav.voltar() } })
    if (g is Gaveta.Imagem) return Visor(g, abre)
    if (g is Gaveta.BoasVindas) return BoasVindas(d, abre)
    Box(Modifier.fillMaxSize().then(if (emPe) Modifier else Modifier.padding(12.dp)), contentAlignment = if (emPe) Alignment.BottomCenter else Alignment.CenterEnd) {
        Column(
            Modifier.graphicsLayer { val x = (1 - abre) * (if (emPe) size.height else size.width) * .7f + puxa.value; if (emPe) translationY = x else translationX = x; alpha = (abre * 1.4f).coerceIn(0f, 1f) }
                .draggable(
                    rememberDraggableState { v -> escopo.launch { puxa.snapTo((puxa.value + v).coerceAtLeast(0f)) } }, if (emPe) Orientation.Vertical else Orientation.Horizontal,
                    onDragStopped = { v -> if (puxa.value > limite || v > 1400f) nav.voltar() else puxa.animateTo(0f, spring(.75f, 420f)) },
                )
                .then(if (emPe) Modifier.fillMaxWidth().heightIn(max = 640.dp) else Modifier.width(380.dp).fillMaxHeight())
                .relevo(26.dp, cores.planoAlto, cores.plano, 18.dp)
                .comAnel(LocalAnel.current!!) // dentro da superfície: a sombra do sistema a desenha por cima do que vier antes
                .pointerInput(Unit) { detectTapGestures { } } // tocar dentro não fecha
                .padding(14.dp),
        ) {
            if (emPe) Box(Modifier.align(Alignment.CenterHorizontally).padding(bottom = 8.dp).size(40.dp, 4.dp).clip(RoundedCornerShape(2.dp)).background(cores.texto2.copy(alpha = .5f)))
            when (g) {
                is Gaveta.Opcoes -> Opcoes(g, d)
                Gaveta.Filtros -> Filtros(d)
                is Gaveta.Recomps -> Recomps(g, d)
                is Gaveta.Desinstalar -> Desinstalar(g, d)
                is Gaveta.DesinstalarApp -> DesinstalarApp(g, d)
                Gaveta.SteamGridDB -> SteamGridDB()
                Gaveta.ChaveCapas -> ChaveCapas()
                Gaveta.ChaveIgdb -> ChaveIgdb()
                is Gaveta.NomeDaCapa -> NomeDaCapa(g)
                Gaveta.Licencas -> Licencas()
                Gaveta.Permissao -> Permissao()
                is Gaveta.NaoAbriu -> NaoAbriu(g, d)
                is Gaveta.Imagem, Gaveta.BoasVindas -> Unit
            }
        }
    }
}

@Composable
internal fun Cabecalho(titulo: String, sub: String? = null, antes: (@Composable () -> Unit)? = null) {
    val nav = LocalNav.current
    Row(Modifier.padding(6.dp, 2.dp, 2.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
        antes?.invoke()
        Column(Modifier.weight(1f)) { Texto(titulo, Tipo.subtitulo, linhas = 2); if (sub != null) Texto(sub, Tipo.miudo, cor = cores.texto2, linhas = 1) }
        BotaoIcone(R.drawable.ph_x, "Fechar", "fechar") { nav.voltar() }
    }
}

@Composable
private fun Opcoes(g: Gaveta.Opcoes, d: Dados?) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val repo = LocalRepositorio.current
    val j = d?.jogo(g.chave)
    val p = j?.fontes?.find { it.port.id == g.id }
    if (j == null || p == null) { LaunchedEffect(Unit) { nav.voltar() }; return }
    val m = p.port.appMulti
    Cabecalho(p.titulo, (m?.nome ?: p.port.nomePort).takeIf { !it.equals(p.titulo, ignoreCase = true) }) { Objeto(p.port, 46.dp) }
    Column(Modifier.verticalScroll(rememberScrollState()).padding(4.dp)) {
        Texto("Funcionou aqui?", Tipo.secao, Modifier.padding(6.dp, 0.dp, 0.dp, 8.dp))
        val nota = repo.notaDe(g.id)
        Segmentos(
            "nota", listOf(Opcao(Nota.FUNCIONOU, "Funcionou", R.drawable.ph_check_circle, R.drawable.ph_seal_check_fill), Opcao(Nota.EM_PARTE, "Em parte", R.drawable.ph_warning_circle, R.drawable.ph_warning_circle_fill), Opcao(Nota.NAO_FUNCIONOU, "Não funcionou", R.drawable.ph_prohibit, R.drawable.ph_prohibit_fill)),
            nota, Modifier.fillMaxWidth().padding(bottom = 10.dp),
        ) { repo.anotar(g.id, if (it == nota) null else it) } // apertar de novo tira a nota
        val naTela = nav.tela == Tela.DoJogo(g.chave)
        val atualizar = m == null && p.estado == Estado.ATUALIZAR
        val quieta = cores.texto2
        if (atualizar) Linha("Atualizar", "o-atualizar", icone = R.drawable.ph_arrows_clockwise, corIcone = cores.bom, sub = p.port.versaoMaisNova, inicial = true, aoApertar = { nav.voltar(); acoes.instalar(g.id) })
        if (!naTela) Linha("Detalhes", "o-detalhes", icone = R.drawable.ph_info, corIcone = quieta, inicial = !atualizar, aoApertar = { nav.escolhas[g.chave] = g.id; nav.abrir(Tela.DoJogo(g.chave)) })
        if (j.fontes.size > 1) Linha("Trocar de recomp", "o-trocar", icone = R.drawable.ph_swap, corIcone = quieta, aoApertar = { nav.mostrar(Gaveta.Recomps(g.chave)) }) { Texto("${j.fontes.size}", Tipo.corpo, cor = quieta) }
        Linha("Trocar capa", "o-capa", icone = R.drawable.ph_image, corIcone = quieta, inicial = naTela && !atualizar, aoApertar = { nav.nomeDaCapa = null; nav.abrir(Tela.Capas(g.chave, g.id)) })
        Linha("Página do projeto", "o-pagina", icone = R.drawable.ph_github_logo, corIcone = quieta, aoApertar = { acoes.pagina(paginaDe(p)) })
        if (p.instalado) Linha(if (m == null) "Desinstalar" else "Tirar da biblioteca", "o-remover", icone = R.drawable.ph_trash, cor = cores.ruim, aoApertar = { if (m != null) nav.voltar(); acoes.remover(g.id) })
    }
}

/** As recomps do mesmo jogo. Escolher uma já volta pra página, com o botão dela pronto. */
@Composable
private fun Recomps(g: Gaveta.Recomps, d: Dados?) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val j = d?.jogo(g.chave)
    if (j == null) { LaunchedEffect(Unit) { nav.voltar() }; return }
    val atual = nav.escolhas[g.chave] ?: j.principal.port.id
    val naTela = nav.tela == Tela.DoJogo(g.chave)
    Cabecalho("Qual recomp?", j.principal.titulo)
    LazyColumn(contentPadding = PaddingValues(4.dp), verticalArrangement = Arrangement.spacedBy(4.dp)) {
        itemsIndexed(j.fontes, key = { _, f -> f.port.id }) { i, f ->
            val esta = f.port.id == atual
            Row(verticalAlignment = Alignment.CenterVertically) {
                Row(
                    Modifier.weight(1f).heightIn(min = 64.dp).apertavel("r-${f.port.id}", inicial = esta, raio = 16.dp, folga = (-1).dp, papel = Role.RadioButton, selecionado = esta) { nav.escolhas[g.chave] = f.port.id; if (naTela) { nav.camada(nav.tela).refocar("principal"); nav.voltar() } else nav.abrir(Tela.DoJogo(g.chave)) }.padding(14.dp, 10.dp),
                    horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
                ) {
                    Icone(if (esta) R.drawable.ph_check_circle_fill else R.drawable.ph_circle, 24.dp, if (esta) cores.bom else cores.texto2.copy(alpha = .55f))
                    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) {
                        Texto(f.port.appMulti?.nome ?: f.port.nomePort, Tipo.forte, linhas = 2)
                        val sub = listOfNotNull("Indicada".takeIf { i == 0 }, deQuem(f).takeIf { it.isNotEmpty() }).joinToString(", ")
                        if (sub.isNotEmpty()) Texto(sub, Tipo.miudo, cor = cores.texto2, linhas = 2)
                        if (f.instalado) Texto("Instalada", Tipo.miudoForte, cor = cores.texto) else EtiquetaDoSelo(f.selo, comQuem = true)
                    }
                }
                // ver o projeto antes de escolher (#9)
                BotaoIcone(R.drawable.ph_github_logo, "GitHub de ${f.port.nomePort}", "g-${f.port.id}", fundo = false) { acoes.pagina(paginaDe(f)) }
            }
        }
    }
}

/** Os filtros do Descobrir, atrás do Select (D-035): o que mostrar e de que console. Escolher já filtra; B fecha. */
@Composable
private fun Filtros(d: Dados?) {
    val nav = LocalNav.current
    Cabecalho("Filtros")
    val mostrar = listOf(
        Triple(FiltroLista.TODOS, "Todos", d?.jogos?.size ?: 0),
        Triple(FiltroLista.FUNCIONA, "Deve funcionar", remember(d) { d?.jogos?.count(::funciona) ?: 0 }),
        Triple(FiltroLista.VARIOS, "Vários jogos", d?.apps?.size ?: 0),
    )
    val consoles = listOf<Pair<String?, Int>>(null to (d?.jogos?.size ?: 0)) + d?.consoles.orEmpty()
    val varios = nav.filtro == FiltroLista.VARIOS
    LazyColumn(contentPadding = PaddingValues(4.dp)) {
        item(key = "t-mostrar") { Texto("Mostrar", Tipo.miudoForte, Modifier.padding(12.dp, 2.dp, 12.dp, 6.dp), cor = cores.texto2) }
        items(mostrar, key = { "m-${it.first}" }) { (f, nome, n) ->
            Linha(nome, "m-${f.name}", inicial = f == nav.filtro, selecionado = f == nav.filtro, aoApertar = { nav.filtrar(f, if (f == FiltroLista.VARIOS) null else nav.console) }) {
                if (f == nav.filtro) Icone(R.drawable.ph_check, 18.dp); Texto("$n", Tipo.corpo, cor = cores.texto2)
            }
        }
        item(key = "t-console") { Texto("Console", Tipo.miudoForte, Modifier.padding(12.dp, 18.dp, 12.dp, 6.dp), cor = cores.texto2) }
        items(consoles, key = { "c-${it.first ?: "todos"}" }) { (nome, n) ->
            val sel = !varios && nome == nav.console
            Linha(nome ?: "Todos os consoles", "c-${nome ?: "todos"}", selecionado = sel, aoApertar = { nav.filtrar(if (varios) FiltroLista.TODOS else nav.filtro, nome) }) {
                if (sel) Icone(R.drawable.ph_check, 18.dp); Texto("$n", Tipo.corpo, cor = cores.texto2)
            }
        }
    }
}

@Composable
private fun SteamGridDB() {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    val acoes = LocalAcoes.current
    val tem = repo.temSteamGridDb
    Cabecalho("SteamGridDB")
    Column(Modifier.verticalScroll(rememberScrollState()).padding(4.dp)) {
        Linha(if (tem) "Conectar de novo" else "Entrar no site", "sg-entrar", icone = R.drawable.ph_user_circle, corIcone = cores.texto2, inicial = true, aoApertar = { nav.voltar(); acoes.entrarNoSteamGrid() })
        Linha("Colar a chave", "sg-colar", icone = R.drawable.ph_key, corIcone = cores.texto2, aoApertar = { nav.mostrar(Gaveta.ChaveCapas) })
        if (tem) Linha("Desconectar", "sg-sair", icone = R.drawable.ph_sign_out, cor = cores.ruim, aoApertar = { repo.chaveSteamGridDb = ""; nav.voltar() })
        else Texto("Entre com a sua conta da Steam no site e gere a chave. O app a reconhece sozinho.", Tipo.miudo, Modifier.padding(14.dp), cor = cores.texto2)
    }
}

@Composable
private fun ChaveCapas() {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    var texto by remember { mutableStateOf("") }
    val salvar = { if (texto.isNotBlank()) { repo.conectarSteamGrid(texto); nav.voltar() } }
    Cabecalho("Chave do SteamGridDB")
    Column(Modifier.verticalScroll(rememberScrollState()).padding(4.dp, 0.dp, 4.dp, 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Campo(texto, "Colar a chave", Modifier.fillMaxWidth(), aoConcluir = salvar) { texto = it.trim() }
        BotaoTexto("Conectar", "salvar", Modifier.fillMaxWidth(), Estilo.PRIMARIO, inicial = comControle) { salvar() }
    }
}

@Composable
private fun ChaveIgdb() {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    val acoes = LocalAcoes.current
    var id by remember { mutableStateOf(repo.igdbId) }
    var segredo by remember { mutableStateOf("") }
    val salvar = { if (id.isNotBlank() && segredo.isNotBlank()) { repo.usarIgdb(id, segredo); nav.voltar() } }
    Cabecalho("IGDB")
    Column(Modifier.verticalScroll(rememberScrollState()).padding(4.dp, 0.dp, 4.dp, 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Texto("Crie um app no site da Twitch e cole aqui o Client ID e o Client Secret.", Tipo.corpo, cor = cores.texto2)
        Campo(id, "Client ID", Modifier.fillMaxWidth()) { id = it.trim() }
        Campo(segredo, if (repo.temIgdb) "Colar outro Client Secret" else "Client Secret", Modifier.fillMaxWidth(), primeiro = false, aoConcluir = salvar) { segredo = it.trim() }
        BotaoTexto("Salvar", "salvar", Modifier.fillMaxWidth(), Estilo.PRIMARIO, inicial = comControle) { salvar() }
        BotaoTexto("Criar o app na Twitch", "criar", Modifier.fillMaxWidth(), icone = R.drawable.ph_arrow_square_out) { acoes.pagina("https://dev.twitch.tv/console/apps/create") }
        if (repo.temIgdb) BotaoTexto("Desconectar", "remover", Modifier.fillMaxWidth(), Estilo.PERIGO) { repo.usarIgdb("", ""); nav.voltar() }
    }
}

@Composable
private fun NomeDaCapa(g: Gaveta.NomeDaCapa) {
    val nav = LocalNav.current
    var nome by remember { mutableStateOf(g.nome) }
    val buscar = { if (nome.isNotBlank()) { nav.nomeDaCapa = nome.trim(); nav.voltar() } }
    Cabecalho("Procurar capas de")
    Column(Modifier.padding(4.dp, 0.dp, 4.dp, 6.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
        Campo(nome, "Nome do jogo", Modifier.fillMaxWidth(), aoConcluir = buscar) { nome = it }
        BotaoTexto("Procurar", "procurar", Modifier.fillMaxWidth(), Estilo.PRIMARIO, inicial = comControle) { buscar() }
    }
}

@Composable
private fun Permissao() {
    val acoes = LocalAcoes.current
    Cabecalho("Permitir instalações")
    Texto("Ligue “Permitir desta fonte” e volte.", Tipo.corpo, Modifier.padding(6.dp, 0.dp, 6.dp, 16.dp), cor = cores.texto2)
    BotaoTexto("Abrir a permissão", "abrir", Modifier.fillMaxWidth(), Estilo.PRIMARIO, tecla = Botao.A, inicial = true) { acoes.pagina(PERMISSAO) }
}
const val PERMISSAO = "permissao:"

@Composable
private fun NaoAbriu(g: Gaveta.NaoAbriu, d: Dados?) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val p = d?.recomp(g.id)
    if (p == null) { LaunchedEffect(Unit) { nav.voltar() }; return }
    Cabecalho("${p.titulo} fechou logo", p.port.nomePort)
    Linha("Tentar de novo", "n-de-novo", icone = R.drawable.ph_play, inicial = true, aoApertar = { nav.voltar(); acoes.jogar(g.id) })
    Linha("Ver problemas conhecidos", "n-issues", icone = R.drawable.ph_github_logo, aoApertar = { acoes.pagina(paginaDe(p) + if (p.port.repo.isNotEmpty()) "/issues" else "") })
    Linha("Detalhes", "n-detalhes", icone = R.drawable.ph_info, aoApertar = { d.jogoDe(g.id)?.let { nav.escolhas[it.chave] = g.id; nav.abrir(Tela.DoJogo(it.chave)) } })
}

@Composable
private fun Licencas() {
    val ctx = LocalContext.current
    var aberta by remember { mutableStateOf<String?>(null) }
    val a = aberta
    Cabecalho("Licenças")
    if (a == null) Column {
        listOf("onest-OFL.txt" to "Onest", "phosphor-MIT.txt" to "Phosphor Icons", "kenney-CC0.txt" to "Kenney Input Prompts").forEachIndexed { i, (arq, nome) -> Linha(nome, "l-$arq", inicial = i == 0, aoApertar = { aberta = arq }) }
    } else {
        val texto = remember(a) { ctx.assets.open("licencas/$a").bufferedReader().use { it.readText() } }
        LazyColumn(contentPadding = PaddingValues(6.dp)) { itemsIndexed(texto.split("\n\n")) { i, t -> Box(Modifier.fillMaxWidth().apertavel("p-$i", inicial = i == 0, folga = 0.dp) { aberta = null }.padding(6.dp)) { Texto(t.trim(), Tipo.miudo, cor = cores.texto2) } } }
    }
}

/** Tela cheia da galeria: ← e → trocam, tocar ou B fecha. */
@Composable
private fun Visor(g: Gaveta.Imagem, abre: Float) {
    val nav = LocalNav.current
    val n = g.urls.size
    fun mudar(i: Int) { nav.som(Som.MOVER); nav.gaveta = g.copy(indice = (i + n) % n) }
    Box(
        Modifier.fillMaxSize().comAnel(LocalAnel.current!!).graphicsLayer { alpha = abre.coerceIn(0f, 1f); val k = .94f + .06f * abre; scaleX = k; scaleY = k }.background(Color(0xF2060B0C)).onPreviewKeyEvent { e ->
            if (e.key != Key.DirectionRight && e.key != Key.DirectionLeft) return@onPreviewKeyEvent false
            if (e.type == KeyEventType.KeyDown) mudar(g.indice + if (e.key == Key.DirectionRight) 1 else -1)
            true
        }, contentAlignment = Alignment.Center,
    ) {
        Box(Modifier.fillMaxSize().pointerInput(g.indice) { var x = 0f; detectHorizontalDragGestures({ x = 0f }, { if (x < -60.dp.toPx()) mudar(g.indice + 1) else if (x > 60.dp.toPx()) mudar(g.indice - 1) }) { _, v -> x += v } }.pointerInput(g.indice) { detectTapGestures { p -> if (p.x < size.width * .25f) mudar(g.indice - 1) else if (p.x > size.width * .75f) mudar(g.indice + 1) else nav.voltar() } })
        AnimatedContent(g.indice, transitionSpec = { val l = if ((targetState - initialState + n) % n == 1) 1 else -1; (slideInHorizontally(tween(260)) { it / 6 * l } + fadeIn(tween(200))) togetherWith (slideOutHorizontally(tween(200)) { -it / 8 * l } + fadeOut(tween(120))) }, label = "visor") { i -> ImagemDaRede(g.urls[i], 1600, ContentScale.Fit, Modifier.fillMaxSize().padding(24.dp, 24.dp, 24.dp, 44.dp)) }
        Row(Modifier.align(Alignment.BottomCenter).padding(bottom = 10.dp), verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(18.dp)) { Texto("${g.indice + 1} de $n", Tipo.miudo, cor = Color.White) }
        BotaoIcone(R.drawable.ph_x, "Fechar", "fechar", Modifier.align(Alignment.TopEnd).padding(16.dp), inicial = true) { nav.voltar() }
    }
}
