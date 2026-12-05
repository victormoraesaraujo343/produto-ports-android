package app.ports.launcher.dados

import android.content.Context
import app.ports.core.Artes
import app.ports.core.Casamento
import app.ports.core.Titulo
import app.ports.core.Validade
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.sync.Semaphore
import kotlinx.coroutines.sync.withPermit
import kotlinx.coroutines.withContext
import org.json.JSONException
import org.json.JSONObject
import java.io.File
import java.io.IOException
import java.net.URLEncoder

/**
 * Chave do cache de capas (SteamGridDB) e do IGDB: nome limpo mais o ano; sem ano, "?" quando é
 * ambíguo; senão só o nome. 2005 e 2012 guardam jogos diferentes.
 */
internal fun chaveDaBusca(titulo: String, ano: Int?, ambiguo: Boolean): String {
    val limpo = Titulo.limparParaBusca(titulo)
    return if (ano != null) "$limpo|$ano" else if (ambiguo) "$limpo|?" else limpo
}

/**
 * Capa do jogo no SteamGridDB (mesma lógica do fork do Hydra, com
 * escolha por nome e por nota). Sem chave, nada é buscado. Acertos ficam pra
 * sempre; faltas, 7 dias. Sem jogo parecido, não entra capa nenhuma.
 */
class Capas(contexto: Context, private val cofre: Cofre) {
    private class ChaveRecusada : Exception()

    /** Jogo achado: o id no SteamGridDB e a melhor capa (a de maior nota), se houver. */
    class Achado(val id: Int, val capa: String?)

    /** Resultado da busca livre: id, nome e ano do SteamGridDB. */
    class Candidato(val id: Int, val nome: String, val ano: Int?)

    private class Resposta(val achado: Achado?)

    // v4: o cache guarda o id, pra montar a lista de capas sem buscar de novo
    private val arquivo = File(contexto.filesDir, "capas-v4.json")
    private val limite = Semaphore(3)
    private val lock = Any()
    private val cache: JSONObject by lazy { carregar(arquivo) }
    private val arquivoDasArtes = File(contexto.filesDir, "artes-v1.json")
    private val artesGuardadas: JSONObject by lazy { carregar(arquivoDasArtes) }

    init {
        File(contexto.filesDir, "capas.json").delete(); File(contexto.filesDir, "capas-v2.json").delete(); File(contexto.filesDir, "capas-v3.json").delete()
    }

    @Volatile private var chaveRecusada = false

    /** Vira true quando o SteamGridDB recusa a chave (401/403). */
    val chaveInvalida = MutableStateFlow(false)

    var chave: String
        get() = cofre.ler(Cofre.STEAMGRID)
        set(valor) {
            cofre.guardar(Cofre.STEAMGRID, valor)
            chaveRecusada = false
            chaveInvalida.value = false
        }

    /** Pergunta ao site se a chave vale, sem trocar a que está em uso. */
    suspend fun vale(chave: String): Boolean = withContext(Dispatchers.IO) { try { pedir("search/autocomplete/Portal", chave); true } catch (_: ChaveRecusada) { false } }

    /** O jogo que casa com o título (id e capa), ou nulo se não acha, não há chave ou a rede caiu. */
    suspend fun buscar(titulo: String, ano: Int?, ambiguo: Boolean): Achado? = withContext(Dispatchers.IO) {
        val key = chave.trim()
        val limpo = Titulo.limparParaBusca(titulo)
        if (key.isEmpty() || limpo.isEmpty() || chaveRecusada) return@withContext null
        // o cache é do jogo, não do nome: 2005 e 2012 guardam capas diferentes
        val busca = chaveDaBusca(titulo, ano, ambiguo)
        doCache(busca)?.let { return@withContext it.achado }
        limite.withPermit { consultar(titulo, ano, ambiguo, busca, key) }
    }

    /** Busca livre (o que o jogador digita). Vazio sem chave ou sem rede. */
    suspend fun procurar(nome: String): List<Candidato> = withContext(Dispatchers.IO) {
        val key = chave.trim()
        if (key.isEmpty() || chaveRecusada || nome.isBlank()) return@withContext emptyList()
        try {
            val termo = URLEncoder.encode(nome.trim(), "UTF-8").replace("+", "%20")
            val dados = limite.withPermit { pedir("search/autocomplete/$termo", key) }?.optJSONArray("data")?.paraObjetos().orEmpty()
            dados.filter { it.optInt("id", -1) > 0 }.map { Candidato(it.optInt("id"), it.optString("name"), anoDe(it)) }
        } catch (_: ChaveRecusada) {
            recusar()
            emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: JSONException) {
            emptyList()
        }
    }

    /** Todas as grades do jogo, de maior nota pra menor (até 24), com a miniatura. Vazio sem chave ou sem rede. */
    suspend fun grades(id: Int): List<CapaPossivel> = withContext(Dispatchers.IO) {
        val key = chave.trim()
        if (key.isEmpty() || chaveRecusada) return@withContext emptyList()
        try {
            val caminho = "grids/game/$id?dimensions=600x900,342x482,660x930&types=static&nsfw=false&humor=false"
            val dados = limite.withPermit { pedir(caminho, key) }?.optJSONArray("data")?.paraObjetos().orEmpty()
            dados.sortedByDescending { it.optDouble("score", Double.NEGATIVE_INFINITY) }.take(24).mapNotNull { o ->
                val url = o.optTexto("url")?.takeIf { it.startsWith("https://") } ?: return@mapNotNull null
                CapaPossivel(url, o.optTexto("thumb")?.takeIf { it.startsWith("https://") } ?: url, "SteamGridDB")
            }
        } catch (_: ChaveRecusada) {
            recusar()
            emptyList()
        } catch (_: IOException) {
            emptyList()
        } catch (_: JSONException) {
            emptyList()
        }
    }

    /**
     * A arte larga e o logo do jogo `id`, os de maior nota. Logo preto some no fundo escuro e não entra.
     * O acerto fica pra sempre; a falta, 7 dias.
     */
    suspend fun artes(id: Int): Artes? = withContext(Dispatchers.IO) {
        val key = chave
        if (key.isEmpty() || chaveRecusada) return@withContext null
        synchronized(lock) { artesGuardadas.optJSONObject("$id") }?.let { o ->
            if (!o.isNull("logo") && !o.isNull("fundo") || Validade.fresco(o.optLong("em"), System.currentTimeMillis(), Validade.SETE_DIAS)) return@withContext Artes(o.optTexto("fundo"), o.optTexto("logo"))
        }
        try {
            limite.withPermit {
                val fundo = melhorUrl("heroes/game/$id?dimensions=1920x620&types=static&nsfw=false&humor=false", key) ?: melhorUrl("heroes/game/$id?types=static&nsfw=false&humor=false", key)
                val logo = melhorUrl("logos/game/$id?styles=official,white,custom&types=static&nsfw=false&humor=false", key)
                synchronized(lock) {
                    artesGuardadas.put("$id", JSONObject().put("fundo", fundo ?: JSONObject.NULL).put("logo", logo ?: JSONObject.NULL).put("em", System.currentTimeMillis()))
                    arquivoDasArtes.writeText(artesGuardadas.toString())
                }
                Artes(fundo, logo)
            }
        } catch (_: ChaveRecusada) {
            recusar()
            null
        } catch (_: IOException) {
            null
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
            // jogo achado mas ainda sem capa: alguém pode enviar uma depois
            if (o.optBoolean("achou") && !o.isNull("capa")) return Resposta(Achado(o.optInt("id"), o.optTexto("capa")))
            if (Validade.fresco(o.optLong("buscadoEm"), System.currentTimeMillis(), Validade.SETE_DIAS)) return Resposta(if (o.optBoolean("achou")) Achado(o.optInt("id"), null) else null)
            return null
        }
    }

    private fun consultar(titulo: String, ano: Int?, ambiguo: Boolean, busca: String, key: String): Achado? {
        return try {
            val id = procurarId(titulo, ano, ambiguo, key)
            val achado = id?.let { Achado(it, melhorUrl("grids/game/$it?dimensions=600x900&types=static", key)) }
            gravar(busca, achado)
            achado
        } catch (_: ChaveRecusada) {
            recusar()
            null
        } catch (_: IOException) {
            // sem rede agora: não grava, tenta depois
            null
        }
    }

    /** Id do primeiro termo de busca que acha um jogo parecido com o título. */
    private fun procurarId(titulo: String, ano: Int?, ambiguo: Boolean, key: String): Int? {
        for (consulta in Titulo.consultas(titulo)) {
            val termo = URLEncoder.encode(consulta, "UTF-8").replace("+", "%20")
            val candidatos = pedir("search/autocomplete/$termo", key)?.optJSONArray("data")?.paraObjetos()
                .orEmpty()
                .filter { it.optInt("id", -1) > 0 }
            val escolhido = Casamento.melhorDoAno(consulta, candidatos, ano, ambiguo, { it.optString("name") }, ::anoDe)
            if (escolhido != null) return escolhido.optInt("id", -1)
        }
        return null
    }

    /** `release_date` vem em segundos desde 1970 (negativo não existe pra jogo). */
    private fun anoDe(o: JSONObject): Int? = if (o.isNull("release_date")) null else java.time.Instant.ofEpochSecond(o.optLong("release_date")).atZone(java.time.ZoneOffset.UTC).year.takeIf { it > 1970 }

    /** A imagem de maior nota (`score`) do SteamGridDB. Sem nota, a primeira. */
    private fun melhorUrl(caminho: String, key: String): String? =
        pedir(caminho, key)?.optJSONArray("data")?.paraObjetos()
            ?.maxByOrNull { it.optDouble("score", Double.NEGATIVE_INFINITY) }
            ?.optTexto("url")

    private fun pedir(caminho: String, key: String): JSONObject? {
        val resposta = Rede.texto("$BASE/$caminho", mapOf("Authorization" to "Bearer $key"))
        return when (resposta.codigo) {
            in 200..299 -> try {
                JSONObject(resposta.corpo)
            } catch (_: JSONException) {
                null
            }
            401, 403 -> throw ChaveRecusada()
            404 -> null
            else -> throw IOException("SteamGridDB respondeu ${resposta.codigo}")
        }
    }

    private fun gravar(busca: String, achado: Achado?) {
        synchronized(lock) {
            cache.put(
                busca,
                JSONObject()
                    .put("id", achado?.id ?: JSONObject.NULL)
                    .put("capa", achado?.capa ?: JSONObject.NULL)
                    .put("achou", achado != null)
                    .put("buscadoEm", System.currentTimeMillis()),
            )
            arquivo.writeText(cache.toString())
        }
    }

    private fun carregar(de: File): JSONObject = try {
        JSONObject(de.readText())
    } catch (_: Exception) {
        JSONObject()
    }

    private companion object {
        const val BASE = "https://www.steamgriddb.com/api/v2"
    }
}
