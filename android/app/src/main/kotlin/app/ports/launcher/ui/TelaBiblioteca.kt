package app.ports.launcher.ui

import androidx.compose.foundation.background
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.unit.dp
import app.ports.core.Estado
import app.ports.core.JogoNaTela
import app.ports.core.PortNaTela
import app.ports.core.Tamanhos
import app.ports.launcher.R
import app.ports.launcher.dados.AppNaTela

/** Uma linha da Biblioteca por APK instalado: é o que se atualiza e se desinstala. */
@Composable
fun TelaBiblioteca(d: Dados) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val repo = LocalRepositorio.current
    val emPe = LocalEmPe.current
    val recomps = d.instalados.flatMap { j -> j.fontes.filter { it.instalado }.map { j to it } }
    val apps = d.apps.filter { it.instalado }
    if (recomps.isEmpty() && apps.isEmpty()) return Vazio(R.drawable.ph_package_duotone, "Nada instalado", Modifier.fillMaxSize()) { BotaoTexto("Descobrir", "descobrir", estilo = Estilo.PRIMARIO, inicial = true) { nav.ir(Secao.DESCOBRIR) } }
    val n = recomps.map { it.second }.filter { it.port.appMulti == null && it.estado == Estado.ATUALIZAR }.size + apps.count { it.atualizar }
    Box(Modifier.fillMaxSize()) {
        Column(Modifier.fillMaxSize().padding(start = if (emPe) 18.dp else 10.dp, top = 20.dp)) {
            Row(Modifier.heightIn(min = 52.dp).padding(end = if (emPe) 18.dp else 26.dp), verticalAlignment = Alignment.CenterVertically) {
                Column(Modifier.weight(1f)) { Texto("Biblioteca", Tipo.titulo); Texto("${Tamanhos.formatar(repo.livre()).replace('.', ',')} livres", Tipo.miudo, cor = cores.texto2) }
                if (n > 0) BotaoTexto(if (n == 1) "Atualizar 1" else "Atualizar $n", "todas", estilo = Estilo.PRIMARIO, icone = R.drawable.ph_arrows_clockwise) { acoes.atualizarTodos() }
            }
            LazyColumn(state = nav.lista("biblioteca"), contentPadding = PaddingValues(0.dp, 12.dp, if (emPe) 18.dp else 26.dp, 60.dp)) {
                items(recomps, key = { it.second.port.id }) { (j, p) -> LinhaRecomp(j, p, p == recomps.first().second); FioHorizontal() }
                items(apps, key = { "app-${it.id}" }) { a -> LinhaApp(a, recomps.isEmpty() && a == apps.first()); FioHorizontal() }
            }
        }
        RodapeDicas(Botao.A to "Detalhes", Botao.MENU to "Opções")
    }
}

@Composable
private fun LinhaRecomp(j: JogoNaTela, p: PortNaTela, inicial: Boolean) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val opcoes = { nav.mostrar(Gaveta.Opcoes(j.chave, p.port.id)) }
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(
            Modifier.weight(1f).apertavel("b-${p.port.id}", inicial, folga = 0.dp, aoSegurar = opcoes) { nav.escolhas[j.chave] = p.port.id; nav.abrir(Tela.DoJogo(j.chave)) }.padding(8.dp, 4.dp),
            horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically,
        ) {
            Objeto(p.port, 46.dp)
            Column(Modifier.weight(1f)) { Texto(p.titulo, Tipo.forte, linhas = 1); Texto(p.port.appMulti?.nome ?: p.port.nomePort, Tipo.miudo, cor = cores.texto2, linhas = 1) }
            // num app de vários jogos o tamanho é do app, que tem a própria linha
            if (p.port.appMulti == null && !LocalEmPe.current) Texto(p.port.tamanho.replace('.', ','), Tipo.corpo, cor = cores.texto2)
        }
        if (p.port.appMulti == null) when {
            p.progresso != null -> Texto(if (p.progresso!! < 100) "${p.progresso}%" else "Instalando", Tipo.corpo, Modifier.width(104.dp), cor = cores.texto2)
            p.estado == Estado.ATUALIZAR -> BotaoTexto("Atualizar", "u-${p.port.id}", reserva = "b-${p.port.id}") { acoes.instalar(p.port.id) }
        }
        BotaoIcone(R.drawable.ph_dots_three, "Opções de ${p.titulo}", "m-${p.port.id}") { opcoes() }
    }
}

@Composable
private fun LinhaApp(a: AppNaTela, inicial: Boolean) {
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    Row(Modifier.padding(vertical = 6.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
        Row(Modifier.weight(1f).apertavel("b-${a.id}", inicial, folga = 0.dp) { nav.abrir(Tela.DoApp(a.id)) }.padding(8.dp, 4.dp), horizontalArrangement = Arrangement.spacedBy(14.dp), verticalAlignment = Alignment.CenterVertically) {
            Box(Modifier.size(46.dp, 57.dp).clip(RoundedCornerShape(12.dp)).background(cores.sobe), contentAlignment = Alignment.Center) { Icone(R.drawable.ph_stack_duotone, 28.dp) }
            Column(Modifier.weight(1f)) { Texto(a.nome, Tipo.forte, linhas = 1); Texto("App de vários jogos", Tipo.miudo, cor = cores.texto2, linhas = 1) }
            Texto(a.tamanho.replace('.', ','), Tipo.corpo, cor = cores.texto2)
        }
        if (a.progresso != null) Texto("${a.progresso}%", Tipo.corpo, cor = cores.texto2) else if (a.atualizar) BotaoTexto("Atualizar", "u-${a.id}", reserva = "b-${a.id}") { acoes.instalarApp(a) }
        BotaoIcone(R.drawable.ph_trash, "Desinstalar ${a.nome}", "x-${a.id}") { acoes.removerApp(a.id) }
    }
}
