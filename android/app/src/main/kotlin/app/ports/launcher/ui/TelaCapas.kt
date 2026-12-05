package app.ports.launcher.ui

import androidx.compose.foundation.Image
import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.grid.GridCells
import androidx.compose.foundation.lazy.grid.LazyVerticalGrid
import androidx.compose.foundation.lazy.grid.itemsIndexed
import androidx.compose.foundation.lazy.grid.rememberLazyGridState
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.itemsIndexed
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.produceState
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.FilterQuality
import androidx.compose.ui.graphics.ImageBitmap
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ports.core.JogoNaTela
import app.ports.core.PortNaTela
import app.ports.launcher.R
import app.ports.launcher.dados.CapaPossivel
import app.ports.launcher.dados.JogoAchado

/**
 * Trocar a capa de um jogo (#12). Com controle, a capa em foco já aparece na peça
 * e A a escolhe; no toque, o primeiro toque mostra e o botão confirma.
 */
@Composable
fun TelaCapas(j: JogoNaTela, p: PortNaTela) {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    val controle = comControle
    val emPe = LocalEmPe.current
    val id = p.port.id
    val nome = nav.nomeDaCapa
    // a chave pode ter sido posta agora, na gaveta
    val fontes = nav.gaveta.let { repo.temSteamGridDb to repo.temIgdb }
    val jogos by produceState<List<JogoAchado>?>(null, id, nome, fontes) { value = null; value = if (nome == null) listOfNotNull(repo.jogoDaCapa(id)) else repo.procurarJogos(nome) }
    var qual by remember(jogos) { mutableIntStateOf(0) }
    val jogo = jogos?.getOrNull(qual)
    val capas by produceState<List<CapaPossivel>?>(null, id, jogos, qual, fontes) { value = null; if (jogos != null) value = repo.capasDe(id, jogo) }
    val escolhida = repo.capaEscolhida(id)
    var vista by remember { mutableStateOf(escolhida) }
    val usar = { url: String? -> repo.escolherCapa(j.fontes.map { it.port.id }, url); nav.voltar() }

    val peca: @Composable (androidx.compose.ui.unit.Dp) -> Unit = { l -> Objeto(p.port, l, destaque = true, previa = vista ?: repo.capaAutomatica(id)) }
    val topo: @Composable () -> Unit = {
        Row(horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            Column(Modifier.weight(1f)) { Texto("Capa", Tipo.titulo); Texto(listOfNotNull(p.titulo, capas?.find { it.url == vista }?.fonte).joinToString(", "), Tipo.corpo, cor = cores.texto2, linhas = 1) }
            if (fontes.first || fontes.second) BotaoTexto("Outro nome", "nome", icone = R.drawable.ph_magnifying_glass) { nav.mostrar(Gaveta.NomeDaCapa(nome ?: p.titulo)) }
        }
        val achados = jogos.orEmpty()
        if (nome != null && achados.size > 1) LazyRow(horizontalArrangement = Arrangement.spacedBy(8.dp), contentPadding = PaddingValues(4.dp, 2.dp)) {
            itemsIndexed(achados) { i, a -> Box(Modifier.height(42.dp).apertavel("jogo-$i", raio = 21.dp, folga = 0.dp, papel = Role.RadioButton, selecionado = i == qual) { qual = i }.relevo(21.dp, if (i == qual) cores.primAlto else cores.planoAlto, if (i == qual) cores.prim else cores.plano, 3.dp).padding(horizontal = 16.dp), contentAlignment = Alignment.Center) { Texto(listOfNotNull(a.nome, a.ano?.toString()).joinToString(", "), Tipo.miudo.copy(fontWeight = Tipo.forte.fontWeight), cor = if (i == qual) cores.naPrim else cores.texto, linhas = 1) } }
        }
    }
    val grade: @Composable (Modifier) -> Unit = { m ->
        // a automática já abre a lista: a mesma imagem não aparece duas vezes
        val auto = repo.capaAutomatica(id)
        val l = capas?.filter { it.url != auto }
        // abre na capa em uso, e não na automática
        val colunas = if (emPe) 3 else 5
        val emUso = l?.indexOfFirst { it.url == escolhida }?.takeIf { it >= 0 }?.plus(1) ?: 0
        val inicio = if (emUso < colunas) 0 else emUso - emUso % colunas
        if (l == null) Box(m.fillMaxWidth(), contentAlignment = Alignment.Center) { Girando() }
        else LazyVerticalGrid(GridCells.Fixed(colunas), m, rememberLazyGridState(inicio), contentPadding = PaddingValues(6.dp, 8.dp, 6.dp, 24.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            item(key = "auto") { Opcao("auto", auto, "Automática", emUso == 0, vista == null, { vista = null }) { if (controle || vista == null) usar(null) else vista = null } }
            itemsIndexed(l, key = { _, c -> c.url }) { i, c -> Opcao("capa-$i", c.miniatura, null, i + 1 == emUso, vista == c.url, { vista = c.url }) { if (controle || vista == c.url) usar(c.url) else vista = c.url } }
            if (!fontes.first) item(key = "conectar") {
                Column(
                    Modifier.fillMaxWidth().aspectRatio(PROPORCAO).apertavel("conectar", raio = 12.dp) { nav.mostrar(Gaveta.SteamGridDB) }.relevo(12.dp, cores.planoAlto, cores.plano, 3.dp).padding(10.dp),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) { Icone(R.drawable.ph_image_duotone, 32.dp, cores.texto2); Texto("Mais capas com o SteamGridDB", Tipo.miudo, cor = cores.texto2, alinhar = androidx.compose.ui.text.style.TextAlign.Center) }
            }
        }
    }
    if (emPe) Column(Modifier.fillMaxSize().padding(18.dp, 18.dp, 18.dp, 12.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
        Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.SpaceBetween) { BotaoIcone(R.drawable.ph_arrow_left, "Voltar", "voltar") { nav.voltar() }; peca(130.dp); Spacer(Modifier.width(52.dp)) }
        topo(); grade(Modifier.weight(1f))
        if (!controle) BotaoTexto("Usar esta capa", "usar", Modifier.fillMaxWidth(), Estilo.PRIMARIO) { usar(vista) }
    } else Column(Modifier.fillMaxSize().padding(MargemLado, 20.dp, MargemLado, 0.dp)) {
        Row(Modifier.weight(1f), horizontalArrangement = Arrangement.spacedBy(30.dp)) {
            Column(Modifier.width(250.dp).fillMaxHeight()) {
                BotaoIcone(R.drawable.ph_arrow_left, "Voltar", "voltar") { nav.voltar() }
                Box(Modifier.weight(1f).fillMaxWidth(), contentAlignment = Alignment.Center) { peca(206.dp) }
                if (!controle) BotaoTexto("Usar esta capa", "usar", Modifier.fillMaxWidth().padding(bottom = 18.dp), Estilo.PRIMARIO) { usar(vista) }
            }
            Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(8.dp)) { topo(); grade(Modifier.weight(1f)) }
        }
        if (controle) Row(Modifier.fillMaxWidth().height(46.dp), verticalAlignment = Alignment.CenterVertically) { Spacer(Modifier.weight(1f)); Dicas(Botao.A to "Usar", Botao.B to "Voltar") }
    }
}

@Composable
private fun Opcao(foco: String, url: String?, nome: String?, atual: Boolean, vista: Boolean, aoFocar: () -> Unit, aoUsar: () -> Unit) {
    val repo = LocalRepositorio.current
    val img by produceState<ImageBitmap?>(null, url) { value = url?.let { repo.imagens.carregar(it, 300) } }
    val forma = RoundedCornerShape(12.dp)
    Box(
        Modifier.fillMaxWidth().aspectRatio(PROPORCAO).apertavel(foco, inicial = atual, raio = 12.dp, rotulo = nome ?: "Capa", papel = Role.RadioButton, selecionado = atual, aoFocar = aoFocar, aoApertar = aoUsar)
            .then(if (vista && !comControle) Modifier.border(3.dp, cores.texto, forma) else Modifier).clip(forma).background(cores.sobe),
    ) {
        img?.let { Image(it, null, Modifier.fillMaxSize(), contentScale = if (it.width > it.height) ContentScale.Fit else ContentScale.Crop, filterQuality = FilterQuality.Medium) }
        if (nome != null) Box(Modifier.align(Alignment.BottomStart).padding(5.dp).clip(RoundedCornerShape(7.dp)).background(Color(0xD9101A1B)).padding(6.dp, 3.dp)) { Texto(nome, Tipo.trilho, cor = Color.White, linhas = 1) }
        if (atual) Box(Modifier.align(Alignment.TopEnd).padding(6.dp).relevo(12.dp, cores.primAlto, cores.prim, 5.dp).padding(4.dp)) { Icone(R.drawable.ph_check, 14.dp, cores.naPrim) }
    }
}
