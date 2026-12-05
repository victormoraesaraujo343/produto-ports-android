package app.ports.launcher.ui

import android.graphics.Bitmap
import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.tween
import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyListState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateListOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.runtime.withFrameNanos
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.shadow
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.graphics.asAndroidBitmap
import androidx.compose.ui.graphics.asImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ports.core.Avaliacao
import app.ports.core.Estado
import app.ports.core.JogoNaTela
import app.ports.core.PortNaTela
import app.ports.core.Quando
import app.ports.launcher.R
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.withContext
import java.text.NumberFormat
import java.time.ZoneId
import java.util.Locale

/* A PÁGINA DO JOGO — no desenho da Lista de jogos (D-025): a arte atrás, o nome como ele é
   desenhado, os botões logo abaixo, a galeria grande e os cards. A página rola. Do Ports ficam a
   peça que se gira na mão, o encaixe ao jogar e a escolha da recomp. */

@Composable
fun TelaJogo(j: JogoNaTela, d: Dados) {
    val nav = LocalNav.current
    val emPe = LocalEmPe.current
    val p = j.fontes.find { it.port.id == nav.escolhas[j.chave] } ?: j.principal
    val app = p.port.appMulti?.let { m -> d.apps.find { it.id == m.id } }
    val galeria = p.port.capturas.ifEmpty { j.fontes.firstOrNull { it.port.capturas.isNotEmpty() }?.port?.capturas.orEmpty() }
    val camada = LocalCamada.current
    val rolagem = nav.rolagem(nav.tela.toString())
    // o botão muda (Instalar, Cancelar, Jogar), mas o foco continua nele
    val fase = if (p.progresso != null) 1 else if (p.instalado) 2 else 0
    LaunchedEffect(fase) { if (camada.ultimo == "principal") camada.refocar("principal") }
    val fileira = nav.lista("${nav.tela}-galeria")
    val comBotoes = comControle && nav.gaveta == null && nav.foco in NoTopo && LocalCamadaAtiva.current
    // ao entrar, o Compose passa o foco por onde calhar antes do botão, e rola a página até lá: ela começa do começo
    LaunchedEffect(Unit) { if (camada.ultimo == null || camada.ultimo == "principal") { snapshotFlow { nav.foco }.first { it == "principal" }; rolagem.scrollTo(0); fileira.scrollToItem(0) } }
    // os cards de baixo não têm mais nada a focar: chegando neles, a página vai até o fim
    val noFim = comControle && nav.gaveta == null && (nav.foco == "pagina" || nav.foco == "outra" || nav.foco == "arquivos") && LocalCamadaAtiva.current
    LaunchedEffect(noFim) { if (noFim) { withFrameNanos { }; rolagem.animateScrollTo(rolagem.maxValue, tween(260)) } }
    // de volta aos botões, a página volta ao topo: o nome do jogo não fica cortado em cima deles
    LaunchedEffect(comBotoes) { if (comBotoes) snapshotFlow { rolagem.value > 0 && !rolagem.isScrollInProgress }.collect { if (it) rolagem.animateScrollTo(0, tween(260)) } }

    val lado = if (emPe) 18.dp else MargemLado
    Column(Modifier.fillMaxSize()) {
        Column(Modifier.weight(1f).verticalScroll(rolagem).padding(top = if (emPe) 14.dp else 16.dp, bottom = 40.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
            Row(Modifier.fillMaxWidth().padding(horizontal = lado)) { BotaoIcone(R.drawable.ph_arrow_left, "Voltar", "voltar") { nav.voltar() } }
            if (emPe) Column(Modifier.padding(horizontal = lado), verticalArrangement = Arrangement.spacedBy(18.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(22.dp), verticalAlignment = Alignment.Bottom) { PecaGiravel(p.port, 126.dp); Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(9.dp)) { Titulo(p, 64.dp); Fatos(p) } }
                Botoes(j, p, app)
            } else Row(Modifier.padding(horizontal = lado), horizontalArrangement = Arrangement.spacedBy(34.dp), verticalAlignment = Alignment.CenterVertically) {
                PecaGiravel(p.port, 178.dp)
                Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(14.dp)) { Titulo(p, 92.dp); Fatos(p); Botoes(j, p, app) }
            }
            if (p.port.mesmoNome.isNotEmpty()) Texto("Há jogos com esse nome de ${emPortugues(p.port.mesmoNome)}. Confira na página do projeto qual é.", Tipo.corpo, Modifier.padding(horizontal = lado), cor = cores.meio)
            if (galeria.isNotEmpty()) Galeria(galeria, fileira, lado)
            val fora = Modifier.padding(horizontal = lado)
            if (emPe) Column(fora, verticalArrangement = Arrangement.spacedBy(16.dp)) { CardDaRecomp(j, p, Modifier.fillMaxWidth()); Ficha(p, Modifier.fillMaxWidth()) }
            else Row(fora, horizontalArrangement = Arrangement.spacedBy(18.dp)) { CardDaRecomp(j, p, Modifier.weight(1.12f).focusGroup()); Ficha(p, Modifier.weight(1f)) }
            p.port.pasta?.takeIf { p.port.appMulti == null }?.let { CardDosArquivos(it, fora.fillMaxWidth(), card()) }
        }
        if (!emPe) BarraDeDicas(Botao.MENU to "Opções", Botao.B to "Voltar")
    }
}

/** Os botões do topo da página. */
private val NoTopo = setOf("principal", "atualizar", "recomps", "mais")

private fun emPortugues(anos: List<Int>) = if (anos.size < 2) anos.joinToString() else anos.dropLast(1).joinToString(", ") + " e " + anos.last()

/** O logo do jogo, quando existe e aparece no fundo escuro; o nome escrito, quando não. A altura é a mesma: nada pula quando ele chega. */
@Composable
fun Titulo(p: PortNaTela, altura: Dp, escrito: TextStyle = if (LocalEmPe.current || p.titulo.length > 30) Tipo.titulo else Tipo.enorme, linhas: Int = 2) {
    val repo = LocalRepositorio.current
    val url = p.port.logo.takeIf { cores.escuro && repo.ajustes.capas }
    val logo by produceState(url?.let(logos::get), url) { value = url?.let { u -> logos[u] ?: run { delay(140); repo.imagens.carregar(u, LARGURA_DO_LOGO)?.let { aparado(it) }?.also { logos[u] = it } } } } // quem só passa pelo jogo não carrega nada
    val l = logo
    // já pronto, aparece direto; chegando depois, acende no lugar do nome
    val aceso = remember(p.port.id) { Animatable(if (l != null) 1f else 0f) }
    LaunchedEffect(l) { if (l != null) aceso.animateTo(1f, tween(220)) }
    Box(Modifier.fillMaxWidth().heightIn(min = altura).semantics { contentDescription = p.titulo }, contentAlignment = Alignment.BottomStart) {
        // o nome sai enquanto o logo entra, no mesmo lugar: nunca fica um vão entre os dois (#14)
        if (l == null || aceso.value < 1f) Texto(p.titulo, escrito, Modifier.graphicsLayer { alpha = if (l == null) 1f else 1f - aceso.value }, linhas = linhas)
        if (l != null) Image(l, null, Modifier.height(altura).widthIn(max = 400.dp).graphicsLayer { alpha = aceso.value }, contentScale = ContentScale.Fit, alignment = Alignment.BottomStart, filterQuality = FilterQuality.Medium)
    }
}
private const val LARGURA_DO_LOGO = 640
private val logos = java.util.Collections.synchronizedMap(object : LinkedHashMap<String, ImageBitmap>(16, .75f, true) { override fun removeEldestEntry(e: Map.Entry<String, ImageBitmap>) = size > 12 })

/** Sem a margem transparente em volta, que deixaria o logo pequeno e fora do alinhamento. Nulo se ele é quase preto: sumiria no fundo. */
private suspend fun aparado(img: ImageBitmap): ImageBitmap? = withContext(Dispatchers.Default) {
    val b = img.asAndroidBitmap(); val l = b.width; val a = b.height
    val px = IntArray(l * a).also { b.getPixels(it, 0, l, 0, 0, l, a) }
    var x0 = l; var x1 = -1; var y0 = a; var y1 = -1; var luz = 0.0; var n = 0
    for (y in 0 until a) for (x in 0 until l) { val c = px[y * l + x]; if (c ushr 24 > 40) { if (x < x0) x0 = x; if (x > x1) x1 = x; if (y < y0) y0 = y; if (y > y1) y1 = y; if ((x + y) % 8 == 0) { luz += android.graphics.Color.luminance(c); n++ } } }
    if (n == 0 || luz / n < .045) null else Bitmap.createBitmap(b, x0, y0, x1 - x0 + 1, y1 - y0 + 1).asImageBitmap()
}

@OptIn(ExperimentalLayoutApi::class)
@Composable
private fun Fatos(p: PortNaTela) {
    FlowRow(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        p.port.ano?.let { Texto("$it", Tipo.corpo.copy(fontWeight = Tipo.forte.fontWeight)) }
        p.console?.let { Texto(it, Tipo.corpo, cor = cores.texto2, linhas = 1) }
        EtiquetaDoSelo(p.selo, comQuem = true)
    }
}

@Composable
private fun Botoes(j: JogoNaTela, p: PortNaTela, app: app.ports.launcher.dados.AppNaTela?) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val emPe = LocalEmPe.current
    val principal: @Composable (Modifier) -> Unit = { m -> AcaoPrincipal(p, "principal", m, inicial = true, app = app) }
    val resto: @Composable RowScope.() -> Unit = {
        if (p.port.appMulti == null && p.estado == Estado.ATUALIZAR) BotaoTexto("Atualizar", "atualizar", if (emPe) Modifier.weight(1f) else Modifier, icone = R.drawable.ph_arrows_clockwise, reserva = "principal") { acoes.instalar(p.port.id) }
        if (j.fontes.size > 1) BotaoTexto("${j.fontes.size} recomps", "recomps", if (emPe) Modifier.weight(1f) else Modifier, icone = R.drawable.ph_swap) { nav.mostrar(Gaveta.Recomps(j.chave)) }
        BotaoIcone(R.drawable.ph_dots_three, "Opções", "mais") { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }
    }
    if (emPe) Column(verticalArrangement = Arrangement.spacedBy(11.dp)) {
        val sozinho = j.fontes.size == 1 && (p.port.appMulti != null || p.estado != Estado.ATUALIZAR)
        if (sozinho) Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) { principal(Modifier.weight(1f)); resto() }
        else { principal(Modifier.fillMaxWidth()); Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) { resto() } }
    } else Row(horizontalArrangement = Arrangement.spacedBy(11.dp)) { principal(if (p.progresso != null) Modifier.width(300.dp) else Modifier.widthIn(min = 150.dp, max = 340.dp)); resto() }
}

@Composable
private fun Galeria(urls: List<String>, fileira: LazyListState, lado: Dp) {
    val nav = LocalNav.current
    val alto = if (LocalEmPe.current) 168.dp else 190.dp
    // o que abriu e não é imagem de jogo (ícone, letra, pedaço de logo) sai da fila
    val fora = remember(urls) { mutableStateListOf<String>() }
    val boas = urls.filter { it !in fora }
    if (boas.isEmpty()) return
    LazyRow(Modifier.focusGroup(), fileira, PaddingValues(lado, 6.dp), horizontalArrangement = Arrangement.spacedBy(13.dp)) {
        itemsIndexed(boas, key = { _, u -> u }) { i, u -> Quadro(u, alto, "i-$i", "Imagem ${i + 1} de ${boas.size}", { fora.add(u) }) { nav.mostrar(Gaveta.Imagem(boas, i)) } }
    }
}

@Composable
private fun Quadro(url: String, alto: Dp, foco: String, rotulo: String, aoRecusar: () -> Unit, aoApertar: () -> Unit) {
    val repo = LocalRepositorio.current
    val c = cores
    val forma = RoundedCornerShape(14.dp)
    var img by remember(url) { mutableStateOf(repo.imagens.grandePronta(url, LARGURA_DO_QUADRO)) }
    var falhou by remember(url) { mutableStateOf(false) }
    LaunchedEffect(url) {
        if (img == null) img = repo.imagens.grande(url, LARGURA_DO_QUADRO)
        val i = img
        if (i == null && repo.imagens.morta(url)) aoRecusar()
        else if (i == null) { falhou = true; for (espera in longArrayOf(2_000, 8_000, 30_000)) { delay(espera); img = repo.imagens.grande(url, LARGURA_DO_QUADRO); if (img != null) break }; falhou = img == null } else if (minOf(i.width, i.height) < 120) aoRecusar()
    }
    val luz = acende(url, img != null)
    val larga = img?.let { (it.width.toFloat() / it.height).coerceIn(.62f, 1.9f) } ?: (16f / 9f)
    Box(
        Modifier.height(alto).width(alto * larga).apertavel(foco, raio = 14.dp, rotulo = rotulo, aoApertar = aoApertar)
            .then(if (repo.ajustes.leve) Modifier else Modifier.shadow(9.dp, forma, ambientColor = c.sombra, spotColor = c.sombra)).clip(forma).background(c.sobe).border(1.dp, Brush.verticalGradient(listOf(Color.White.copy(alpha = .22f), Color.White.copy(alpha = .03f))), forma),
        contentAlignment = Alignment.Center,
    ) {
        if (falhou) Icone(R.drawable.ph_image_broken_duotone, 36.dp, c.texto2)
        // pixel art pequena fica nítida; imagem grande suaviza
        else img?.let { Image(it, null, Modifier.fillMaxSize().graphicsLayer { alpha = luz.value }, contentScale = ContentScale.Crop, filterQuality = if (it.width < 400) FilterQuality.None else FilterQuality.Medium) }
    }
}
private const val LARGURA_DO_QUADRO = 800

@Composable
private fun card() = if (cores.escuro) Modifier.relevo(baixo = cores.plano.copy(alpha = .92f), alto = cores.planoAlto.copy(alpha = .92f)) else Modifier.relevo() // no claro, a sombra apareceria através do card

/** De quem é a recomp e o que se sabe dela. O nome técnico fica aqui, e não competindo com o do jogo. */
@Composable
private fun CardDaRecomp(j: JogoNaTela, p: PortNaTela, modifier: Modifier) {
    val acoes = LocalAcoes.current
    val nav = LocalNav.current
    Column(modifier.then(card()).padding(8.dp, 17.dp, 8.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Texto(if (p.port.appMulti != null) "Este app" else "Esta recomp", Tipo.miudoForte, cor = cores.texto2)
            Texto(p.port.appMulti?.nome ?: p.port.nomePort, Tipo.secao, linhas = 2)
            val sub = deQuem(p)
            if (sub.isNotEmpty()) Texto(sub, Tipo.corpo, cor = cores.texto2)
            // o que o aparelho não atende: vale ler antes de instalar
            (p.selo?.takeIf { it.impede }?.motivo?.let { it to cores.ruim } ?: p.aviso?.let { it to cores.meio })?.let { (t, cor) -> Texto(t, Tipo.corpo, cor = cor) }
        }
        Column {
            Linha("Página do projeto", "pagina", icone = R.drawable.ph_github_logo, corIcone = cores.texto2, aoApertar = { acoes.pagina(paginaDe(p)) }) { Icone(R.drawable.ph_arrow_square_out, 18.dp, cores.texto2) }
            if (j.fontes.size > 1) Linha("Escolher outra", "outra", icone = R.drawable.ph_swap, corIcone = cores.texto2, aoApertar = { nav.mostrar(Gaveta.Recomps(j.chave)) }) { Icone(R.drawable.ph_caret_right, 18.dp, cores.texto2) }
        }
    }
}

/** Autor, estrelas e o que convém saber antes de escolher. */
fun deQuem(p: PortNaTela) = listOfNotNull(
    p.port.repo.substringBefore('/').takeIf { it.isNotEmpty() && p.port.appMulti == null },
    p.port.estrelas?.let { "${NumberFormat.getInstance(Locale("pt", "BR")).format(it)} ${if (it == 1) "estrela" else "estrelas"}" },
    "feita com IA".takeIf { p.port.aiFlag }, "roda vários jogos".takeIf { p.port.appMulti != null },
).joinToString(", ").replaceFirstChar { if (p.port.repo.isEmpty() || p.port.appMulti != null) it.uppercase() else it.toString() }

@Composable
private fun Ficha(p: PortNaTela, modifier: Modifier) {
    val agora = System.currentTimeMillis()
    val estado = when (p.port.avaliacao) { Avaliacao.JOGAVEL -> "Jogável"; Avaliacao.EM_PARTE -> "Em parte"; Avaliacao.EXPERIMENTAL -> "Experimental"; Avaliacao.NENHUMA -> null }
    val fatos = listOfNotNull(
        estado?.let { Triple(R.drawable.ph_wrench_duotone, "Estado", it) },
        Quando.desde(p.port.atualizadoEm, agora, ZoneId.systemDefault())?.let { Triple(R.drawable.ph_pulse_duotone, "Última versão", it) },
        p.port.tamanho.takeIf { it.isNotEmpty() }?.let { Triple(R.drawable.ph_package_duotone, "Tamanho", it.replace('.', ',')) },
        p.versaoInstalada?.takeIf { it.isNotEmpty() }?.let { Triple(R.drawable.ph_check_circle_fill, "Instalada", it) },
        LocalRepositorio.current.jogadoEm(p.port.id).takeIf { it > 0 }?.let { Triple(R.drawable.ph_clock, "Última vez", Quando.jogado(it, agora, ZoneId.systemDefault()).removePrefix("Jogado ").replaceFirstChar { c -> c.uppercase() }) },
    )
    if (fatos.isEmpty()) return
    Column(modifier.then(card()).padding(20.dp, 17.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
        fatos.chunked(2).forEach { l ->
            Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                l.forEach { (ic, nome, valor) -> Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(11.dp), verticalAlignment = Alignment.CenterVertically) { Icone(ic, 26.dp, cores.texto2); Column { Texto(nome, Tipo.miudo, cor = cores.texto2, linhas = 1); Texto(valor, Tipo.forte, linhas = 2) } } }
                if (l.size == 1) Spacer(Modifier.weight(1f))
            }
        }
    }
}

@Composable
fun ImagemDaRede(url: String, largura: Int, escala: ContentScale, modifier: Modifier = Modifier) {
    val repo = LocalRepositorio.current
    var img by remember(url, largura) { mutableStateOf(repo.imagens.pronta(url, largura)) }
    LaunchedEffect(url, largura) { if (img == null) img = repo.imagens.carregarInsistindo(url, largura) }
    val luz = acende(url to largura, img != null)
    img?.let { Image(it, null, modifier.graphicsLayer { alpha = luz.value }, contentScale = escala, filterQuality = if (it.width < 400) FilterQuality.None else FilterQuality.Low) }
}
