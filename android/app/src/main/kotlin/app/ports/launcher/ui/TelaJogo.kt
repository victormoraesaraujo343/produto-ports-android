package app.ports.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.focusGroup
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.focus.focusRequester
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ports.core.Avaliacao
import app.ports.core.Estado
import app.ports.core.JogoNaTela
import app.ports.core.Nivel
import app.ports.core.PortNaTela
import app.ports.core.Quando
import app.ports.launcher.R
import java.text.NumberFormat
import java.time.ZoneId
import java.util.Locale

@Composable
fun TelaJogo(j: JogoNaTela, d: Dados) {
    val nav = LocalNav.current
    val p = j.fontes.find { it.port.id == nav.escolhas[j.chave] } ?: j.principal
    val app = p.port.appMulti?.let { m -> d.apps.find { it.id == m.id } }
    val galeria = p.port.capturas.ifEmpty { j.fontes.firstOrNull { it.port.capturas.isNotEmpty() }?.port?.capturas.orEmpty() }
    val camada = LocalCamada.current
    val acoes = LocalAcoes.current
    // de "Jogar" pra cima vem a última linha da coluna, e não o ícone que por acaso está em cima
    val ultima = remember { FocusRequester() }
    val variasLinhas = j.fontes.size > 1 || p.port.appMulti != null
    // o botão muda (Instalar, Cancelar, Jogar), mas o foco continua nele
    val fase = if (p.progresso != null) 1 else if (p.instalado) 2 else 0
    LaunchedEffect(fase) { if (camada.ultimo == "principal") camada.refocar("principal") }

    val corpo: @Composable (Modifier) -> Unit = { m ->
        Column(m.verticalScroll(rememberScrollState()).padding(horizontal = 4.dp), verticalArrangement = Arrangement.spacedBy(12.dp)) {
            Column(verticalArrangement = Arrangement.spacedBy(6.dp)) {
                Row(horizontalArrangement = Arrangement.spacedBy(16.dp), verticalAlignment = Alignment.CenterVertically) { Texto(p.titulo, Tipo.titulo, Modifier.weight(1f), linhas = 2); if (!LocalEmPe.current) SeloVeredito(p.veredito, grande = true) }
                p.origem?.let { Texto(it, Tipo.corpo, cor = cores.texto2) }
                if (LocalEmPe.current) SeloVeredito(p.veredito, grande = true)
                if (p.port.mesmoNome.isNotEmpty()) Texto("Há jogos com esse nome de ${emPortugues(p.port.mesmoNome)}. Confira na página do projeto qual é.", Tipo.corpo, cor = cores.meio)
                // estado e data já estão nos fatos logo abaixo: o motivo só entra quando diz outra coisa (D-014)
                p.veredito?.takeIf { it.nivel == Nivel.PEDE_MAIS || it.nivel == Nivel.NAO_RODA || LocalRepositorio.current.notaDe(p.port.id) != null }?.let { Texto(it.motivo, Tipo.corpo, cor = cores.texto2) }
            }
            Fatos(p)
            if (variasLinhas) j.fontes.forEachIndexed { i, f -> Recomp(f, f.port.id == p.port.id, i == 0 && j.fontes.size > 1, ultima.takeIf { galeria.isEmpty() && i == j.fontes.lastIndex }) { nav.escolhas[j.chave] = f.port.id } }
            if (galeria.isNotEmpty()) Galeria(galeria, ultima, grande = !variasLinhas)
            Spacer(Modifier.height(8.dp))
        }
    }
    val principal: @Composable (Modifier) -> Unit = { m -> AcaoPrincipal(p, "principal", m, Botao.A.takeIf { focoDaTela().let { it == null || it == "principal" } }, inicial = true, app = app, acima = ultima.takeIf { galeria.isNotEmpty() || variasLinhas }) }
    val atualizar: @Composable () -> Unit = { if (p.port.appMulti == null && p.estado == Estado.ATUALIZAR) BotaoTexto("Atualizar", "atualizar", icone = R.drawable.ph_arrows_clockwise, reserva = "principal") { acoes.instalar(p.port.id) } }
    if (LocalEmPe.current) Column(Modifier.fillMaxSize().padding(18.dp, 18.dp, 18.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) {
            BotaoIcone(R.drawable.ph_arrow_left, "Voltar", "voltar") { nav.voltar() }
            PecaGiravel(p.port, 150.dp)
            BotaoIcone(R.drawable.ph_dots_three, "Opções", "mais") { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }
        }
        corpo(Modifier.weight(1f)); Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { atualizar(); principal(Modifier.weight(1f)) }
    } else Column(Modifier.fillMaxSize().padding(MargemLado, 20.dp, MargemLado, 0.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(30.dp)) {
            Column(Modifier.width(250.dp).fillMaxHeight()) {
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) { BotaoIcone(R.drawable.ph_arrow_left, "Voltar", "voltar") { nav.voltar() }; BotaoIcone(R.drawable.ph_dots_three, "Opções", "mais") { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) } }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { PecaGiravel(p.port, 214.dp) }
            }
            corpo(Modifier.weight(1f))
        }
        Row(Modifier.height(if (comControle) 80.dp else 92.dp).fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) { Dicas(Botao.B to "Voltar", Botao.MENU to "Opções"); Spacer(Modifier.weight(1f)); atualizar(); Spacer(Modifier.width(10.dp)); principal(Modifier.widthIn(min = 240.dp, max = 420.dp)) }
    }
}

private fun emPortugues(anos: List<Int>) = if (anos.size < 2) anos.joinToString() else anos.dropLast(1).joinToString(", ") + " e " + anos.last()

@Composable
private fun Fatos(p: PortNaTela) {
    val agora = System.currentTimeMillis()
    val estado = when (p.port.avaliacao) { Avaliacao.JOGAVEL -> "Jogável"; Avaliacao.EM_PARTE -> "Em parte"; Avaliacao.EXPERIMENTAL -> "Experimental"; Avaliacao.NENHUMA -> null }
    val fatos = listOfNotNull(
        estado?.let { Triple(R.drawable.ph_wrench_duotone, "Estado", it) },
        Quando.desde(p.port.atualizadoEm, agora, ZoneId.systemDefault())?.let { Triple(R.drawable.ph_pulse_duotone, "Última versão", it) },
        p.port.tamanho.takeIf { it.isNotEmpty() }?.let { Triple(R.drawable.ph_package_duotone, "Tamanho", it) },
    )
    if (fatos.isEmpty()) return
    val um: @Composable (Triple<Int, String, String>, Modifier) -> Unit = { (ic, nome, valor), m ->
        Row(m, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) { Icone(ic, 28.dp, cores.texto2); Column { Texto(nome, Tipo.miudo, cor = cores.texto2, linhas = 1); Texto(valor, Tipo.corpo.copy(fontWeight = Tipo.forte.fontWeight), linhas = 1) } }
    }
    Column(Modifier.fillMaxWidth().painel().padding(18.dp, 14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        fatos.chunked(if (LocalEmPe.current) 2 else 4).forEach { l -> Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { l.forEach { um(it, Modifier.weight(1f)) } } }
    }
}

@Composable
private fun Recomp(f: PortNaTela, escolhida: Boolean, indicada: Boolean, chamada: FocusRequester?, aoEscolher: () -> Unit) {
    val acoes = LocalAcoes.current
    val c = cores
    Row(Modifier.fillMaxWidth().painel(if (escolhida) c.sobe else c.plano), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).heightIn(min = 64.dp).apertavel("r-${f.port.id}", raio = 20.dp, folga = (-4).dp, papel = Role.RadioButton, selecionado = escolhida, chamada = chamada, aoApertar = aoEscolher).padding(16.dp, 10.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Box(Modifier.size(24.dp).clip(CircleShape).background(if (escolhida) c.texto else c.texto2).padding(if (escolhida) 7.dp else 2.dp).clip(CircleShape).background(if (escolhida) c.sobe else c.plano))
            Column(Modifier.weight(1f)) {
                Row(horizontalArrangement = Arrangement.spacedBy(9.dp), verticalAlignment = Alignment.CenterVertically) {
                    Texto(f.port.appMulti?.nome ?: f.port.nomePort, Tipo.forte, Modifier.weight(1f, fill = false), linhas = 1)
                    if (indicada) Box(Modifier.placa(c.prim, 7.dp, .2f).padding(8.dp, 2.dp)) { Texto("Indicada", Tipo.trilho, cor = c.naPrim) }
                }
                val sub = listOfNotNull(
                    f.port.repo.substringBefore('/').takeIf { it.isNotEmpty() && f.port.appMulti == null },
                    f.port.estrelas?.let { "${NumberFormat.getInstance(Locale("pt", "BR")).format(it)} ${if (it == 1) "estrela" else "estrelas"}" },
                    "Feita com IA".takeIf { f.port.aiFlag }, "Roda vários jogos".takeIf { f.port.appMulti != null },
                ).joinToString(", ")
                if (sub.isNotEmpty()) Texto(sub, Tipo.miudo, cor = c.texto2, linhas = 1)
            }
            if (f.instalado) Icone(R.drawable.ph_check, 18.dp, c.texto2)
            else if (!escolhida) SeloVeredito(f.veredito)
        }
        BotaoIcone(R.drawable.ph_github_logo, "GitHub de ${f.port.nomePort}", "g-${f.port.id}", Modifier.padding(end = 6.dp), fundo = false) { acoes.pagina(paginaDe(f)) }
    }
}

@Composable
private fun Galeria(urls: List<String>, chamada: FocusRequester, grande: Boolean) {
    val nav = LocalNav.current
    LazyRow(horizontalArrangement = Arrangement.spacedBy(10.dp), contentPadding = PaddingValues(6.dp), modifier = Modifier.offset(x = (-6).dp).focusRequester(chamada).focusGroup()) {
        itemsIndexed(urls, key = { _, u -> u }) { i, u ->
            Box(Modifier.size(if (grande) 232.dp else 156.dp, if (grande) 130.dp else 88.dp).apertavel("i-$i", raio = 12.dp, folga = 0.dp, rotulo = "Imagem ${i + 1}") { nav.mostrar(Gaveta.Imagem(urls, i)) }.clip(RoundedCornerShape(12.dp)).background(cores.plano)) { ImagemDaRede(u, 560, ContentScale.Crop, Modifier.fillMaxSize()) }
        }
    }
}

@Composable
fun ImagemDaRede(url: String, largura: Int, escala: ContentScale, modifier: Modifier = Modifier) {
    val repo = LocalRepositorio.current
    var img by remember(url, largura) { mutableStateOf(repo.imagens.pronta(url, largura)) }
    LaunchedEffect(url, largura) { if (img == null) img = repo.imagens.carregarInsistindo(url, largura) }
    // pixel art pequena fica nítida; imagem grande suaviza
    img?.let { Image(it, null, modifier, contentScale = escala, filterQuality = if (it.width < 400) FilterQuality.None else FilterQuality.Low) }
}
