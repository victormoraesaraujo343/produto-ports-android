package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test
import java.time.ZoneId
import java.time.ZonedDateTime

class QuandoTest {
    private val zona = ZoneId.of("America/Sao_Paulo")
    private val agora = ZonedDateTime.of(2026, 12, 3, 12, 0, 0, 0, zona).toInstant().toEpochMilli()

    private fun ms(ano: Int, mes: Int, dia: Int, hora: Int = 10): Long =
        ZonedDateTime.of(ano, mes, dia, hora, 0, 0, 0, zona).toInstant().toEpochMilli()

    @Test fun `jogado mostra o dia pelo calendario local`() {
        assertEquals("Jogado hoje", Quando.jogado(ms(2026, 12, 3, 8), agora, zona))
        assertEquals("Jogado ontem", Quando.jogado(ms(2026, 12, 2, 23), agora, zona))
        assertEquals("Jogado há 5 dias", Quando.jogado(ms(2026, 11, 28), agora, zona))
        assertEquals("Jogado há 6 dias", Quando.jogado(ms(2026, 11, 27), agora, zona))
    }

    @Test fun `jogado em semanas, meses e anos, com singular e plural certos`() {
        assertEquals("Jogado há 1 semana", Quando.jogado(ms(2026, 11, 26), agora, zona))
        assertEquals("Jogado há 2 semanas", Quando.jogado(ms(2026, 11, 19), agora, zona))
        assertEquals("Jogado há 1 mês", Quando.jogado(ms(2026, 11, 3), agora, zona))
        assertEquals("Jogado há 3 meses", Quando.jogado(ms(2026, 9, 3), agora, zona))
        assertEquals("Jogado há mais de 1 ano", Quando.jogado(ms(2025, 11, 1), agora, zona))
    }

    @Test fun `jogado zero ou sem marca e ainda nao jogado`() {
        assertEquals("Ainda não jogado", Quando.jogado(0L, agora, zona))
    }

    @Test fun `desde le a data iso e diz quanto faz`() {
        assertEquals("Hoje", Quando.desde("2026-12-03T10:00:00Z", agora, zona))
        assertEquals("Hoje", Quando.desde("2026-12-03", agora, zona))
        assertEquals("Ontem", Quando.desde("2026-12-02", agora, zona))
        assertEquals("Há 5 dias", Quando.desde("2026-11-28", agora, zona))
        assertEquals("Há 1 semana", Quando.desde("2026-11-26", agora, zona))
        assertEquals("Há 2 semanas", Quando.desde("2026-11-19", agora, zona))
        assertEquals("Há 1 mês", Quando.desde("2026-11-03", agora, zona))
        assertEquals("Há 3 meses", Quando.desde("2026-09-03", agora, zona))
        assertEquals("Há mais de 1 ano", Quando.desde("2025-01-01", agora, zona))
    }

    @Test fun `desde sem data ou com data invalida e nulo`() {
        assertNull(Quando.desde(null, agora, zona))
        assertNull(Quando.desde("", agora, zona))
        assertNull(Quando.desde("ontem à noite", agora, zona))
    }

    @Test fun `data com hora em outro fuso conta pelo dia local da tela`() {
        // 2026-12-04 02:00 UTC ainda é 3 de dezembro às 23:00 em São Paulo
        assertEquals("Hoje", Quando.desde("2026-12-04T02:00:00Z", agora, zona))
    }
}
