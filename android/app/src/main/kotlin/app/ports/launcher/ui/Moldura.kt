package app.ports.launcher.ui

import androidx.compose.animation.core.Animatable
import androidx.compose.animation.core.CubicBezierEasing
import androidx.compose.animation.core.tween
import androidx.compose.foundation.ExperimentalFoundationApi
import androidx.compose.foundation.background
import androidx.compose.foundation.gestures.LocalBringIntoViewSpec
import androidx.compose.foundation.layout.*
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Brush
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.graphicsLayer
import androidx.compose.ui.platform.LocalDensity
import androidx.compose.ui.unit.Density
import androidx.compose.ui.unit.dp
import app.ports.launcher.R
import app.ports.launcher.dados.EstadoCatalogo

/** O app inteiro: trilho, tela, gaveta e aviso. */
@OptIn(ExperimentalFoundationApi::class)
@Composable
fun Moldura(nav: Navegacao, estado: EstadoCatalogo, d: Dados?, aviso: String?, semAnimacao: Boolean) {
    BoxWithConstraints(Modifier.fillMaxSize().background(cores.fundo)) {
        val emPe = maxHeight > maxWidth
        val base = LocalDensity.current
        // as telas deitadas foram desenhadas pra 500 de altura; o Odin 2 tem 468
        val k = if (emPe) (maxWidth / 412.dp).coerceIn(.9f, 1.15f) else (maxHeight / 500.dp).coerceIn(.86f, 1.6f)
        val densidade = Density(base.density * k, base.fontScale.coerceAtMost(1.15f))
        CompositionLocalProvider(
            LocalDensity provides densidade, LocalEmPe provides emPe, LocalNav provides nav, LocalNavOpcional provides nav,
            LocalBringIntoViewSpec provides remember(densidade) { RolagemComFolga(with(densidade) { 30.dp.toPx() }, with(densidade) { 54.dp.toPx() }) },
        ) {
            val camada = nav.camada(nav.tela)
            CompositionLocalProvider(LocalCamada provides camada, LocalCamadaAtiva provides (nav.gaveta == null)) {
                if (emPe) Column(Modifier.fillMaxSize().safeDrawingPadding()) { Box(Modifier.weight(1f)) { Conteudo(nav, estado, d, semAnimacao) }; FioHorizontal(); Trilho(nav, true) }
                else Row(Modifier.fillMaxSize()) { Trilho(nav, false); Box(Modifier.weight(1f)) { Conteudo(nav, estado, d, semAnimacao) } }
                GuardaDeFoco(camada)
            }
            nav.gaveta?.let { g ->
                val c = nav.camada("gaveta")
                CompositionLocalProvider(LocalCamada provides c) { GavetaAberta(g, d); GuardaDeFoco(c) }
            }
            if (aviso != null) Box(Modifier.fillMaxSize().padding(bottom = if (emPe) 100.dp else 18.dp, start = 18.dp, end = 18.dp), contentAlignment = Alignment.BottomCenter) {
                Row(Modifier.clip(RoundedCornerShape(14.dp)).background(cores.texto).padding(18.dp, 13.dp), horizontalArrangement = Arrangement.spacedBy(10.dp), verticalAlignment = Alignment.CenterVertically) {
                    Icone(R.drawable.ph_warning_circle, 20.dp, cores.fundo); Texto(aviso, Tipo.forte.copy(fontSize = Tipo.corpo.fontSize), cor = cores.fundo)
                }
            }
        }
    }
}

@Composable
private fun Conteudo(nav: Navegacao, estado: EstadoCatalogo, d: Dados?, semAnimacao: Boolean) {
    val t = nav.tela
    val entra = remember(t) { Animatable(if (semAnimacao) 1f else 0f) }
    LaunchedEffect(t) { entra.animateTo(1f, tween(220, easing = CubicBezierEasing(.16f, 1f, .3f, 1f))) }
    Box(Modifier.fillMaxSize().graphicsLayer { translationY = (1 - entra.value) * 10.dp.toPx(); alpha = .5f + .5f * entra.value }) {
        if (t == Tela.DeSecao(Secao.AJUSTES)) return@Box TelaAjustes(d)
        if (d == null) return@Box SemLista(estado)
        androidx.compose.runtime.key(t) {
            when (t) {
                is Tela.DeSecao -> when (t.secao) { Secao.INICIO -> TelaInicio(d); Secao.DESCOBRIR -> TelaDescobrir(d); Secao.BIBLIOTECA -> TelaBiblioteca(d); Secao.AJUSTES -> Unit }
                // o jogo pode sumir da lista (filtro de IA, catálogo novo)
                is Tela.DoJogo -> d.jogo(t.chave)?.let { TelaJogo(it, d) } ?: LaunchedEffect(Unit) { nav.voltar() }
                is Tela.DoApp -> d.apps.find { it.id == t.id }?.let { TelaApp(it, d) } ?: LaunchedEffect(Unit) { nav.voltar() }
                Tela.Busca -> TelaBusca(d)
            }
        }
    }
}

@Composable
private fun SemLista(estado: EstadoCatalogo) {
    val acoes = LocalAcoes.current
    if (estado is EstadoCatalogo.Erro) Vazio(R.drawable.ph_wifi_slash_duotone, estado.mensagem, Modifier.fillMaxSize()) { BotaoTexto("Tentar de novo", "tentar", estilo = Estilo.PRIMARIO, inicial = true) { acoes.recarregar() } }
    else Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { Girando() }
}

@Composable
private fun Trilho(nav: Navegacao, emPe: Boolean) {
    val c = cores
    val itens: @Composable () -> Unit = {
        Secao.entries.forEach { s ->
            val ativa = s == nav.secao
            Column(
                Modifier.size(if (emPe) 84.dp else 70.dp, 60.dp).apertavel("s-${s.name}", raio = 16.dp, folga = 0.dp, papel = androidx.compose.ui.semantics.Role.Tab, selecionado = ativa, lembrar = false) { nav.ir(s) }
                    .clip(RoundedCornerShape(16.dp)).background(if (ativa) c.sobe else Color.Transparent),
                verticalArrangement = Arrangement.spacedBy(3.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally,
            ) { Icone(if (ativa) s.iconeAtivo else s.icone, 25.dp, if (ativa) c.texto else c.texto2); Texto(s.nome, Tipo.trilho, cor = if (ativa) c.texto else c.texto2, linhas = 1) }
        }
    }
    if (emPe) Row(Modifier.fillMaxWidth().height(80.dp), horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally), verticalAlignment = Alignment.CenterVertically) { itens() }
    else Column(Modifier.fillMaxHeight().width(88.dp), verticalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterVertically), horizontalAlignment = Alignment.CenterHorizontally) { Box(Modifier.height(38.dp)) { Glifo(Botao.L, 32.dp, c.texto2) }; itens(); Box(Modifier.height(38.dp).padding(top = 6.dp)) { Glifo(Botao.R, 32.dp, c.texto2) } }
}

/** Dicas por cima de uma lista: o fundo sobe pra elas não brigarem com o conteúdo. */
@Composable
fun BoxScope.RodapeDicas(vararg itens: Pair<Botao, String>) {
    if (!comControle || LocalEmPe.current) return
    Box(Modifier.align(Alignment.BottomCenter).fillMaxWidth().background(Brush.verticalGradient(0f to Color.Transparent, .45f to cores.fundo)).padding(top = 22.dp, end = 26.dp, bottom = 10.dp), contentAlignment = Alignment.CenterEnd) { Dicas(*itens) }
}
