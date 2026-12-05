package app.ports.launcher.ui

import android.net.Uri
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateMapOf
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.unit.dp
import app.ports.core.PastaDoJogo
import app.ports.core.Progresso
import app.ports.core.Tamanhos
import app.ports.launcher.R

/* DESINSTALAR (#10) — o jogador vê o que sai, com tamanho, e escolhe. O recomp vem marcado; os arquivos
   do jogo, não. Uma pasta só aparece quando o projeto diz qual é, e só é apagada depois que o jogador a
   confirma na tela do Android. */

private fun tam(bytes: Long) = Tamanhos.formatar(bytes).replace('.', ',')

private enum class Fica(val titulo: String) { FICA("O progresso fica"), NAO_SE_SABE("O progresso pode sair junto"), SAI("O progresso sai junto") }

@Composable
fun ColumnScope.Desinstalar(g: Gaveta.Desinstalar, d: Dados?) {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    val acoes = LocalAcoes.current
    val j = d?.jogo(g.chave)
    val instaladas = j?.fontes.orEmpty().filter { it.instalado && it.port.appMulti == null }
    if (j == null || instaladas.isEmpty()) { LaunchedEffect(Unit) { nav.voltar() }; return }
    val saem = remember { mutableStateMapOf(g.id to true) }
    val pastas = instaladas.mapNotNull { repo.pastaDe(it.port) }.distinctBy { it.caminho.lowercase() }
    val apagar = remember { mutableStateMapOf<String, Boolean>() }
    // o acesso que o jogador já deu numa outra vez, e o tamanho de cada pasta
    val acessos = remember { mutableStateMapOf<String, Uri>() }
    val tamanhos = remember { mutableStateMapOf<String, Long>() }
    LaunchedEffect(Unit) { pastas.forEach { p -> repo.pastas.acesso(p)?.let { acessos[p.caminho] = it } } }
    pastas.forEach { p -> acessos[p.caminho]?.let { u -> LaunchedEffect(u) { repo.pastas.tamanho(u)?.let { tamanhos[p.caminho] = it } } } }

    val recomps = instaladas.filter { saem[it.port.id] == true }
    val escolhidas = pastas.filter { apagar[it.caminho] == true && acessos[it.caminho] != null }
    val total = recomps.sumOf { repo.bytesDe(it.port.id) } + escolhidas.sumOf { tamanhos[it.caminho] ?: 0L }

    Cabecalho("Desinstalar", j.principal.titulo)
    Column(Modifier.weight(1f, fill = !LocalEmPe.current).verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        instaladas.forEach { f ->
            Sai(f.port.nomePort, "A recomp e o que ela guardou no espaço dela", tam(repo.bytesDe(f.port.id)), "ds-${f.port.id}", saem[f.port.id] == true, inicial = f.port.id == g.id) { saem[f.port.id] = saem[f.port.id] != true }
        }
        pastas.forEach { p ->
            val uri = acessos[p.caminho]
            val outro = d.jogos.filter { it.chave != g.chave }.flatMap { it.fontes }.firstOrNull { it.instalado && repo.pastaDe(it.port)?.caminho.equals(p.caminho, ignoreCase = true) }
            val sub = "Pasta ${p.caminho.replace("/", " › ")}" + when { outro != null -> ". ${outro.titulo} também usa"; uri == null -> ". O Android pede para você confirmar"; else -> "" }
            Sai("Arquivos do jogo", sub, if (uri != null) tamanhos[p.caminho]?.let(::tam) ?: "Somando" else "", "dp-${p.caminho}", apagar[p.caminho] == true) {
                if (uri != null) apagar[p.caminho] = apagar[p.caminho] != true
                else acoes.pedirPasta(p) { u -> if (u != null) { acessos[p.caminho] = u; apagar[p.caminho] = true } }
            }
        }
        if (pastas.isEmpty()) Texto("Os arquivos do jogo ficam: nenhuma pasta foi associada a ${if (instaladas.size == 1) "esta recomp" else "estas recomps"}.", Tipo.miudo, Modifier.padding(horizontal = 10.dp, vertical = 2.dp), cor = cores.texto2)
        progresso(instaladas.map { repo.pastaDe(it.port) }.zip(instaladas.map { it.port.id }), saem, escolhidas)?.let { (fica, texto) -> OProgresso(fica, texto) }
    }
    Column(Modifier.padding(4.dp, 10.dp, 4.dp, 2.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        val algo = recomps.isNotEmpty() || escolhidas.isNotEmpty()
        BotaoTexto(
            when { !algo -> "Escolha o que sai"; recomps.isEmpty() -> "Apagar e liberar ${tam(total)}"; else -> "Desinstalar e liberar ${tam(total)}" },
            "ds-sim", Modifier.fillMaxWidth(), Estilo.PERIGO, R.drawable.ph_trash, ligado = algo, reserva = "ds-nao",
        ) { nav.voltar(); repo.desinstalar(recomps.map { it.port.id }, escolhidas.map { acessos.getValue(it.caminho) to it }) }
        BotaoTexto("Manter tudo", "ds-nao", Modifier.fillMaxWidth()) { nav.voltar() }
    }
}

/** O pior caso entre o que vai sair: é ele que o jogador precisa saber. Nulo quando nada sai. */
private fun progresso(instaladas: List<Pair<PastaDoJogo?, String>>, saem: Map<String, Boolean>, escolhidas: List<PastaDoJogo>): Pair<Fica, String>? = instaladas.mapNotNull { (pasta, id) ->
    val recomp = saem[id] == true; val arquivos = pasta != null && escolhidas.any { it.caminho == pasta.caminho }
    if (!recomp && !arquivos) return@mapNotNull null
    when (pasta?.progresso) {
        Progresso.NO_PORT -> if (recomp) Fica.SAI to "Este port guarda no espaço dele. Para manter, faça uma cópia antes." else Fica.FICA to "Está dentro do port, que continua instalado."
        Progresso.NA_PASTA -> if (arquivos) Fica.SAI to "Está dentro da pasta do jogo. Para manter, faça uma cópia antes." else Fica.FICA to "Está na pasta do jogo, que continua no aparelho."
        Progresso.EM_OUTRO_LUGAR -> Fica.FICA to "Está em outra pasta, em que o app não mexe."
        null -> Fica.NAO_SE_SABE to "Este port não diz onde guarda. Na dúvida, faça uma cópia antes."
    }
}.maxByOrNull { it.first }

@Composable
private fun OProgresso(fica: Fica, texto: String) {
    val cor = if (fica == Fica.FICA) cores.bom else cores.meio
    Row(Modifier.fillMaxWidth().cavado(16.dp).padding(14.dp, 12.dp), horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        Icone(if (fica == Fica.FICA) R.drawable.ph_check_circle else R.drawable.ph_warning_circle_fill, 22.dp, cor)
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { Texto(fica.titulo, Tipo.forte); Texto(texto, Tipo.miudo, cor = cores.texto2) }
    }
}

/** Um item que pode sair, com caixa e tamanho. */
@Composable
private fun Sai(nome: String, sub: String, fim: String, foco: String, marcado: Boolean, inicial: Boolean = false, aoApertar: () -> Unit) = Row(
    Modifier.fillMaxWidth().heightIn(min = 68.dp).apertavel(foco, inicial, raio = 16.dp, folga = 0.dp, papel = Role.Checkbox, selecionado = marcado, aoApertar = aoApertar)
        .then(if (marcado) Modifier.relevo(16.dp, cores.sobeAlto, cores.sobe, 4.dp) else Modifier.cavado(16.dp)).padding(14.dp, 11.dp),
    horizontalArrangement = Arrangement.spacedBy(13.dp), verticalAlignment = Alignment.CenterVertically,
) {
    Icone(if (marcado) R.drawable.ph_check_square_fill else R.drawable.ph_square, 25.dp, if (marcado) cores.bom else cores.texto2)
    Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(2.dp)) { Texto(nome, Tipo.forte, linhas = 2); Texto(sub, Tipo.miudo, cor = cores.texto2, linhas = 3) }
    if (fim.isNotEmpty()) Texto(fim, Tipo.corpo.copy(fontWeight = Tipo.forte.fontWeight), linhas = 1)
}

/** Um app de vários jogos sai inteiro: os jogos dele não são instalados um a um. */
@Composable
fun ColumnScope.DesinstalarApp(g: Gaveta.DesinstalarApp, d: Dados?) {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    val a = d?.apps?.find { it.id == g.id }
    if (a == null || !a.instalado) { LaunchedEffect(Unit) { nav.voltar() }; return }
    Cabecalho("Desinstalar", a.nome)
    Column(Modifier.weight(1f, fill = !LocalEmPe.current).verticalScroll(rememberScrollState()).padding(4.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        Texto("Os ${a.jogos.size} jogos dele deixam de abrir. Os arquivos dos jogos ficam: este app não diz em que pasta estão.", Tipo.corpo, Modifier.padding(horizontal = 6.dp))
        OProgresso(Fica.NAO_SE_SABE, "Este app não diz onde guarda. Na dúvida, faça uma cópia antes.")
    }
    Column(Modifier.padding(4.dp, 10.dp, 4.dp, 2.dp), verticalArrangement = Arrangement.spacedBy(9.dp)) {
        BotaoTexto("Desinstalar e liberar ${tam(repo.bytesDoApp(a.id))}", "ds-sim", Modifier.fillMaxWidth(), Estilo.PERIGO, R.drawable.ph_trash) { nav.voltar(); repo.desinstalarApp(a.id) }
        BotaoTexto("Manter", "ds-nao", Modifier.fillMaxWidth(), inicial = true) { nav.voltar() }
    }
}
