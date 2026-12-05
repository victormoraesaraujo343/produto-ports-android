package app.ports.launcher.ui

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.padding
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.unit.dp
import app.ports.core.Conferencia
import app.ports.core.Conferido
import app.ports.core.PastaDoJogo
import app.ports.core.Tamanhos
import app.ports.launcher.R
import kotlinx.coroutines.launch

/**
 * Arquivos do jogo (#7): onde o port procura o jogo do jogador, o que o projeto diz que vai lá
 * e se já está. Conferir pede ao Android o acesso só àquela pasta; o app nunca baixa jogo.
 */
@Composable
internal fun CardDosArquivos(pasta: PastaDoJogo, modifier: Modifier, card: Modifier) {
    val repo = LocalRepositorio.current
    val acoes = LocalAcoes.current
    val escopo = rememberCoroutineScope()
    val feito = repo.conferencias[pasta.caminho]
    var olhando by remember { mutableStateOf(false) }
    // o jogador escolheu outra pasta, ou ela não existe ainda
    var semPasta by remember(pasta) { mutableStateOf(false) }
    // com o acesso já dado, confere sozinho: o jogador pode ter copiado os arquivos enquanto estava fora
    LaunchedEffect(pasta, LocalNav.current.voltas) { olhando = true; repo.conferirPasta(pasta); olhando = false }
    val conferir: () -> Unit = {
        escopo.launch {
            olhando = true
            if (repo.conferirPasta(pasta) == null) acoes.pedirPasta(pasta) { uri ->
                if (uri == null) semPasta = true else escopo.launch { semPasta = false; olhando = true; repo.conferirPasta(pasta); olhando = false }
            }
            olhando = false
        }
    }
    Column(modifier.then(card).padding(8.dp, 17.dp, 8.dp, 10.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
        Column(Modifier.padding(horizontal = 12.dp), verticalArrangement = Arrangement.spacedBy(5.dp)) {
            Texto("Arquivos do jogo", Tipo.miudoForte, cor = cores.texto2)
            Texto("Armazenamento interno › ${pasta.caminho.replace("/", " › ")}", Tipo.secao, linhas = 2)
            Texto(
                if (pasta.doPort) "O próprio port monta essa pasta a partir do arquivo do jogo que você escolher nele."
                else "O port usa os arquivos do seu jogo original, copiados pra essa pasta. O app não baixa nem distribui jogos.",
                Tipo.corpo, cor = cores.texto2,
            )
            pedido(pasta)?.takeIf { feito == null || feito.conferido == Conferido.Vazia }?.let { Texto(it, Tipo.corpo, cor = cores.texto2) }
            situacao(pasta, feito, semPasta)?.let { (icone, cor, texto) ->
                Row(Modifier.padding(top = 4.dp), horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.Top) { Icone(icone, 20.dp, cor, Modifier.padding(top = 1.dp)); Texto(texto, Tipo.corpo, Modifier.weight(1f), cor = cor) }
            }
        }
        Linha(if (feito == null) "Conferir a pasta" else "Conferir de novo", "arquivos", icone = R.drawable.ph_folder_open, corIcone = cores.texto2, aoApertar = { if (!olhando) conferir() }) { if (olhando) Girando(18.dp) }
    }
}

/** O que o projeto pede, em português: "Precisa de Speed.exe, GLOBAL/ e um destes: um arquivo .iso, ou default.xbe com NFS/." */
private fun pedido(p: PastaDoJogo): String? {
    val todos = p.precisa.map(Conferencia::nome)
    val alternativas = p.algumDe.map { l -> l.map(Conferencia::nome).let { n -> if (n.size == 1) n[0] else n.dropLast(1).joinToString(", ") + " com " + n.last() } }
    val partes = listOfNotNull(e(todos).takeIf { todos.isNotEmpty() }, alternativas.takeIf { it.isNotEmpty() }?.let { a -> if (a.size == 1) a[0] else (if (todos.isEmpty()) "" else "um destes: ") + a.joinToString(", ou ") })
    if (partes.isEmpty()) return null
    return "Precisa de " + partes.joinToString(" e ") + "."
}

private fun e(l: List<String>) = if (l.size <= 1) l.joinToString() else l.dropLast(1).joinToString(", ") + " e " + l.last()

@Composable
private fun situacao(p: PastaDoJogo, feito: app.ports.launcher.dados.PastaConferida?, semPasta: Boolean): Triple<Int, Color, String>? {
    val tam = feito?.bytes?.takeIf { it > 0 }?.let { " (" + Tamanhos.formatar(it).replace('.', ',') + ")" }.orEmpty()
    val falta = if (p.doPort) "Abra o jogo e siga os passos dele." else "Copie os arquivos do seu jogo pra ela."
    return when (val c = feito?.conferido) {
        null -> if (semPasta) Triple(R.drawable.ph_warning_circle, cores.meio, "Não deu pra abrir a pasta ${p.caminho}. Se ela ainda não existe, abra o jogo uma vez ou crie no seletor, com esse nome.") else null
        Conferido.Pronto -> Triple(R.drawable.ph_check_circle_fill, cores.bom, "Tudo certo: os arquivos estão lá$tam.")
        Conferido.Vazia -> Triple(R.drawable.ph_warning_circle, cores.meio, "A pasta está vazia. $falta")
        Conferido.TemArquivos -> Triple(R.drawable.ph_check_circle, cores.texto2, "A pasta tem arquivos$tam. O projeto não diz quais conferir.")
        is Conferido.Falta -> {
            val partes = listOfNotNull(c.faltam.takeIf { it.isNotEmpty() }?.let { e(it.map(Conferencia::nome)) }, c.umDe.takeIf { it.isNotEmpty() }?.let { "um destes: " + it.joinToString(", ou ") { l -> l.joinToString(" com ", transform = Conferencia::nome) } })
            Triple(R.drawable.ph_warning_circle, cores.meio, "Falta " + partes.joinToString(" e ") + ". " + falta)
        }
    }
}
