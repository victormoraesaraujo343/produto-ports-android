package app.ports.core

import java.time.Instant
import java.time.LocalDate
import java.time.ZoneOffset
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/** Nível do veredito: o que a capa e a página do jogo dizem em uma palavra. */
enum class Nivel { VALE, RESSALVAS, CEDO, NAO_VALE, NAO_RODA, PEDE_MAIS, SEM_AVALIACAO }

/** A nota que o próprio jogador deu; quando existe, manda sobre as regras automáticas. */
enum class Nota { VALE, MEIO, NAO }

/** O aparelho onde o app roda: Android (SDK), processadores (ABIs) e memória nominal em GB. */
data class Aparelho(val nome: String, val sdk: Int, val abis: List<String>, val ramGb: Int)

/** O que a recomp pede. Campo nulo ou lista vazia quer dizer "não se sabe / qualquer um". */
data class Requisitos(val minSdk: Int? = null, val abis: List<String> = emptyList(), val ramGb: Int? = null)

/** Quanto a recomp foi verificada como jogável (vem do catálogo, ver `Vereditos.avaliacao`). */
enum class Avaliacao { JOGAVEL, EM_PARTE, EXPERIMENTAL, NENHUMA }

/** O veredito pronto pra tela: nível, rótulo curto e o motivo em uma frase. */
data class Veredito(val nivel: Nivel, val rotulo: String, val motivo: String)

object Vereditos {
    private const val UM_ANO_EM_DIAS = 365L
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

    /**
     * Primeira regra que bate (DESENHO.md, "Veredito"): nota do jogador; depois
     * o que impede de rodar; depois a memória pedida (só aviso); depois a
     * avaliação. Parado há mais de 1 ano é `atualizadoEm` (ISO) anterior a
     * `agora` em mais de um ano, contado em UTC. Data ilegível não conta como parada.
     */
    fun calcular(
        avaliacao: Avaliacao,
        atualizadoEm: String?,
        req: Requisitos,
        aparelho: Aparelho,
        nota: Nota?,
        agora: Long,
    ): Veredito {
        when (nota) {
            Nota.VALE -> return Veredito(Nivel.VALE, "Vale a pena", "Sua nota")
            Nota.MEIO -> return Veredito(Nivel.RESSALVAS, "Com ressalvas", "Sua nota")
            Nota.NAO -> return Veredito(Nivel.NAO_VALE, "Não vale", "Sua nota")
            null -> Unit
        }
        val minSdk = req.minSdk
        if (minSdk != null && aparelho.sdk < minSdk) {
            val precisa = Androids.nome(minSdk)
            val seu = Androids.nome(aparelho.sdk).removePrefix("Android ")
            return Veredito(Nivel.NAO_RODA, "Não roda aqui", "Precisa do $precisa, o seu é o $seu.")
        }
        if (req.abis.isNotEmpty() && req.abis.none { it in aparelho.abis }) {
            return Veredito(Nivel.NAO_RODA, "Não roda aqui", "Feita para outro tipo de processador.")
        }
        val ram = req.ramGb
        if (ram != null && ram > aparelho.ramGb) {
            return Veredito(Nivel.PEDE_MAIS, "Pede $ram GB", "Pede $ram GB de memória, o seu tem ${aparelho.ramGb}.")
        }
        return when (avaliacao) {
            Avaliacao.NENHUMA -> Veredito(Nivel.SEM_AVALIACAO, "Sem avaliação", "Ninguém avaliou esta recomp ainda.")
            Avaliacao.EXPERIMENTAL -> Veredito(Nivel.CEDO, "Ainda é cedo", "Ainda é experimental.")
            Avaliacao.EM_PARTE -> Veredito(Nivel.RESSALVAS, "Com ressalvas", "Já abre o jogo, mas ainda falta coisa.")
            Avaliacao.JOGAVEL ->
                if (paradaHaMaisDeUmAno(atualizadoEm, agora)) {
                    Veredito(Nivel.RESSALVAS, "Com ressalvas", "Jogável, mas parada há mais de 1 ano.")
                } else {
                    Veredito(Nivel.VALE, "Vale a pena", "O projeto diz que já dá para jogar.")
                }
        }
    }

    private fun paradaHaMaisDeUmAno(atualizadoEm: String?, agora: Long): Boolean {
        val data = try {
            LocalDate.parse(atualizadoEm?.trim().orEmpty().take(10))
        } catch (_: DateTimeParseException) {
            return false
        }
        val hoje = Instant.ofEpochMilli(agora).atZone(ZoneOffset.UTC).toLocalDate()
        return ChronoUnit.DAYS.between(data, hoje) > UM_ANO_EM_DIAS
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
