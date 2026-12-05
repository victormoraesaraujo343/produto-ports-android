package app.ports.launcher.ui

import androidx.compose.animation.AnimatedContent
import androidx.compose.animation.core.tween
import androidx.compose.animation.fadeIn
import androidx.compose.animation.fadeOut
import androidx.compose.animation.slideInHorizontally
import androidx.compose.animation.togetherWith
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.detectTapGestures
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.ColumnScope
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.WindowInsets
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.offset
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawing
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.layout.widthIn
import androidx.compose.foundation.layout.windowInsetsPadding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.DisposableEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableIntStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.draw.rotate
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import app.ports.launcher.R

/** Os passos do primeiro uso. O das capas só aparece pra quem ainda não entrou no SteamGridDB. */
private enum class Passo { OLA, PERMISSAO, CAPAS }

/**
 * Primeiro uso (#7): o que o app faz, a permissão de instalar e, se quiser, as capas do SteamGridDB.
 * Mora na camada das gavetas, então o controle e o voltar já funcionam; voltar ou chegar ao fim
 * fecha, e ele não aparece mais.
 */
@Composable
internal fun BoasVindas(d: Dados?, abre: Float) {
    val nav = LocalNav.current
    val repo = LocalRepositorio.current
    val acoes = LocalAcoes.current
    val emPe = LocalEmPe.current
    val passos = remember { buildList { add(Passo.OLA); add(Passo.PERMISSAO); if (!repo.temSteamGridDb) add(Passo.CAPAS) } }
    var i by rememberSaveable { mutableIntStateOf(0) }
    // a permissão e a conta mudam lá fora, no Android e no site: confere de novo a cada volta
    val pode = remember(nav.voltas) { repo.podeInstalar() }
    val conectado = remember(nav.voltas) { repo.temSteamGridDb }
    DisposableEffect(Unit) { onDispose { repo.ajustes.boasVindas = true } }
    val seguir = { if (i < passos.lastIndex) { i++; nav.camada("gaveta").refocar(null) } else nav.voltar() }

    Box(
        Modifier.fillMaxSize().graphicsLayer { alpha = abre.coerceIn(0f, 1f) }.background(cores.fundo.copy(alpha = .97f))
            .pointerInput(Unit) { detectTapGestures { } }.comAnel(LocalAnel.current!!).windowInsetsPadding(WindowInsets.safeDrawing),
    ) {
        val conteudo: @Composable ColumnScope.() -> Unit = {
            AnimatedContent(i, transitionSpec = { (fadeIn(tween(220, 60)) + slideInHorizontally(tween(260)) { it / 14 }) togetherWith fadeOut(tween(100)) }, label = "passo") { n ->
                Column(verticalArrangement = Arrangement.spacedBy(14.dp)) {
                    Contagem(n, passos.size)
                    when (passos[n]) {
                        Passo.OLA -> {
                            Texto("Os seus jogos, nos ports da comunidade", if (emPe) Tipo.titulo else Tipo.enorme)
                            Texto("O Ports instala as versões para Android que a comunidade fez de jogos de console e de PC, e abre o jogo pra você. Hoje são ${d?.jogos?.size ?: "centenas de"} jogos na lista.", Tipo.corpo, cor = cores.texto2)
                            Texto("Ele não vem com jogos: muitos ports pedem os arquivos do seu jogo original.", Tipo.corpo, cor = cores.texto2)
                            Botoes(emPe) { BotaoTexto("Começar", "bv-$n-seguir", Modifier.largura(emPe), Estilo.PRIMARIO, tecla = Botao.A, inicial = true, aoApertar = seguir) }
                        }
                        Passo.PERMISSAO -> {
                            Texto("Permitir instalar os ports", if (emPe) Tipo.titulo else Tipo.enorme)
                            Texto("Os ports não estão na Play Store. O Android precisa da sua permissão pra este app instalar e atualizar cada um.", Tipo.corpo, cor = cores.texto2)
                            if (pode) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icone(R.drawable.ph_check_circle, 20.dp, cores.bom)
                                Texto("Permitido. Na primeira instalação de cada port, o Android ainda confirma com você.", Tipo.miudo, Modifier.weight(1f), cor = cores.texto2)
                            } else Texto("Vai abrir um ajuste do Android. Ligue “Permitir desta fonte” e volte.", Tipo.miudo, cor = cores.texto2)
                            Botoes(emPe) {
                                if (pode) BotaoTexto("Continuar", "bv-$n-ok", Modifier.largura(emPe), Estilo.PRIMARIO, tecla = Botao.A, inicial = true, aoApertar = seguir)
                                else {
                                    BotaoTexto("Abrir o ajuste", "bv-$n-abrir", Modifier.largura(emPe), Estilo.PRIMARIO, tecla = Botao.A, inicial = true) { acoes.pagina(PERMISSAO) }
                                    BotaoTexto("Agora não", "bv-$n-depois", Modifier.largura(emPe), aoApertar = seguir)
                                }
                            }
                        }
                        Passo.CAPAS -> {
                            Texto("Capas pra mais jogos", if (emPe) Tipo.titulo else Tipo.enorme)
                            Texto("A lista já vem com capas. Entrando no SteamGridDB com a sua conta da Steam, o app acha capas e artes pros jogos que ficaram sem. É opcional, e dá pra fazer depois em Ajustes.", Tipo.corpo, cor = cores.texto2)
                            if (conectado) Row(horizontalArrangement = Arrangement.spacedBy(8.dp), verticalAlignment = Alignment.CenterVertically) {
                                Icone(R.drawable.ph_check_circle, 20.dp, cores.bom)
                                Texto("Conectado ao SteamGridDB.", Tipo.miudo, cor = cores.texto2)
                            }
                            Botoes(emPe) {
                                if (conectado) BotaoTexto("Ver os jogos", "bv-$n-fim", Modifier.largura(emPe), Estilo.PRIMARIO, tecla = Botao.A, inicial = true, aoApertar = seguir)
                                else {
                                    BotaoTexto("Entrar no SteamGridDB", "bv-$n-entrar", Modifier.largura(emPe), Estilo.PRIMARIO, tecla = Botao.A, inicial = true) { acoes.entrarNoSteamGrid() }
                                    BotaoTexto("Pular", "bv-$n-pular", Modifier.largura(emPe), aoApertar = seguir)
                                }
                            }
                        }
                    }
                }
            }
        }
        val pecas = d?.sugeridos?.take(3).orEmpty().map { it.principal.port }
        if (emPe) androidx.compose.foundation.layout.BoxWithConstraints(Modifier.fillMaxSize()) {
            // no meio da tela quando cabe; rola quando o texto é grande
            Column(Modifier.verticalScroll(rememberScrollState()).heightIn(min = maxHeight).padding(24.dp), verticalArrangement = Arrangement.spacedBy(28.dp, Alignment.CenterVertically)) {
                Leque(pecas, 104.dp, Modifier.align(Alignment.CenterHorizontally))
                conteudo()
            }
        } else Row(Modifier.fillMaxSize().padding(horizontal = 56.dp), horizontalArrangement = Arrangement.spacedBy(64.dp), verticalAlignment = Alignment.CenterVertically) {
            Leque(pecas, 150.dp, Modifier.weight(.9f))
            Column(Modifier.weight(1.1f).widthIn(max = 560.dp).verticalScroll(rememberScrollState()).padding(vertical = 24.dp)) { conteudo() }
        }
    }
}

/** Três jogos da lista, abertos em leque, pra o primeiro contato já ser com as peças. */
@Composable
private fun Leque(pecas: List<app.ports.core.Port>, largura: Dp, modifier: Modifier = Modifier) = Box(modifier.height(largura * 1.45f), contentAlignment = Alignment.Center) {
    val giros = listOf(-9f, 8f, 0f)
    val lados = listOf(-.8f, .8f, 0f)
    // o do meio fica na frente: desenhado por último
    listOf(1, 2, 0).filter { it < pecas.size }.forEachIndexed { ordem, k ->
        Objeto(pecas[k], largura, Modifier.offset(x = largura * lados[ordem], y = if (ordem < 2) largura * .06f else 0.dp).rotate(giros[ordem]), destaque = ordem == 2)
    }
}

@Composable
private fun Contagem(n: Int, total: Int) = Row(horizontalArrangement = Arrangement.spacedBy(6.dp)) {
    repeat(total) { k -> Box(Modifier.size(if (k == n) 22.dp else 8.dp, 6.dp).clip(RoundedCornerShape(3.dp)).background(if (k <= n) cores.prim else cores.afunda)) }
}

@Composable
private fun Botoes(emPe: Boolean, botoes: @Composable () -> Unit) {
    Spacer(Modifier.height(6.dp))
    if (emPe) Column(verticalArrangement = Arrangement.spacedBy(10.dp)) { botoes() } else Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) { botoes() }
}

private fun Modifier.largura(emPe: Boolean) = if (emPe) fillMaxWidth() else widthIn(min = 200.dp)
