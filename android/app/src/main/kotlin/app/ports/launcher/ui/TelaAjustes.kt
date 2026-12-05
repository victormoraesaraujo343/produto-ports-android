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
import app.ports.launcher.dados.Orientacao
import app.ports.launcher.dados.Som
import java.time.ZoneId

/** `primeiro`: onde o foco cai ao entrar no grupo. */
class GrupoDeAjustes(val nome: String, val icone: Int, val primeiro: String, val itens: @Composable ColumnScope.() -> Unit)

/** Os mesmos grupos da Lista de jogos, onde os dois têm a mesma coisa. */
@Composable
fun gruposDeAjustes(d: Dados?): List<GrupoDeAjustes> {
    val repo = LocalRepositorio.current
    val nav = LocalNav.current
    val acoes = LocalAcoes.current
    val a = repo.ajustes
    val sons = LocalSons.current
    return listOf(
        GrupoDeAjustes("Aparência e sons", R.drawable.ph_paint_brush, "escuro") {
            Chave("Tema escuro", "escuro", a.escuro, R.drawable.ph_moon) { a.escuro = it }
            Escolha("Orientação") { Segmentos("giro", Orientacao.entries.map { o -> Opcao(o, o.nome) }, a.orientacao, it) { v -> a.orientacao = v } }
            Escolha("Jogos como") { Segmentos("jogos", listOf(Opcao(false, "Peças 3D"), Opcao(true, "Capas")), a.capasSimples, it) { v -> a.capasSimples = v } }
            // trocar já toca uma amostra do conjunto novo
            Escolha("Sons") { Segmentos("sons", ConjuntoDeSons.entries.map { o -> Opcao(o, o.nome) }, a.sons, it) { v -> a.sons = v; sons?.usar(v); sons?.pedir(Som.CONFIRMAR) } }
            Escolha("Botões na tela") { Segmentos("botoes", listOf(Opcao(BotoesNaTela.AUTOMATICO, "Auto"), Opcao(BotoesNaTela.XBOX, "Xbox"), Opcao(BotoesNaTela.PLAYSTATION, "PlayStation"), Opcao(BotoesNaTela.NINTENDO, "Nintendo")), a.botoes, it) { v -> a.botoes = v } }
            Chave("Animação ao jogar", "encaixe", a.encaixe, R.drawable.ph_play) { a.encaixe = it }
            Chave("Modo leve", "leve", a.leve, R.drawable.ph_pulse_duotone) { a.leve = it }
            Chave("Vibrar ao apertar", "vibrar", a.vibrar, R.drawable.ph_vibrate) { a.vibrar = it }
        },
        GrupoDeAjustes("Capas", R.drawable.ph_image, "chave") {
            Linha("SteamGridDB", "chave", icone = R.drawable.ph_images, corIcone = cores.texto2, sub = if (repo.temSteamGridDb) "Conectado" else "Capas, logos e artes da comunidade", aoApertar = { nav.mostrar(Gaveta.SteamGridDB) }) { Ligado(repo.temSteamGridDb) }
            Linha("IGDB", "igdb", icone = R.drawable.ph_images, corIcone = cores.texto2, sub = if (repo.temIgdb) "Conectado" else "Capas e artes oficiais", aoApertar = { nav.mostrar(Gaveta.ChaveIgdb) }) { Ligado(repo.temIgdb) }
            Chave("Imagens das capas", "capas", a.capas, R.drawable.ph_image) { a.capas = it }
            Chave("Arte do jogo no fundo", "fundo", a.fundo, R.drawable.ph_paint_brush) { a.fundo = it }
        },
        GrupoDeAjustes("Recomps", R.drawable.ph_stack, "sozinho") {
            Chave("Atualizar ao abrir o app", "sozinho", a.sozinho, sub = "Só no Wi-Fi") { a.sozinho = it }
            Chave("Mostrar feitas com IA", "ia", a.mostrarIA) { a.mostrarIA = it }
            Linha("Atualizar a lista", "lista", sub = d?.atualizadoEm?.let { Quando.desde(it, System.currentTimeMillis(), ZoneId.systemDefault()) }, aoApertar = { acoes.recarregar() }) { Icone(R.drawable.ph_arrows_clockwise, 20.dp, cores.texto2) }
        },
        GrupoDeAjustes("Sobre", R.drawable.ph_info, "licencas") { Linha("Ver as boas-vindas", "boas-vindas", icone = R.drawable.ph_game_controller_duotone, corIcone = cores.texto2, aoApertar = { nav.mostrar(Gaveta.BoasVindas) }); Linha("Licenças", "licencas", icone = R.drawable.ph_info, corIcone = cores.texto2, aoApertar = { nav.mostrar(Gaveta.Licencas) }) { Texto(BuildConfig.VERSION_NAME, Tipo.corpo, cor = cores.texto2) } },
    )
}

@Composable
private fun Ligado(sim: Boolean) = if (sim) Icone(R.drawable.ph_check_circle_fill, 22.dp, cores.bom) else Icone(R.drawable.ph_caret_right, 18.dp, cores.texto2)

/** Um nome e, embaixo, as opções. */
@Composable
private fun Escolha(nome: String, opcoes: @Composable (Modifier) -> Unit) {
    Texto(nome, Tipo.miudo, Modifier.padding(14.dp, 10.dp, 14.dp, 8.dp), cor = cores.texto2)
    opcoes(Modifier.fillMaxWidth().padding(10.dp, 0.dp, 10.dp, 8.dp))
}

/** Em pé: os grupos um embaixo do outro. Deitado é `AjustesDeitado`. */
@Composable
fun AjustesEmPe(d: Dados?) = Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(18.dp, 14.dp, 18.dp, 40.dp), verticalArrangement = Arrangement.spacedBy(14.dp)) {
    Texto("Ajustes", Tipo.titulo, Modifier.padding(vertical = 8.dp))
    gruposDeAjustes(d).forEach { g -> Column(verticalArrangement = Arrangement.spacedBy(9.dp)) { if (g.nome != "Sobre") Texto(g.nome, Tipo.secao, Modifier.padding(start = 4.dp)); Column(Modifier.fillMaxWidth().relevo().padding(6.dp), content = g.itens) } }
}
