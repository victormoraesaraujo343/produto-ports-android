package app.ports.launcher.dados

import android.content.Context
import app.ports.core.PastaDoJogo
import app.ports.core.Requisitos
import app.ports.core.Validade
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * O `android.json` do robô: pacote, requisitos e release de cada port, e os
 * apps de vários jogos. Vale a cópia mais nova entre a embutida no app, a
 * salva e a da rede; sem rede o app abre do mesmo jeito.
 */
class CatalogoAndroid(private val contexto: Context) {
    class Dados(val ports: Map<String, InfoAndroid>, val apps: List<AppVarios>, val atualizadoEm: String?)

    private val arquivo = File(contexto.filesDir, "android.json")
    private val prefs = contexto.getSharedPreferences("catalogo", Context.MODE_PRIVATE)

    /** Busca na rede se a cópia tem mais de 6 h (ou se `forcar`). Bloqueante. Falha de rede não é erro: fica a cópia. */
    fun buscar(forcar: Boolean) {
        val agora = System.currentTimeMillis()
        if (!forcar && Validade.fresco(prefs.getLong(CHAVE, 0L), agora, Validade.SEIS_HORAS)) return
        try {
            val r = Rede.texto(URL)
            if (r.codigo in 200..299) {
                JSONObject(r.corpo).getJSONObject("ports") // não grava um arquivo que não serve
                arquivo.writeText(r.corpo)
            }
            // 404 também conta: o robô pode ainda não publicar esse arquivo
            prefs.edit().putLong(CHAVE, agora).apply()
        } catch (_: IOException) {
        } catch (_: JSONException) {
        }
    }

    /** A cópia mais nova que já está no aparelho. Bloqueante, sem rede. */
    fun local(): Dados {
        val salvo = arquivo.takeIf { it.exists() }?.let { ler(it.readText()) }
        val embutido = try { ler(contexto.assets.open("android.json").bufferedReader().use { it.readText() }) } catch (_: IOException) { null }
        return listOfNotNull(salvo, embutido).maxByOrNull { it.atualizadoEm.orEmpty() } ?: Dados(emptyMap(), emptyList(), null)
    }

    private fun ler(texto: String): Dados? = try {
        val raiz = JSONObject(texto)
        val ports = raiz.getJSONObject("ports")
        val mapa = HashMap<String, InfoAndroid>(ports.length())
        for (id in ports.keys()) ports.optJSONObject(id)?.let { mapa[id] = info(it) }
        val apps = raiz.optJSONArray("apps")?.paraObjetos().orEmpty().mapNotNull { runCatching { app(it) }.getOrNull() }
        Dados(mapa, apps, raiz.optTexto("updatedAt"))
    } catch (_: JSONException) {
        null
    }

    private fun info(o: JSONObject) = InfoAndroid(
        pacote = o.optTexto("package"),
        requisitos = Requisitos(
            minSdk = o.inteiro("minSdk"),
            abis = o.optJSONArray("abis")?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty(),
            ramGb = o.inteiro("ramGb"),
        ),
        release = o.optJSONObject("release")?.let { r ->
            val url = r.optTexto("url") ?: return@let null
            Release(
                tag = r.optString("tag"), apkUrl = url, tamanhoBytes = r.optLong("size"), publicadoEm = r.optTexto("publishedAt"),
                versao = r.optTexto("versionName"), codigo = if (r.isNull("versionCode")) null else r.optLong("versionCode"),
            )
        },
        capturas = o.enderecos("screenshots"), capa = o.optTexto("cover"), gameplay = o.enderecos("gameplay"),
        ano = o.inteiro("year"), mesmoNome = o.anos("sameName"),
        // corrigidos à mão: há projeto com o nome dele no lugar do nome do jogo
        titulo = o.optTexto("title"), plataforma = o.optTexto("platform").takeIf { o.has("release") && !o.has("games") },
        // o robô só escreve `coverFrom` quando a capa é de outro console (provisória)
        capaProvisoria = o.optTexto("coverFrom") != null,
        pasta = o.optJSONObject("gameFolder")?.let { g -> PastaDoJogo.de(g.optTexto("path"), g.optTexto("saves"), g.textos("needs"), g.optJSONArray("anyOf")?.let { a -> (0 until a.length()).mapNotNull { a.optJSONArray(it)?.let { l -> (0 until l.length()).map { i -> l.optString(i) } } } }.orEmpty(), g.optTexto("preparedBy") == "port") },
    )

    private fun JSONObject.textos(chave: String) = optJSONArray(chave)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty()

    private fun JSONObject.anos(chave: String) = optJSONArray(chave)?.let { a -> (0 until a.length()).map { a.optInt(it) } }.orEmpty().filter { it > 0 }

    private fun JSONObject.enderecos(chave: String) = optJSONArray(chave)?.let { a -> (0 until a.length()).map { a.optString(it) } }.orEmpty().filter { it.startsWith("https://") }

    private fun app(o: JSONObject): AppVarios {
        val abrir = o.optJSONObject("launch")
        return AppVarios(
            id = o.getString("id"), nome = o.getString("name"), repo = o.optTexto("repo"), pagina = o.getString("page"),
            plataforma = o.optString("platform"), info = info(o), classe = abrir?.optTexto("class"), extra = abrir?.optTexto("extra"),
            jogos = o.optJSONArray("games")?.paraObjetos().orEmpty().map { JogoDoApp(it.getString("id"), it.getString("name"), it.optTexto("status"), it.optTexto("cover"), it.inteiro("year"), it.anos("sameName"), it.optTexto("coverFrom") != null) },
        )
    }

    private fun JSONObject.inteiro(chave: String): Int? = if (isNull(chave)) null else optInt(chave).takeIf { it > 0 }

    private companion object {
        const val URL = "https://raw.githubusercontent.com/victormoraesaraujo343/ports-catalogue/main/android.json"
        const val CHAVE = "androidBuscadoEm"
    }
}
