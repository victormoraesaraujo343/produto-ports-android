package app.ports.launcher.ui

import androidx.compose.foundation.layout.*
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ports.core.Quando
import app.ports.launcher.BuildConfig
import app.ports.launcher.R
import app.ports.launcher.dados.BotoesNaTela
import java.time.ZoneId

@Composable
fun TelaAjustes(d: Dados?) {
    val repo = LocalRepositorio.current
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val a = repo.ajustes
    val aparencia: @Composable () -> Unit = {
        Grupo("Aparência") {
            Row(Modifier.padding(14.dp, 6.dp, 6.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) { Texto("Tema", Tipo.forte, Modifier.weight(1f)); Segmentos("tema", listOf(Opcao(false, "Claro"), Opcao(true, "Escuro")), a.escuro, Modifier.width(190.dp)) { a.escuro = it } }
            Chave("Capas dos jogos", "capas", a.capas, inicial = true) { a.capas = it }
            Linha("Chave do SteamGridDB", "chave", sub = if (repo.chaveSteamGridDb.isEmpty()) "Capas que faltam" else "Configurada", aoApertar = { nav.mostrar(Gaveta.ChaveCapas) }) { Icone(R.drawable.ph_caret_right, 18.dp, cores.texto2) }
        }
        Grupo("Controle") {
            Column(Modifier.padding(6.dp)) {
                Texto("Botões na tela", Tipo.forte, Modifier.padding(8.dp, 4.dp, 0.dp, 8.dp))
                Segmentos("botoes", listOf(Opcao(BotoesNaTela.AUTOMATICO, "Auto"), Opcao(BotoesNaTela.XBOX, "Xbox"), Opcao(BotoesNaTela.PLAYSTATION, "PlayStation"), Opcao(BotoesNaTela.NINTENDO, "Nintendo")), a.botoes, Modifier.fillMaxWidth()) { a.botoes = it }
            }
            Chave("Vibrar ao apertar", "vibrar", a.vibrar) { a.vibrar = it }
        }
    }
    val recomps: @Composable () -> Unit = {
        Grupo("Recomps") {
            Chave("Atualizar ao abrir o app", "sozinho", a.sozinho, sub = "Só no Wi-Fi") { a.sozinho = it }
            Chave("Mostrar feitas com IA", "ia", a.mostrarIA) { a.mostrarIA = it }
            Linha("Atualizar a lista", "lista", sub = d?.atualizadoEm?.let { Quando.desde(it, System.currentTimeMillis(), ZoneId.systemDefault()) }, aoApertar = { acoes.recarregar() }) { Icone(R.drawable.ph_arrows_clockwise, 20.dp, cores.texto2) }
        }
        Grupo("Ports ${BuildConfig.VERSION_NAME}") {
            Linha("Licenças", "licencas", aoApertar = { nav.mostrar(Gaveta.Licencas) }) { Icone(R.drawable.ph_caret_right, 18.dp, cores.texto2) }
        }
    }
    if (LocalEmPe.current) Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) { Texto("Ajustes", Tipo.titulo); aparencia(); recomps() }
    else Row(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(10.dp, 20.dp, 26.dp, 24.dp), horizontalArrangement = Arrangement.spacedBy(20.dp)) {
        Column(Modifier.weight(1f), verticalArrangement = Arrangement.spacedBy(16.dp)) { Texto("Ajustes", Tipo.titulo); aparencia() }
        Column(Modifier.weight(1f).padding(top = 48.dp), verticalArrangement = Arrangement.spacedBy(16.dp)) { recomps() }
    }
}

@Composable
private fun Grupo(nome: String, conteudo: @Composable ColumnScope.() -> Unit) = Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
    Texto(nome, Tipo.secao, cor = cores.texto2)
    Column(Modifier.fillMaxWidth().painel().padding(6.dp), content = conteudo)
}
