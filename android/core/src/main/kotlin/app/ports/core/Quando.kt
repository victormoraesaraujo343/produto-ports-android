package app.ports.core

import java.time.Instant
import java.time.LocalDate
import java.time.OffsetDateTime
import java.time.ZoneId
import java.time.format.DateTimeParseException
import java.time.temporal.ChronoUnit

/**
 * Quanto tempo faz, em palavras de tela. Conta dias de calendário no fuso da
 * tela: quem jogou às 23h de ontem é "ontem", mesmo que faça menos de 24 horas.
 */
object Quando {
    private const val UM_ANO_EM_DIAS = 365L

    /** "Jogado hoje", "Jogado ontem", "Jogado há 5 dias"…; zero (nunca jogado) vira "Ainda não jogado". */
    fun jogado(ms: Long, agora: Long, zona: ZoneId): String {
        if (ms <= 0L) return "Ainda não jogado"
        val de = Instant.ofEpochMilli(ms).atZone(zona).toLocalDate()
        val ate = Instant.ofEpochMilli(agora).atZone(zona).toLocalDate()
        return when (val d = distancia(de, ate)) {
            "hoje" -> "Jogado hoje"
            "ontem" -> "Jogado ontem"
            else -> "Jogado há $d"
        }
    }

    /** "Hoje", "Ontem", "Há 5 dias"…, a partir de uma data ISO. Nulo se não der pra ler a data. */
    fun desde(iso: String?, agora: Long, zona: ZoneId): String? {
        val de = dataDe(iso?.trim().orEmpty(), zona) ?: return null
        val ate = Instant.ofEpochMilli(agora).atZone(zona).toLocalDate()
        return when (val d = distancia(de, ate)) {
            "hoje" -> "Hoje"
            "ontem" -> "Ontem"
            else -> "Há $d"
        }
    }

    /** Data com hora e fuso (converte pro dia da tela) ou só a data (vale como está). */
    private fun dataDe(texto: String, zona: ZoneId): LocalDate? {
        if (texto.isEmpty()) return null
        return try {
            OffsetDateTime.parse(texto).atZoneSameInstant(zona).toLocalDate()
        } catch (_: DateTimeParseException) {
            try {
                LocalDate.parse(texto.take(10))
            } catch (_: DateTimeParseException) {
                null
            }
        }
    }

    /** Hoje, ontem, dias, semanas (até 4), meses (até 11) ou "mais de 1 ano". Data futura conta como hoje. */
    private fun distancia(de: LocalDate, ate: LocalDate): String {
        val dias = ChronoUnit.DAYS.between(de, ate).coerceAtLeast(0L)
        return when {
            dias == 0L -> "hoje"
            dias == 1L -> "ontem"
            dias < 7L -> "$dias dias"
            dias < 30L -> plural(dias / 7, "semana", "semanas")
            dias < UM_ANO_EM_DIAS -> plural(ChronoUnit.MONTHS.between(de, ate).coerceAtLeast(1L), "mês", "meses")
            else -> "mais de 1 ano"
        }
    }

    private fun plural(n: Long, singular: String, plural: String): String = "$n ${if (n == 1L) singular else plural}"
}
