package app.ports.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ports.core.PastaDoJogo

/** Onde vão os arquivos do jogo, quando o projeto diz (#7). Só aponta: o app não confere nem copia nada. */
@Composable
internal fun CardDosArquivos(pasta: PastaDoJogo, modifier: Modifier, card: Modifier) {
    Column(modifier.then(card).padding(20.dp, 17.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
        Texto("Arquivos do jogo", Tipo.miudoForte, cor = cores.texto2)
        Texto("Armazenamento interno › ${pasta.caminho.replace("/", " › ")}", Tipo.secao, linhas = 2)
    }
}
