package app.ports.launcher.dados

import android.content.Context
import app.ports.core.Casamento
import app.ports.core.Titulo
import app.ports.core.Validade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Mutex
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withLock
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONArray
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder
import java.time.Instant
import java.time.ZoneOffset
import java.util.concurrent.ConcurrentHashMap

/** Arte oficial do jogo (`artworks`) no 1080p, com a medida original (pra escolher a de paisagem). */
class Arte(val url: String, val largura: Int, val altura: Int)

/**
 * Jogo do IGDB como o app usa: nome e ano, capa, artes oficiais e screenshots.
 * `artesDePaisagem`: só as mais largas que altas, da mais larga pra menor.
 */
class JogoIgdb(val id: Long, val nome: String, val ano: Int?, val plataformas: List<Int>, val capa: String?, val artes: List<Arte>, val telas: List<String>) {
    val artesDePaisagem: List<String> get() = artes.filter { it.largura > it.altura }.sortedByDescending { it.largura }.map { it.url }
}

/**
 * Formato do IGDB: a consulta (Apicalypse), a leitura da resposta e os endereços das imagens.
 * Sem rede e sem estado, pra ser testado na JVM.
 */
internal object IgdbFormato {
    private val idDeImagem = Regex("[A-Za-z0-9_-]+")
    private const val CAMPOS = "name,first_release_date,platforms,cover.image_id,artworks.image_id,artworks.width,artworks.height,screenshots.image_id"

    /** Consulta do jogo pelo nome. Aspas e barras do nome saem escapadas (Apicalypse). */
    fun busca(nome: String): String = "search \"${escapar(nome)}\"; fields $CAMPOS; limit 25;"

    fun escapar(texto: String): String = texto.replace("\\", "\\\\").replace("\"", "\\\"")

    /** Endereço da imagem pelo `image_id`. Id com caractere estranho não vira URL. */
    fun imagem(id: String?, tamanho: String): String? =
        id?.takeIf { idDeImagem.matches(it) }?.let { "https://images.igdb.com/igdb/image/upload/$tamanho/$it.jpg" }

    /** Ano do lançamento (`first_release_date` em segundos desde 1970; antes de 1970 é negativo e é válido). */
    fun ano(o: JSONObject): Int? = if (o.isNull("first_release_date")) null else runCatching {
        Instant.ofEpochSecond(o.optLong("first_release_date")).atZone(ZoneOffset.UTC).year
    }.getOrNull()

    /** Um jogo da resposta. Nulo sem id ou sem nome. Sem capa, sem data ou sem artes é normal. */
    fun jogo(o: JSONObject): JogoIgdb? {
        val id = o.optLong("id", -1L).takeIf { it > 0 } ?: return null
        val nome = o.optTexto("name") ?: return null
        val plataformas = o.optJSONArray("platforms")?.let { a -> (0 until a.length()).mapNotNull { a.optInt(it, -1).takeIf { n -> n > 0 } } }.orEmpty()
        val capa = imagem(o.optJSONObject("cover")?.optTexto("image_id"), "t_cover_big_2x")
        val artes = o.optJSONArray("artworks")?.paraObjetos().orEmpty().mapNotNull { a ->
            imagem(a.optTexto("image_id"), "t_1080p")?.let { Arte(it, a.optInt("width"), a.optInt("height")) }
        }
        val telas = o.optJSONArray("screenshots")?.paraObjetos().orEmpty().mapNotNull { imagem(it.optTexto("image_id"), "t_720p") }
        return JogoIgdb(id, nome, ano(o), plataformas, capa, artes, telas)
    }

    /** A resposta inteira da busca. Não é lista: JSONException. */
    fun lista(corpo: String): List<JogoIgdb> = JSONArray(corpo).paraObjetos().mapNotNull(::jogo)
}

/**
 * IGDB, segunda fonte de capa e de arte oficial (#13, #2). Client ID e Client Secret do
 * aplicativo da Twitch ficam em "ajustes" e nunca vão pra log nem pra URL: o token vem por POST
 * com o corpo em formulário. O cache (igdb-v1.json) guarda o acerto pra sempre e a falta por 7 dias.
 * O IGDB aceita 4 pedidos por segundo e 8 abertos: um pedido a cada 260 ms e no máximo 8 abertos.
 */
class Igdb(contexto: Context) {
    private class ChaveRecusada : Exception()

    private class Resposta(val jogo: JogoIgdb?)

    private val ajustes = contexto.getSharedPreferences("ajustes", Context.MODE_PRIVATE)
    private val arquivo = File(contexto.filesDir, "igdb-v1.json")
    private val abertos = Semaphore(8)
    private val ritmo = Mutex()
    private var proximoEnvio = 0L // guardado por `ritmo`
    private val travas = ConcurrentHashMap<String, Mutex>()
    private val trocaDeToken = Mutex()
    private val lock = Any()
    private val cache: JSONObject by lazy { carregarCache() }

    @Volatile private var token: String? = null
    @Volatile private var tokenAte = 0L
    @Volatile private var chaveRecusada = false

    /** Vira true quando o IGDB recusa as credenciais (token 400/401/403, ou a API 401 depois de renovar). */
    val chaveInvalida = MutableStateFlow(false)

    /** Client ID. Vazio quando não configurado. */
    val id: String get() = ajustes.getString(ID, "").orEmpty()

    private val segredo: String get() = ajustes.getString(SEGREDO, "").orEmpty()

    val configurado: Boolean get() = id.isNotEmpty() && segredo.isNotEmpty()

    /** Grava as credenciais (campo vazio remove). Troca o token e apaga a recusa anterior. */
    fun configurar(id: String, segredo: String) {
        ajustes.edit().apply {
            if (id.isBlank()) remove(ID) else putString(ID, id.trim())
            if (segredo.isBlank()) remove(SEGREDO) else putString(SEGREDO, segredo.trim())
        }.apply()
        token = null
        tokenAte = 0L
        chaveRecusada = false
        chaveInvalida.value = false
    }

    /** O jogo que casa com o título (nome e ano), do cache ou do IGDB. Nulo se não acha, não há chave ou a rede caiu. */
    suspend fun buscar(titulo: String, ano: Int?, ambiguo: Boolean): JogoIgdb? = withContext(Dispatchers.IO) {
        if (!configurado || chaveRecusada || Titulo.limparParaBusca(titulo).isEmpty()) return@withContext null
        val busca = chaveDaBusca(titulo, ano, ambiguo)
        // uma trava por jogo: capa e arte pedidas juntas não consultam duas vezes
        travas.getOrPut(busca) { Mutex() }.withLock {
            doCache(busca)?.let { return@withContext it.jogo }
            try {
                val bruto = melhorBruto(titulo, ano, ambiguo)
                gravar(busca, bruto)
                bruto?.let(IgdbFormato::jogo)
            } catch (_: ChaveRecusada) {
                recusar()
                null
            } catch (_: IOException) {
                // sem rede ou pedido recusado pelo limite: não grava, tenta depois
                null
            } catch (_: JSONException) {
                null
            }
        }
    }

    /** Jogos que batem com o nome, até 25, como vêm do IGDB. Vazio sem chave ou sem rede. */
    suspend fun pesquisar(nome: String): List<JogoIgdb> = withContext(Dispatchers.IO) {
        if (!configurado || chaveRecusada || nome.isBlank()) return@withContext emptyList()
        try {
            pesquisarBruto(nome.trim()).mapNotNull(IgdbFormato::jogo)
        } catch (_: ChaveRecusada) {
            recusar()
            emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: JSONException) {
            emptyList()
        }
    }

    private fun recusar() {
        chaveRecusada = true
        chaveInvalida.value = true
    }

    /** Resposta do cache, ou nulo se é preciso consultar de novo. */
    private fun doCache(busca: String): Resposta? {
        synchronized(lock) {
            val o = cache.optJSONObject(busca) ?: return null
            if (o.optBoolean("achou")) return Resposta(o.optJSONObject("jogo")?.let(IgdbFormato::jogo))
            if (Validade.fresco(o.optLong("buscadoEm"), System.currentTimeMillis(), Validade.SETE_DIAS)) return Resposta(null)
            return null
        }
    }

    /** O item de busca que casa com o título, na mesma regra da capa do SteamGridDB (Casamento.melhorDoAno). */
    private suspend fun melhorBruto(titulo: String, ano: Int?, ambiguo: Boolean): JSONObject? {
        for (consulta in Titulo.consultas(titulo)) {
            val escolhido = Casamento.melhorDoAno(consulta, pesquisarBruto(consulta), ano, ambiguo, { it.optString("name") }, IgdbFormato::ano)
            if (escolhido != null) return escolhido
        }
        return null
    }

    private suspend fun pesquisarBruto(nome: String): List<JSONObject> =
        pedirApi(IgdbFormato.busca(nome)).paraObjetos().filter { it.optLong("id", -1L) > 0 }

    /** Um pedido à API, com o ritmo e o limite de abertos. 401 renova o token uma vez. 429 vira erro sem gravar. */
    private suspend fun pedirApi(corpo: String, renovado: Boolean = false): JSONArray {
        val acesso = tokenDeAcesso(renovar = false)
        esperarVez()
        val r = abertos.withPermit {
            withContext(Dispatchers.IO) {
                Rede.postar(
                    JOGOS, corpo,
                    mapOf("Client-ID" to id, "Authorization" to "Bearer $acesso", "Accept" to "application/json", "Content-Type" to "text/plain"),
                )
            }
        }
        return when (r.codigo) {
            in 200..299 -> try {
                JSONArray(r.corpo)
            } catch (_: JSONException) {
                throw IOException("resposta do IGDB inválida")
            }
            401 -> if (renovado) throw ChaveRecusada() else {
                tokenDeAcesso(renovar = true)
                pedirApi(corpo, renovado = true)
            }
            429 -> throw IOException("IGDB pediu calma (429)")
            else -> throw IOException("IGDB respondeu ${r.codigo}")
        }
    }

    /** Um pedido a cada 260 ms, no máximo: o IGDB responde 429 depois de 4 por segundo. */
    private suspend fun esperarVez() {
        val espera = ritmo.withLock {
            val agora = System.currentTimeMillis()
            val envio = maxOf(agora, proximoEnvio)
            proximoEnvio = envio + INTERVALO_MS
            envio - agora
        }
        if (espera > 0) delay(espera)
    }

    /** Token do client_credentials. Renova um minuto antes de vencer, ou quando `renovar`. Credencial recusada vira ChaveRecusada. */
    private suspend fun tokenDeAcesso(renovar: Boolean): String = trocaDeToken.withLock {
        val atual = token
        if (!renovar && atual != null && System.currentTimeMillis() < tokenAte) return@withLock atual
        val corpo = "client_id=${codificar(id)}&client_secret=${codificar(segredo)}&grant_type=client_credentials"
        val r = Rede.postar(TOKEN, corpo, mapOf("Content-Type" to "application/x-www-form-urlencoded"))
        when (r.codigo) {
            in 200..299 -> {
                val o = try {
                    JSONObject(r.corpo)
                } catch (_: JSONException) {
                    throw IOException("token do IGDB inválido")
                }
                val novo = o.optTexto("access_token") ?: throw IOException("token do IGDB inválido")
                token = novo
                tokenAte = System.currentTimeMillis() + o.optLong("expires_in", 0L) * 1000 - MARGEM_TOKEN_MS
                novo
            }
            400, 401, 403 -> throw ChaveRecusada()
            else -> throw IOException("Twitch respondeu ${r.codigo}")
        }
    }

    private fun gravar(busca: String, bruto: JSONObject?) {
        synchronized(lock) {
            cache.put(
                busca,
                JSONObject()
                    .put("achou", bruto != null)
                    .put("jogo", bruto ?: JSONObject.NULL)
                    .put("buscadoEm", System.currentTimeMillis()),
            )
            arquivo.writeText(cache.toString())
        }
    }

    private fun carregarCache(): JSONObject = try {
        JSONObject(arquivo.readText())
    } catch (_: Exception) {
        JSONObject()
    }

    private fun codificar(texto: String): String = URLEncoder.encode(texto, "UTF-8")

    private companion object {
        const val ID = "igdbId"
        const val SEGREDO = "igdbSegredo"
        const val TOKEN = "https://id.twitch.tv/oauth2/token"
        const val JOGOS = "https://api.igdb.com/v4/games"
        const val INTERVALO_MS = 260L
        const val MARGEM_TOKEN_MS = 60_000L
    }
}
