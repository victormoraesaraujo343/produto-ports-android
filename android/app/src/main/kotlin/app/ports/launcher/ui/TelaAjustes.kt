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
import app.ports.launcher.dados.ConjuntoDeSons
import app.ports.launcher.dados.Som
import java.time.ZoneId

class GrupoDeAjustes(val nome: String, val icone: Int, val itens: List<@Composable () -> Unit>)

@Composable
fun gruposDeAjustes(d: Dados?): List<GrupoDeAjustes> {
    val repo = LocalRepositorio.current
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val a = repo.ajustes
    val sons = LocalSons.current
    return listOf(
        GrupoDeAjustes("Aparência", R.drawable.ph_image_duotone, listOf(
            { Row(Modifier.padding(14.dp, 6.dp, 8.dp, 6.dp), verticalAlignment = Alignment.CenterVertically) { Texto("Tema", Tipo.forte, Modifier.weight(1f)); Segmentos("tema", listOf(Opcao(false, "Claro"), Opcao(true, "Escuro")), a.escuro, Modifier.width(200.dp)) { a.escuro = it } } },
            { Chave("Capas dos jogos", "capas", a.capas) { a.capas = it } },
            { Chave("Animação ao jogar", "encaixe", a.encaixe) { a.encaixe = it } },
            { Linha("Chave do SteamGridDB", "chave", sub = if (repo.chaveSteamGridDb.isEmpty()) "Capas que faltam" else "Configurada", aoApertar = { nav.mostrar(Gaveta.ChaveCapas) }) { Icone(R.drawable.ph_caret_right, 18.dp, cores.texto2) } },
        )),
        // trocar já toca uma amostra do conjunto novo
        GrupoDeAjustes("Sons", R.drawable.ph_speaker_high_duotone, listOf(
            { Box(Modifier.padding(8.dp, 8.dp)) { Segmentos("sons", ConjuntoDeSons.entries.map { Opcao(it, it.nome) }, a.sons, Modifier.fillMaxWidth()) { a.sons = it; sons?.usar(it); sons?.pedir(Som.CONFIRMAR) } } },
        )),
        GrupoDeAjustes("Controle", R.drawable.ph_game_controller_duotone, listOf(
            { Column(Modifier.padding(8.dp, 4.dp)) { Texto("Botões na tela", Tipo.forte, Modifier.padding(6.dp, 4.dp, 0.dp, 9.dp)); Segmentos("botoes", listOf(Opcao(BotoesNaTela.AUTOMATICO, "Auto"), Opcao(BotoesNaTela.XBOX, "Xbox"), Opcao(BotoesNaTela.PLAYSTATION, "PlayStation"), Opcao(BotoesNaTela.NINTENDO, "Nintendo")), a.botoes, Modifier.fillMaxWidth()) { a.botoes = it } } },
            { Chave("Vibrar ao apertar", "vibrar", a.vibrar) { a.vibrar = it } },
        )),
        GrupoDeAjustes("Recomps", R.drawable.ph_stack_duotone, listOf(
            { Chave("Atualizar ao abrir o app", "sozinho", a.sozinho, sub = "Só no Wi-Fi") { a.sozinho = it } },
            { Chave("Mostrar feitas com IA", "ia", a.mostrarIA) { a.mostrarIA = it } },
            { Linha("Atualizar a lista", "lista", sub = d?.atualizadoEm?.let { Quando.desde(it, System.currentTimeMillis(), ZoneId.systemDefault()) }, aoApertar = { acoes.recarregar() }) { Icone(R.drawable.ph_arrows_clockwise, 20.dp, cores.texto2) } },
        )),
        GrupoDeAjustes("Sobre", R.drawable.ph_info, listOf(
            { Linha("Licenças", "licencas", sub = "Ports ${BuildConfig.VERSION_NAME}", aoApertar = { nav.mostrar(Gaveta.Licencas) }) { Icone(R.drawable.ph_caret_right, 18.dp, cores.texto2) } },
        )),
    )
}

/** Em pé: os grupos um embaixo do outro. Deitado é `AjustesDeitado`. */
@Composable
fun AjustesEmPe(d: Dados?) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp, 20.dp), verticalArrangement = Arrangement.spacedBy(18.dp)) {
    Texto("Ajustes", Tipo.titulo)
    gruposDeAjustes(d).forEach { g -> Column(verticalArrangement = Arrangement.spacedBy(8.dp)) { Texto(g.nome, Tipo.secao, cor = cores.texto2); Column(Modifier.fillMaxWidth().painel().padding(6.dp)) { g.itens.forEach { it() } } } }
}
