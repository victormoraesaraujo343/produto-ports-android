package app.ports.launcher.dados

import android.content.Context
import app.ports.core.Paleta
import app.ports.core.Plataformas
import app.ports.core.Port
import app.ports.core.Titulo
import app.ports.core.Validade
import app.ports.core.Vereditos
import app.ports.launcher.BuildConfig
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException

/**
 * O ports-catalogue online (o mesmo do Hydra), só com as entradas que têm
 * `assets.android`. Cache em `filesDir/catalogo.json`, válido por 6 h.
 */
class CatalogoOnline(private val contexto: Context) {
    class Resultado(val ports: List<Port>, val atualizadoEm: String?)

    private val arquivo = File(contexto.filesDir, "catalogo.json")
    private val prefs = contexto.getSharedPreferences("catalogo", Context.MODE_PRIVATE)

    /** O que já está no aparelho: a cópia salva ou, sem ela, a embutida. Nunca espera a rede. */
    fun local(): Resultado? {
        val textos = sequenceOf<() -> String?>(
            { arquivoDeTeste()?.readText() },
            { arquivo.takeIf { it.exists() }?.readText() },
            { contexto.assets.open("ports-catalogue.json").bufferedReader().use { it.readText() } },
        )
        return textos.firstNotNullOfOrNull { t -> try { t()?.let(::ler) } catch (_: JSONException) { null } catch (_: IOException) { null } }
    }

    /** Busca na rede se a cópia tem mais de 6 h (ou se `forcar`). Nulo se não havia o que trocar. Lança IOException sem rede. */
    fun buscar(forcar: Boolean): Resultado? {
        val agora = System.currentTimeMillis()
        if (arquivoDeTeste() != null) return null
        if (!forcar && arquivo.exists() && Validade.fresco(prefs.getLong(CHAVE_BUSCA, 0L), agora, Validade.SEIS_HORAS)) return null
        val resposta = Rede.texto(URL)
        if (resposta.codigo !in 200..299) throw IOException("HTTP ${resposta.codigo}")
        val resultado = try { ler(resposta.corpo) } catch (e: JSONException) { throw IOException("catálogo quebrado", e) }
        arquivo.writeText(resposta.corpo)
        prefs.edit().putLong(CHAVE_BUSCA, agora).apply()
        return resultado
    }

    /** `ports-catalogue.json` na pasta externa do app, só em build de debug. */
    private fun arquivoDeTeste(): File? =
        if (!BuildConfig.DEBUG) null else contexto.getExternalFilesDir(null)?.resolve("ports-catalogue.json")?.takeIf { it.exists() }

    private fun ler(texto: String): Resultado {
        val raiz = JSONObject(texto)
        val ports = raiz.getJSONArray("ports").paraObjetos().mapNotNull { o ->
            // entrada torta não derruba o catálogo inteiro
            try {
                lerPort(o)
            } catch (_: JSONException) {
                null
            }
        }
        return Resultado(ports, raiz.optTexto("updatedAt"))
    }

    private fun lerPort(o: JSONObject): Port? {
        val android = o.optJSONObject("assets")?.optJSONObject("android") ?: return null
        val id = o.getString("id")
        val titulo = o.getString("title")
        val repo = o.getString("repo")
        val notas = textoIdioma(o.optJSONObject("game")?.optJSONObject("notes"))
            ?: textoIdioma(o.optJSONObject("setupHint"))
        return Port(
            id = id,
            titulo = titulo,
            logo = Titulo.logo(titulo),
            nomePort = repo.substringAfter('/'),
            tipo = "",
            // sem plataforma, `other` ou `unknown` viram Outros (Plataformas.nome)
            plataforma = Plataformas.nome(o.optString("platform")),
            repo = repo,
            descricao = textoIdioma(o.optJSONObject("description")) ?: "",
            arquivoQueServe = notas ?: "",
            tamanho = "",
            versaoMaisNova = null,
            pacote = null,
            cores = Paleta.de(id),
            capaUrl = o.optTexto("coverImageUrl"),
            heroUrl = o.optTexto("heroImageUrl"),
            padraoApk = android.optTexto("pattern"),
            canal = o.optTexto("channel") ?: "latest",
            estrelas = o.optJSONObject("stats")?.takeIf { !it.isNull("stars") }?.optInt("stars"),
            aiFlag = o.optBoolean("aiFlag", false),
            testado = o.optBoolean("tested", false) || o.optString("source") == "curated",
            atualizadoEm = o.optJSONObject("stats")?.optTexto("pushedAt"),
            avaliacao = Vereditos.avaliacao(o.optTexto("status"), o.optTexto("source")),
        )
    }

    /** Texto em pt-BR se houver, senão em inglês. */
    private fun textoIdioma(obj: JSONObject?): String? =
        obj?.optTexto("pt-BR") ?: obj?.optTexto("en")

    private companion object {
        const val URL = "https://raw.githubusercontent.com/victormoraesaraujo343/ports-catalogue/main/ports-catalogue.json"
        const val CHAVE_BUSCA = "buscadoEm"
    }
}
