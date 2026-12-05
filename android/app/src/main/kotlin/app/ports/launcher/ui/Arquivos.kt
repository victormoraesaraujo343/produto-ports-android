package app.ports.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import app.ports.core.PortNaTela
import app.ports.launcher.R
import app.ports.launcher.dados.nomeDaPasta
import kotlinx.coroutines.launch

/**
 * Arquivos do jogo (D-034): onde eles ficam. A recomp com pasta fixa usa a dela; as outras ganham uma
 * dentro da pasta Ports, ou a que o jogador apontar. Essa pasta sai junto ao desinstalar, se ele quiser.
 */
@Composable
internal fun CardDosArquivos(p: PortNaTela, modifier: Modifier, card: Modifier) {
    val repo = LocalRepositorio.current
    val acoes = LocalAcoes.current
    val escopo = rememberCoroutineScope()
    val fixa = p.port.pasta
    val associada = repo.associadas[p.port.id]
    val raiz = repo.raiz
    // instalada antes de a Ports existir: ganha a pasta agora
    LaunchedEffect(p.port.id, raiz, p.instalado) { if (p.instalado) repo.criarPastaDoJogo(p.port) }
    val caminho = fixa?.caminho ?: associada
    Column(modifier.then(card).padding(8.dp, 17.dp, 8.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Texto("Arquivos do jogo", Tipo.miudoForte, cor = cores.texto2)
            when {
                caminho != null -> {
                    Texto(onde(caminho), Tipo.secao, linhas = 2)
                    Texto(if (fixa != null) "É a pasta que esta recomp usa." else "Aponte a recomp para esta pasta.", Tipo.corpo, cor = cores.texto2)
                }
                raiz != null -> {
                    Texto(onde("$raiz/${nomeDaPasta(p.titulo)}"), Tipo.secao, linhas = 2)
                    Texto("Criada ao instalar.", Tipo.corpo, cor = cores.texto2)
                }
                else -> Texto("No seletor do Android, crie a pasta Ports e use ela.", Tipo.corpo, cor = cores.texto2)
            }
        }
        if (fixa == null) Column {
            if (raiz == null) Linha("Criar a pasta Ports", "arq-ports", icone = R.drawable.ph_folder, corIcone = cores.texto2, aoApertar = {
                acoes.escolherPasta("Ports") { c -> if (c != null) { repo.usarRaiz(c); escopo.launch { if (p.instalado) repo.criarPastaDoJogo(p.port) } } }
            })
            Linha(if (associada == null) "Escolher a pasta que a recomp usa" else "Trocar a pasta", "arq-escolher", icone = R.drawable.ph_folder_open, corIcone = cores.texto2, aoApertar = {
                acoes.escolherPasta(associada ?: raiz) { c -> if (c != null) repo.associar(p.port.id, c) }
            })
        }
    }
}

private fun onde(caminho: String) = "Armazenamento interno › ${caminho.replace("/", " › ")}"
