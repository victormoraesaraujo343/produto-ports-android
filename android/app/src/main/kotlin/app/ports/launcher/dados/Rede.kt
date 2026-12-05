package app.ports.launcher.dados

import java.io.File
import java.io.IOException
import java.net.HttpURLConnection
import java.net.URL

/** O endereço não leva a nada, e não adianta insistir. */
class NaoExiste : IOException("não existe")

/** HTTP mínimo com HttpURLConnection: timeout de 15 s e User-Agent do app. */
internal object Rede {
    private const val TIMEOUT_MS = 15_000
    private const val AGENTE = "PortsAndroid"

    class Resposta(val codigo: Int, val corpo: String)

    /** Busca texto. Código de erro não lança exceção: quem chama decide. */
    fun texto(url: String, cabecalhos: Map<String, String> = emptyMap()): Resposta {
        val con = abrir(url, cabecalhos)
        try {
            return ler(con)
        } finally {
            con.disconnect()
        }
    }

    /**
     * Envia `corpo` por POST (o IGDB e a Twitch pedem o corpo, nunca a URL, pras credenciais).
     * Não registra corpo nem cabeçalhos: quem chama é que sabe o que pode aparecer.
     */
    fun postar(url: String, corpo: String, cabecalhos: Map<String, String> = emptyMap()): Resposta {
        val con = abrir(url, cabecalhos)
        try {
            con.requestMethod = "POST"
            con.doOutput = true
            con.outputStream.use { it.write(corpo.toByteArray(Charsets.UTF_8)) }
            return ler(con)
        } finally {
            con.disconnect()
        }
    }

    /** Baixa pro `destino`. `progresso` recebe 0–100 quando o tamanho é conhecido. */
    fun baixar(url: String, destino: File, progresso: ((Int) -> Unit)? = null, aCadaBloco: () -> Unit = {}) {
        val con = abrir(url, emptyMap())
        try {
            val codigo = con.responseCode
            if (codigo == 404 || codigo == 410) throw NaoExiste()
            if (codigo !in 200..299) throw IOException("HTTP $codigo")
            val total = con.contentLengthLong
            var lido = 0L
            var ultimo = -1
            con.inputStream.use { entrada ->
                destino.outputStream().use { saida ->
                    val buffer = ByteArray(64 * 1024)
                    while (true) {
                        val n = entrada.read(buffer)
                        if (n < 0) break
                        aCadaBloco()
                        saida.write(buffer, 0, n)
                        lido += n
                        if (progresso != null && total > 0) {
                            val pct = (lido * 100 / total).toInt()
                            if (pct != ultimo) {
                                ultimo = pct
                                progresso(pct)
                            }
                        }
                    }
                }
            }
            if (total > 0 && lido != total) throw IOException("o download parou no meio")
        } finally {
            con.disconnect()
        }
    }

    private fun ler(con: HttpURLConnection): Resposta {
        val codigo = con.responseCode
        val fluxo = if (codigo in 200..299) con.inputStream else con.errorStream
        val corpo = fluxo?.bufferedReader()?.use { it.readText() }.orEmpty()
        return Resposta(codigo, corpo)
    }

    private fun abrir(url: String, cabecalhos: Map<String, String>): HttpURLConnection {
        val con = URL(url).openConnection() as HttpURLConnection
        con.connectTimeout = TIMEOUT_MS
        con.readTimeout = TIMEOUT_MS
        con.instanceFollowRedirects = true
        con.setRequestProperty("User-Agent", AGENTE)
        cabecalhos.forEach { (k, v) -> con.setRequestProperty(k, v) }
        return con
    }
}
