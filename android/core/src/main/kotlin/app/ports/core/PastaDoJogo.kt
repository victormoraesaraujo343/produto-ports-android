package app.ports.core

/** Onde fica o progresso do jogador. Nulo quando o projeto não diz. */
enum class Progresso { NO_PORT, NA_PASTA, EM_OUTRO_LUGAR }

/**
 * A pasta dos arquivos do jogo no armazenamento do aparelho (ex.: `nfsu2`), como o projeto a declara.
 * O app só oferece apagar uma pasta que veio da lista e que o jogador confirmou na tela do Android.
 */
data class PastaDoJogo(
    val caminho: String,
    val progresso: Progresso?,
    /** O que tem que estar dentro dela, como o projeto diz. Pasta termina em "/"; "*" é qualquer nome. */
    val precisa: List<String> = emptyList(),
    /** Alternativas: basta uma delas inteira (um ISO, ou o disco extraído). */
    val algumDe: List<List<String>> = emptyList(),
    /** O próprio port monta a pasta a partir do que o jogador escolhe nele: faltando, é abrir o port, e não copiar. */
    val doPort: Boolean = false,
) {
    /** O projeto diz o que vai dentro: dá pra conferir. */
    val conferivel get() = precisa.isNotEmpty() || algumDe.isNotEmpty()

    /** Quantos níveis abaixo dela é preciso olhar. */
    val fundura get() = (precisa + algumDe.flatten()).maxOfOrNull { it.trimEnd('/').count { c -> c == '/' } + 1 } ?: 1

    /** A pasta que o Android devolveu (`primary:nfsu2`, ou a de um cartão SD) é esta? */
    fun eEsta(documento: String): Boolean = documento.substringAfter(':', "").trim('/').equals(caminho, ignoreCase = true)

    companion object {
        /** Caminho relativo, dentro da pasta: sem subir, sem começar da raiz, até 6 níveis. */
        fun dentro(c: String): Boolean = c.isNotEmpty() && !c.startsWith("/") && '\\' !in c && c.trimEnd('/').split('/').let { p -> p.size <= 6 && p.none { it.isEmpty() || it == "." || it == ".." } }

        /** Pastas da pessoa, e não de um jogo: nunca, diga a lista o que disser. */
        private val daPessoa = setOf("android", "dcim", "download", "downloads", "documents", "movies", "music", "pictures", "podcasts", "recordings", "ringtones", "alarms", "notifications", "audiobooks", "roms", "games", "jogos", "bluetooth")

        /** Nulo se o caminho não é de uma pasta própria do jogo. */
        fun de(caminho: String?, progresso: String?, precisa: List<String> = emptyList(), algumDe: List<List<String>> = emptyList(), doPort: Boolean = false): PastaDoJogo? {
            val partes = caminho?.split('/') ?: return null
            val boa = partes.size <= 3 && partes.all { p -> p.isNotBlank() && p == p.trim() && !p.startsWith(".") && p.none { it in "\\:*?\"<>|" } } && partes.last().lowercase() !in daPessoa && partes.first().lowercase() != "android"
            if (!boa) return null
            return PastaDoJogo(
                caminho, when (progresso) { "port" -> Progresso.NO_PORT; "folder" -> Progresso.NA_PASTA; "elsewhere" -> Progresso.EM_OUTRO_LUGAR; else -> null },
                precisa.filter(::dentro), algumDe.map { it.filter(::dentro) }.filter { it.isNotEmpty() }, doPort,
            )
        }
    }
}
