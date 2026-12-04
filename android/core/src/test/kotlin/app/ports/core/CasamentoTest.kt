package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Test

class CasamentoTest {
    @Test fun `normaliza tirando acento, pontuacao e caixa`() {
        assertEquals("pokemon gold", Casamento.normalizar("Pokémon  Gold"))
        assertEquals("banjo kazooie", Casamento.normalizar("Banjo-Kazooie"))
        assertEquals("sonic 3 and knuckles", Casamento.normalizar("Sonic 3 & Knuckles"))
        assertEquals(Casamento.normalizar("Nuts & Bolts"), Casamento.normalizar("Nuts and Bolts"))
    }

    @Test fun `pokemon gold silver crystal aceita o Gold Version pela primeira parte`() {
        assertNotNull(Casamento.pontuar("Pokemon Gold / Silver / Crystal", "Pokémon Gold Version"))
        assertNotNull(Casamento.pontuar("Pokemon Gold", "Pokémon Gold Version"))
    }

    @Test fun `nomes exatos dao nota maxima`() {
        assertEquals(1.0, Casamento.pontuar("Banjo-Kazooie", "Banjo-Kazooie")!!, 0.0)
        assertEquals(1.0, Casamento.pontuar("Sonic 3 & Knuckles", "Sonic 3 & Knuckles")!!, 0.0)
        assertEquals(1.0, Casamento.pontuar("Pokemon Gold", "Pokémon Gold")!!, 0.0)
    }

    @Test fun `nome curto contido no oficial e aceito (Real Steel)`() {
        assertNotNull(Casamento.pontuar("Real Steel", "Real Steel World Robot Boxing"))
    }

    @Test fun `parecido sem conter o outro passa so com Jaccard de 0,6`() {
        // "Star Fox Assault" não é sequência de palavras de "Star Fox Adventures Assault", mas 3 de 4 palavras batem
        assertNotNull(Casamento.pontuar("Star Fox Assault", "Star Fox Adventures Assault"))
        assertNull(Casamento.pontuar("Zelda Ocarina of Time", "Zelda Majora Mask"))
    }

    @Test fun `jogos sem relacao sao rejeitados`() {
        assertNull(Casamento.pontuar("Pokemon Gold", "Metroid Prime"))
        assertNull(Casamento.pontuar("Banjo-Kazooie", "Sonic Mania"))
        assertNull(Casamento.pontuar("Banjo-Kazooie", ""))
    }

    @Test fun `melhor escolhe a maior nota e nao o primeiro`() {
        assertEquals("Banjo-Kazooie", Casamento.melhor("Banjo-Kazooie", listOf("Banjo-Tooie", "Banjo-Kazooie")) { it })
    }

    @Test fun `melhor devolve nulo quando nenhum passa`() {
        assertNull(Casamento.melhor("Pokemon Gold", listOf("Metroid Prime", "Sonic Mania")) { it })
    }

    @Test fun `subtitulo que o candidato nao tem rejeita o nome curto (Banjo-Kazooie Nuts and Bolts)`() {
        assertNull(Casamento.pontuar("Banjo-Kazooie: Nuts & Bolts", "Banjo-Kazooie"))
        assertNull(Casamento.pontuar("Banjo-Kazooie Nuts and Bolts", "Banjo-Kazooie (USA)"))
        assertEquals(1.0, Casamento.pontuar("Banjo-Kazooie: Nuts & Bolts", "Banjo-Kazooie: Nuts and Bolts")!!, 0.0)
    }

    @Test fun `melhor nao escolhe o Banjo-Kazooie de N64 pro Nuts and Bolts`() {
        val candidatos = listOf("Banjo-Kazooie", "Banjo-Tooie", "Banjo-Kazooie: Nuts and Bolts")
        assertEquals("Banjo-Kazooie: Nuts and Bolts", Casamento.melhor("Banjo-Kazooie: Nuts & Bolts", candidatos) { it })
        assertNull(Casamento.melhor("Banjo-Kazooie: Nuts & Bolts", listOf("Banjo-Kazooie")) { it })
    }

    @Test fun `need for speed carbon nao casa com most wanted`() {
        assertNull(Casamento.pontuar("Need for Speed Carbon", "Need for Speed Most Wanted"))
        assertEquals(
            "Need for Speed Carbon",
            Casamento.melhor("Need for Speed Carbon", listOf("Need for Speed Most Wanted", "Need for Speed Carbon")) { it },
        )
    }

    @Test fun `mario kart wii nao casa com mario kart 64`() {
        assertNull(Casamento.pontuar("Mario Kart Wii", "Mario Kart 64"))
        assertEquals("Mario Kart Wii", Casamento.melhor("Mario Kart Wii", listOf("Mario Kart 64", "Mario Kart Wii")) { it })
    }

    @Test fun `sonic unleashed nao casa com o sonic de outro jogo`() {
        assertNull(Casamento.pontuar("Sonic Unleashed", "Sonic"))
        assertEquals("Sonic Unleashed", Casamento.melhor("Sonic Unleashed", listOf("Sonic", "Sonic Unleashed")) { it })
    }

    @Test fun `nome exato vence o com subtitulo, e o subtitulo so entra sem exato (Real Steel)`() {
        assertEquals("Real Steel", Casamento.melhor("Real Steel", listOf("Real Steel World Robot Boxing", "Real Steel")) { it })
        assertEquals(
            "Real Steel World Robot Boxing",
            Casamento.melhor("Real Steel", listOf("Metroid Prime", "Real Steel World Robot Boxing")) { it },
        )
    }

    @Test fun `pokemon gold silver crystal continua achando o Gold Version`() {
        assertEquals(
            "Pokémon Gold Version",
            Casamento.melhor("Pokemon Gold / Silver / Crystal", listOf("Pokémon Silver Version", "Pokémon Gold Version")) { it },
        )
    }
    @Test fun `com ano, o remake de outro ano nao casa (Most Wanted 2005 e 2012)`() {
        val candidatos = listOf(2005 to "Need for Speed: Most Wanted", 2012 to "Need for Speed: Most Wanted")
        val escolhido = Casamento.melhorDoAno("Need for Speed: Most Wanted", candidatos, 2005, false, { it.second }, { it.first })
        assertEquals(2005, escolhido?.first)
        assertNull(Casamento.melhorDoAno("Need for Speed: Most Wanted", listOf(2012 to "Need for Speed: Most Wanted"), 2005, false, { it.second }, { it.first }))
    }

    @Test fun `sem ano e com dois anos diferentes na mesma nota, nao escolhe (ambiguo)`() {
        val candidatos = listOf(2005 to "Prey", 2017 to "Prey")
        assertNull(Casamento.melhorDoAno("Prey", candidatos, null, false, { it.second }, { it.first }))
    }
}
