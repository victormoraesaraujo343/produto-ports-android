package app.ports.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Row
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.focus.FocusRequester
import androidx.compose.ui.unit.dp
import app.ports.core.Nivel
import app.ports.core.PortNaTela
import app.ports.launcher.R
import app.ports.launcher.dados.AppNaTela

/** O botão principal de uma recomp: diz exatamente o que vai acontecer ao apertar. */
@Composable
fun AcaoPrincipal(p: PortNaTela, foco: String, modifier: Modifier = Modifier, glifo: Botao? = null, inicial: Boolean = false, app: AppNaTela? = null, acima: FocusRequester? = null) {
    val acoes = LocalAcoes.current
    val id = p.port.id
    val m = p.port.appMulti
    when {
        p.progresso != null -> Row(modifier, horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
            BarraDownload(if (p.progresso!! < 100) "Baixando" else "Instalando", p.progresso!!, Modifier.weight(1f))
            BotaoIcone(R.drawable.ph_x, "Cancelar", foco, inicial = inicial) { acoes.cancelar(id) }
        }
        p.instalado || app?.instalado == true -> BotaoTexto("Jogar", foco, modifier, Estilo.PRIMARIO, R.drawable.ph_play_fill, glifo, inicial, acima) { acoes.jogar(id) }
        // fora do GitHub, ou Android antigo demais: não há o que instalar daqui
        (m != null && app?.instalavel != true) || p.veredito?.nivel == Nivel.NAO_RODA ->
            BotaoTexto("Página do projeto", foco, modifier, Estilo.PRIMARIO, R.drawable.ph_arrow_square_out, glifo, inicial, acima) { acoes.pagina(paginaDe(p)) }
        else -> BotaoTexto(listOfNotNull("Instalar" + (m?.let { " ${it.nome}" } ?: ""), p.port.tamanho.takeIf { it.isNotEmpty() }?.replace('.', ',')).joinToString(", "), foco, modifier, Estilo.PRIMARIO, R.drawable.ph_download_simple, glifo, inicial, acima) { acoes.instalar(id) }
    }
}

fun paginaDe(p: PortNaTela): String = if (p.port.repo.isNotEmpty()) "https://github.com/${p.port.repo}" else p.port.appMulti?.pagina.orEmpty()
