package app.ports.core


/** Se a recomp funciona neste aparelho. Fala do funcionamento, e não do jogo. Na ordem de sugestão. */
enum class Situacao(val nome: String) {
    FUNCIONA("Funciona"), DEVE_FUNCIONAR("Deve funcionar"), EM_PARTE("Em parte"), EXPERIMENTAL("Experimental"), NAO_FUNCIONA("Não funciona aqui"),
}

/** Quem disse. `APARELHO` não é opinião: é o que o APK pede contra o que o aparelho tem. */
enum class Quem(val texto: String?) { VOCE("Você marcou"), PROJETO("Segundo o projeto"), APARELHO(null) }

/** O que o próprio jogador viu; quando existe, manda sobre as regras automáticas. */
enum class Nota {
    FUNCIONOU, EM_PARTE, NAO_FUNCIONOU;

    companion object {
        /** Aceita os nomes de antes da 2.4 (Vale, Médio, Não vale): nenhuma nota dada se perde. */
        fun de(texto: String?): Nota? = when (texto) { "VALE" -> FUNCIONOU; "MEIO" -> EM_PARTE; "NAO" -> NAO_FUNCIONOU; else -> entries.find { it.name == texto } }
    }
}

/** O aparelho onde o app roda: Android (SDK), processadores (ABIs) e memória nominal em GB. */
data class Aparelho(val nome: String, val sdk: Int, val abis: List<String>, val ramGb: Int)

/** O que a recomp pede. Campo nulo ou lista vazia quer dizer "não se sabe / qualquer um". */
data class Requisitos(val minSdk: Int? = null, val abis: List<String> = emptyList(), val ramGb: Int? = null)

/** Quanto a recomp foi verificada como jogável (vem do catálogo, ver `Selos.avaliacao`). */
enum class Avaliacao { JOGAVEL, EM_PARTE, EXPERIMENTAL, NENHUMA }

/** O selo pronto pra tela. `motivo`: o que pesou, quando foi o aparelho. */
data class Selo(val situacao: Situacao, val quem: Quem, val motivo: String? = null) {
    /** O aparelho não atende, e não há o que instalar. Uma nota ruim do jogador não impede nada. */
    val impede: Boolean get() = situacao == Situacao.NAO_FUNCIONA && quem == Quem.APARELHO
}

object Selos {
    private val ramPossiveis = listOf(2, 3, 4, 6, 8, 12, 16, 18, 24)
    private const val GIB = 1024.0 * 1024 * 1024

    /**
     * Só a fonte confiável (`curated`, `auto`) vale; `github-*` não tem avaliação
     * de jogabilidade, e origem desconhecida também não é tratada como verdade.
     */
    fun avaliacao(status: String?, origem: String?): Avaliacao {
        val confiavel = origem == "curated" || origem == "auto"
        if (!confiavel) return Avaliacao.NENHUMA
        return when (status?.trim()?.lowercase()) {
            "playable" -> Avaliacao.JOGAVEL
            "partial" -> Avaliacao.EM_PARTE
            "experimental" -> Avaliacao.EXPERIMENTAL
            else -> Avaliacao.NENHUMA
        }
    }

    /** A memória que falta, quando a recomp pede mais do que o aparelho tem. Vale sempre, com qualquer selo. */
    fun avisoDeMemoria(req: Requisitos, aparelho: Aparelho): String? =
        req.ramGb?.takeIf { it > aparelho.ramGb }?.let { "Pede $it GB de memória, o seu tem ${aparelho.ramGb}." }

    /**
     * Primeira regra que bate: a nota do jogador; o que impede de rodar; o que o projeto diz. Sem
     * informação, sem selo (nulo). "Deve funcionar" exige que o aparelho atenda: com memória de menos,
     * o jogável desce pra "Em parte", porque pode abrir e fechar no meio.
     */
    fun calcular(avaliacao: Avaliacao, req: Requisitos, aparelho: Aparelho, nota: Nota?): Selo? {
        when (nota) {
            Nota.FUNCIONOU -> return Selo(Situacao.FUNCIONA, Quem.VOCE)
            Nota.EM_PARTE -> return Selo(Situacao.EM_PARTE, Quem.VOCE)
            Nota.NAO_FUNCIONOU -> return Selo(Situacao.NAO_FUNCIONA, Quem.VOCE)
            null -> Unit
        }
        val minSdk = req.minSdk
        if (minSdk != null && aparelho.sdk < minSdk) {
            return Selo(Situacao.NAO_FUNCIONA, Quem.APARELHO, "Precisa do ${Androids.nome(minSdk)}, o seu é o ${Androids.nome(aparelho.sdk).removePrefix("Android ")}.")
        }
        if (req.abis.isNotEmpty() && req.abis.none { it in aparelho.abis }) return Selo(Situacao.NAO_FUNCIONA, Quem.APARELHO, "Feita para outro tipo de processador.")
        return when (avaliacao) {
            Avaliacao.NENHUMA -> null
            Avaliacao.EXPERIMENTAL -> Selo(Situacao.EXPERIMENTAL, Quem.PROJETO)
            Avaliacao.EM_PARTE -> Selo(Situacao.EM_PARTE, Quem.PROJETO)
            Avaliacao.JOGAVEL -> avisoDeMemoria(req, aparelho)?.let { Selo(Situacao.EM_PARTE, Quem.APARELHO, it) } ?: Selo(Situacao.DEVE_FUNCIONAR, Quem.PROJETO)
        }
    }

    /**
     * Memória nominal (GB) de um total em bytes: o menor valor da escala de
     * celulares que cobre o total. Passou de 24 GB, vira 24. Zero ou menos é 0.
     * 7,03 GiB vira 8; 11,2 GiB vira 12.
     */
    fun ramNominal(totalBytes: Long): Int {
        if (totalBytes <= 0L) return 0
        val gib = totalBytes / GIB
        return ramPossiveis.firstOrNull { it >= gib } ?: ramPossiveis.last()
    }
}

object Androids {
    private val nomes = mapOf(
        29 to "Android 10",
        30 to "Android 11",
        31 to "Android 12",
        32 to "Android 12L",
        33 to "Android 13",
        34 to "Android 14",
        35 to "Android 15",
        36 to "Android 16",
        37 to "Android 17",
    )

    /** Nome do Android pelo SDK; API fora da lista fica com o número, pra não inventar versão. */
    fun nome(sdk: Int): String = nomes[sdk] ?: "Android (API $sdk)"
}
