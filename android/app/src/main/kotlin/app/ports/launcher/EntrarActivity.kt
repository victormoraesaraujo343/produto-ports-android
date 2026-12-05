package app.ports.launcher

import android.annotation.SuppressLint
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.net.Uri
import android.os.Bundle
import android.view.KeyEvent
import android.view.ViewGroup
import android.webkit.CookieManager
import android.webkit.WebResourceError
import android.webkit.WebResourceRequest
import android.webkit.WebStorage
import android.webkit.WebView
import android.webkit.WebViewClient
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.BackHandler
import androidx.activity.compose.setContent
import androidx.activity.enableEdgeToEdge
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.safeDrawingPadding
import androidx.compose.runtime.CompositionLocalProvider
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.unit.dp
import androidx.compose.ui.viewinterop.AndroidView
import app.ports.core.Artes
import app.ports.launcher.dados.Repositorio
import app.ports.launcher.ui.BotaoIcone
import app.ports.launcher.ui.BotaoTexto
import app.ports.launcher.ui.Claro
import app.ports.launcher.ui.Entrada
import app.ports.launcher.ui.Escuro
import app.ports.launcher.ui.EstadoEntrada
import app.ports.launcher.ui.Girando
import app.ports.launcher.ui.Icone
import app.ports.launcher.ui.LocalCores
import app.ports.launcher.ui.LocalEntrada
import app.ports.launcher.ui.Texto
import app.ports.launcher.ui.Tipo
import app.ports.launcher.ui.Vazio
import app.ports.launcher.ui.cores
import kotlinx.coroutines.delay
import org.json.JSONTokener

/**
 * O site do SteamGridDB, onde a pessoa entra com a conta dela e gera a chave. O app não vê o que se
 * digita: só reconhece a chave quando ela aparece na página. Mesmo desenho da Lista de jogos.
 */
class EntrarActivity : ComponentActivity() {
    private lateinit var web: WebView
    private var carregando by mutableStateOf(true)
    private var erro by mutableStateOf(false)
    private var perdido by mutableStateOf(false)
    private var acabou = false
    private var naChave = true
    private var saiuDoSite = false

    @SuppressLint("SetJavaScriptEnabled")
    override fun onCreate(savedInstanceState: Bundle?) {
        super.onCreate(savedInstanceState)
        val repo = Repositorio.obter(applicationContext)
        requestedOrientation = repo.ajustes.orientacao.doAndroid
        val barra = if (repo.ajustes.escuro) SystemBarStyle.dark(android.graphics.Color.TRANSPARENT) else SystemBarStyle.light(android.graphics.Color.TRANSPARENT, android.graphics.Color.TRANSPARENT)
        enableEdgeToEdge(barra, barra)
        window.isNavigationBarContrastEnforced = false
        web = WebView(this).apply {
            layoutParams = ViewGroup.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT)
            settings.javaScriptEnabled = true
            settings.domStorageEnabled = true
            settings.allowFileAccess = false
            settings.allowContentAccess = false
            webViewClient = Cliente()
        }
        CookieManager.getInstance().setAcceptThirdPartyCookies(web, true) // o login da Steam usa
        limpar { if (!isDestroyed) web.loadUrl(PAGINA) }
        val entrada = EstadoEntrada().apply { atual = Entrada.TOQUE }
        setContent {
            // a chave aparece quando a pessoa a gera, sem carregar outra página: confere de tempo em tempo
            LaunchedEffect(Unit) { while (!acabou) { delay(1200); if (naChave) web.evaluateJavascript(ACHAR_CHAVE) { r -> (runCatching { JSONTokener(r).nextValue() }.getOrNull() as? String)?.let(Artes::chaveEm)?.let(::pronto) } } }
            CompositionLocalProvider(LocalCores provides if (repo.ajustes.escuro) Escuro else Claro, LocalEntrada provides entrada) {
                BackHandler { if (web.canGoBack()) web.goBack() else finish() }
                Column(Modifier.fillMaxSize().background(cores.fundo).safeDrawingPadding()) {
                    Row(Modifier.fillMaxWidth().padding(12.dp, 8.dp), horizontalArrangement = Arrangement.spacedBy(12.dp), verticalAlignment = Alignment.CenterVertically) {
                        Icone(R.drawable.ph_images, 26.dp); Texto("SteamGridDB", Tipo.subtitulo, Modifier.weight(1f)); if (carregando) Girando(22.dp)
                        if (perdido) BotaoTexto("Ir para a chave", "chave") { web.loadUrl(PAGINA) }
                        BotaoIcone(R.drawable.ph_x, "Fechar", "fechar", inicial = true) { finish() }
                    }
                    Box(Modifier.weight(1f).fillMaxWidth()) {
                        AndroidView({ web }, Modifier.fillMaxSize())
                        if (erro) Box(Modifier.fillMaxSize().background(cores.fundo)) { Vazio(R.drawable.ph_wifi_slash_duotone, "A página não abriu", Modifier.fillMaxSize()) { BotaoTexto("Tentar de novo", "tentar") { erro = false; web.reload() } } }
                    }
                }
            }
        }
    }

    private fun limpar(depois: () -> Unit) {
        WebStorage.getInstance().deleteAllData()
        CookieManager.getInstance().removeAllCookies { CookieManager.getInstance().flush(); depois() }
    }

    private fun pronto(chave: String) {
        if (acabou) return
        acabou = true
        Repositorio.obter(applicationContext).conectarSteamGrid(chave)
        finish()
    }

    private inner class Cliente : WebViewClient() {
        /** Um login não leva a nenhum outro app. */
        override fun shouldOverrideUrlLoading(v: WebView, p: WebResourceRequest): Boolean = p.url.scheme !in setOf("https", "http")

        /** O site troca de endereço sem carregar outra página. */
        override fun doUpdateVisitedHistory(v: WebView, url: String, recarregou: Boolean) {
            val u = Uri.parse(url)
            val noSite = u.host.let { it == "steamgriddb.com" || it?.endsWith(".steamgriddb.com") == true }
            naChave = noSite && "/profile/preferences" in url
            if (!noSite) saiuDoSite = true
            perdido = noSite && !naChave && u.path?.startsWith("/login") != true
            // de volta da Steam, o site vai pra própria página inicial; a chave fica em outra
            if (perdido && saiuDoSite) { saiuDoSite = false; v.post { if (!acabou) v.loadUrl(PAGINA) } }
        }
        override fun onPageStarted(v: WebView, url: String, icone: Bitmap?) { carregando = true; erro = false }
        override fun onPageFinished(v: WebView, url: String) { carregando = false }
        override fun onReceivedError(v: WebView, p: WebResourceRequest, e: WebResourceError) { if (p.isForMainFrame && !acabou) erro = true }
    }

    override fun dispatchKeyEvent(e: KeyEvent): Boolean {
        val k = if (e.keyCode == KeyEvent.KEYCODE_BUTTON_B) KeyEvent.KEYCODE_BACK else return super.dispatchKeyEvent(e)
        return super.dispatchKeyEvent(KeyEvent(e.downTime, e.eventTime, e.action, k, e.repeatCount, e.metaState, e.deviceId, e.scanCode, e.flags, e.source))
    }

    override fun onDestroy() {
        super.onDestroy()
        if (::web.isInitialized) { if (isFinishing) limpar {}; (web.parent as? ViewGroup)?.removeView(web); web.destroy() }
    }

    companion object {
        const val PAGINA = "https://www.steamgriddb.com/profile/preferences/api"
        /** Um campo ou texto da página que seja só uma chave. */
        private const val ACHAR_CHAVE = "(function(){var e=document.querySelectorAll('input,textarea,code,pre,span,p,div');for(var i=0;i<e.length;i++){var t=((e[i].value||(e[i].children.length?'':e[i].textContent))||'').trim();if(/^[0-9a-f]{32}$/i.test(t))return t}return ''})()"
        fun abrirSteamGrid(de: Context) = de.startActivity(Intent(de, EntrarActivity::class.java))
    }
}
