package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class FormaTest {
    @Test fun `cartuchos antigos e portateis de cartucho`() {
        listOf("Nintendo 64", "Super Nintendo", "NES", "Game Boy", "Game Boy Color", "Game Boy Advance", "Mega Drive", "Arcade")
            .forEach { assertEquals(it, Forma.CARTUCHO, Formas.de(it)) }
        assertEquals(Forma.CARTUCHO, Formas.de("n64"))
    }

    @Test fun `consoles com cartao`() {
        listOf("Nintendo Switch", "Switch", "Switch 2", "Nintendo DS", "DS", "Nintendo 3DS", "3DS", "PSP", "Vita")
            .forEach { assertEquals(it, Forma.CARTAO, Formas.de(it)) }
        assertEquals(Forma.CARTAO, Formas.de("switch2"))
    }

    @Test fun `consoles de disco`() {
        listOf("PlayStation", "PlayStation 2", "GameCube", "Wii", "Wii U", "Dreamcast", "Saturn", "Xbox", "Xbox 360").forEach { assertEquals(it, Forma.DISCO, Formas.de(it)) }
        assertEquals(Forma.DISCO, Formas.de("ps2"))
    }

    @Test fun `PC e desconhecidos usam o cartao`() = listOf("PC", "Outros", "").forEach { assertEquals(it, Forma.CARTAO, Formas.de(it)) }

    @Test fun `switch 2 tem nome na lista de plataformas`() {
        assertEquals("Switch 2", Plataformas.nome("switch2"))
    }

    @Test fun `tom e um dos matizes da lista e nao muda entre chamadas`() {
        val matizes = setOf(15, 55, 85, 130, 150, 190, 220, 235, 255, 300, 330)
        val chaves = listOf("n64", "switch", "pc", "ps2", "gba", "xbox", "")
        chaves.forEach { chave ->
            assertTrue(chave, Formas.tom(chave) in matizes)
            assertEquals(Formas.tom(chave), Formas.tom(chave))
        }
    }
}
