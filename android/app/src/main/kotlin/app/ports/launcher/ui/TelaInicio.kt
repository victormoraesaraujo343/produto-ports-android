package app.ports.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.ports.core.Estado
import app.ports.core.JogoNaTela
import app.ports.core.Plataformas
import app.ports.core.PortNaTela
import app.ports.core.Titulo
import app.ports.launcher.R

val PortNaTela.titulo: String get() = Titulo.semParenteses(port.titulo)
/** Nulo quando o catálogo não sabe o console: "Outros" não ajuda ninguém. */
val PortNaTela.console: String? get() = port.plataforma.takeIf { it != Plataformas.OUTROS }
/** Console e ano, o que houver: é o ano que separa jogos de mesmo nome. */
val PortNaTela.origem: String? get() = listOfNotNull(console, port.ano?.toString()).joinToString(", ").ifEmpty { null }
val PortNaTela.instalado: Boolean get() = versaoInstalada != null

@Composable
fun TelaInicio(d: Dados) {
    val nav = LocalNav.current
    val temInstalado = d.instalados.isNotEmpty()
    // sem nada instalado, a estante já mostra por onde começar
    val estante = if (temInstalado) d.instalados else d.sugeridos.take(12)
    val destaque = estante.find { it.chave == nav.destaque } ?: estante.firstOrNull()
    val atualizar = d.instalados.map { it.principal }.filter { it.estado == Estado.ATUALIZAR || it.estado == Estado.BAIXANDO }
    if (LocalEmPe.current) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp, 20.dp, 18.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(20.dp)) {
        destaque?.let { Destaque(it, Modifier.fillMaxWidth()) }
        if (atualizar.isNotEmpty()) Atualizacoes(atualizar, Modifier)
        Estante(estante, destaque, temInstalado)
    } else Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = 10.dp, top = 20.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
            Row(Modifier.height(224.dp).padding(end = 26.dp), horizontalArrangement = Arrangement.spacedBy(16.dp)) {
                destaque?.let { Destaque(it, Modifier.weight(1f).fillMaxHeight()) }
                if (atualizar.isNotEmpty()) Atualizacoes(atualizar, Modifier.width(232.dp))
            }
            Estante(estante, destaque, temInstalado)
        }
        Dicas(Botao.Y to "Detalhes", Botao.MENU to "Opções", modifier = Modifier.align(Alignment.BottomEnd).padding(end = 26.dp, bottom = 10.dp))
    }
}

@Composable
private fun Destaque(j: JogoNaTela, modifier: Modifier) {
    val nav = LocalNav.current
    val p = j.principal
    val emPe = LocalEmPe.current
    Row(modifier.painel().padding(16.dp), horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) {
        if (!emPe) Objeto(p.port, 136.dp)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            if (emPe) Row(horizontalArrangement = Arrangement.spacedBy(18.dp), verticalAlignment = Alignment.CenterVertically) { Objeto(p.port, 116.dp); Cabeca(p, Modifier.weight(1f)) } else Cabeca(p)
            Row(Modifier.padding(top = 12.dp), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                if (p.instalado) {
                    AcaoPrincipal(p, "jogar", Modifier.weight(1f, fill = emPe), glifo = glifoNoDestaque())
                    BotaoTexto("Detalhes", "detalhes") { nav.abrir(Tela.DoJogo(j.chave)) }
                    BotaoIcone(R.drawable.ph_dots_three, "Opções", "mais") { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }
                } else BotaoTexto("Detalhes", "detalhes", Modifier.weight(1f, fill = emPe), Estilo.PRIMARIO, tecla = glifoNoDestaque()) { nav.abrir(Tela.DoJogo(j.chave)) }
            }
        }
    }
}

/** O A aparece no botão principal só quando é ele que o A aciona: com o foco nele ou na estante. */
@Composable
private fun glifoNoDestaque(): Botao? = Botao.A.takeIf { LocalNav.current.foco.let { it == null || it == "jogar" || it.startsWith("peca-") } }

@Composable
private fun Cabeca(p: PortNaTela, modifier: Modifier = Modifier) = Column(modifier, verticalArrangement = Arrangement.spacedBy(5.dp)) {
    Texto(p.titulo, Tipo.titulo, linhas = 2)
    p.origem?.let { Texto(it, Tipo.corpo, cor = cores.texto2, linhas = 1) }
    if (!p.instalado) SeloVeredito(p.veredito)
}

@Composable
private fun Atualizacoes(lista: List<PortNaTela>, modifier: Modifier) {
    val acoes = LocalAcoes.current
    Column(modifier, verticalArrangement = Arrangement.spacedBy(4.dp)) {
        Texto("Atualizações", Tipo.secao, Modifier.padding(bottom = 4.dp), cor = cores.texto2)
        lista.take(if (lista.size > 3) 2 else 3).forEach { p ->
            Linha(p.titulo, "at-${p.port.id}", icone = R.drawable.ph_arrows_clockwise_duotone, sub = p.progresso?.let { if (it < 100) "$it%" else "Instalando" } ?: p.port.versaoMaisNova, aoApertar = { if (p.progresso == null) acoes.instalar(p.port.id) })
        }
        if (lista.size > 3) BotaoTexto("Atualizar ${lista.size}", "at-todas", Modifier.fillMaxWidth()) { acoes.atualizarTodos() }
    }
}

@Composable
private fun Estante(lista: List<JogoNaTela>, destaque: JogoNaTela?, instalados: Boolean) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val controle = comControle
    // jogou outro: a ordem muda e a estante volta pro começo, onde ele está agora
    LaunchedEffect(lista.firstOrNull()?.chave) { lista.firstOrNull()?.chave.let { if (nav.primeiraDaEstante != null && it != nav.primeiraDaEstante) nav.lista("estante").requestScrollToItem(0); nav.primeiraDaEstante = it } }
    Column {
        Texto(if (instalados) "Instalados" else "Valem a pena", Tipo.secao, cor = cores.texto2)
        LazyRow(state = nav.lista("estante"), contentPadding = PaddingValues(start = 6.dp, end = 26.dp, top = 10.dp, bottom = 10.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), modifier = Modifier.offset(x = (-6).dp)) {
            items(lista, key = { it.chave }) { j ->
                val p = j.principal
                Box(
                    Modifier.apertavel(
                        "peca-${j.chave}", inicial = j == lista.first(), raio = 16.dp, rotulo = p.titulo, folga = 1.dp,
                        aoFocar = { nav.destaque = j.chave }, aoSegurar = { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) },
                    ) {
                        // no controle a peça já está em destaque, então A joga; no toque, o primeiro toque a destaca
                        if (controle || destaque == j) { if (p.instalado) acoes.jogar(p.port.id) else nav.abrir(Tela.DoJogo(j.chave)) } else nav.destaque = j.chave
                    }.clip(RoundedCornerShape(16.dp)).background(if (j == destaque) cores.plano else Color.Transparent).padding(10.dp, 9.dp),
                ) { Objeto(p.port, 100.dp) }
            }
            item(key = "descobrir") {
                Column(
                    Modifier.size(120.dp, 143.dp).apertavel("peca-descobrir", raio = 16.dp, folga = 1.dp) { nav.ir(Secao.DESCOBRIR) }.clip(RoundedCornerShape(16.dp)).background(cores.plano),
                    verticalArrangement = Arrangement.spacedBy(8.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
                ) { Icone(R.drawable.ph_compass, 30.dp, cores.texto2); Texto("Descobrir", Tipo.miudo, cor = cores.texto2) }
            }
        }
    }
}
