package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertSame
import org.junit.Test

class BuscaTest {
    private fun nomes(texto: String, itens: List<String>) = Busca.filtrar(texto, itens) { listOf(it) }

    @Test fun `ignora acento, caixa e pontuacao`() {
        assertEquals(listOf("Pokémon Gold"), nomes("pokemon", listOf("Pokémon Gold", "Zelda")))
        assertEquals(listOf("Zelda"), nomes("ZELDA", listOf("Pokémon Gold", "Zelda")))
        assertEquals(listOf("Banjo-Kazooie"), nomes("banjo-kaz", listOf("Banjo-Kazooie", "Sonic")))
        assertEquals(listOf("Banjo-Kazooie"), nomes("Bánjo Kazooie", listOf("Banjo-Kazooie")))
    }

    @Test fun `cada palavra digitada tem que ser inicio de alguma palavra`() {
        assertEquals(listOf("Mario Kart 64"), nomes("mar kart", listOf("Mario Kart 64", "Mario Party")))
        assertEquals(emptyList<String>(), nomes("kart party", listOf("Mario Kart 64", "Mario Party")))
        assertEquals(emptyList<String>(), nomes("ario", listOf("Mario Kart 64")))
    }

    @Test fun `quem comeca com o texto vem primeiro, o resto na ordem`() {
        val itens = listOf("Luigi Mario Party", "Mario Kart", "Super Mario")
        assertEquals(listOf("Mario Kart", "Luigi Mario Party", "Super Mario"), nomes("mario", itens))
    }

    @Test fun `busca pelos campos todos, mas so o primeiro ordena`() {
        val itens = listOf(
            listOf("Zelda", "Ocarina of Time"),
            listOf("Ocarina Quest", "Zelda"),
        )
        val achados = Busca.filtrar("ocarina", itens) { it }
        assertEquals(listOf(itens[1], itens[0]), achados)
    }

    @Test fun `texto em branco devolve a lista como esta`() {
        val itens = listOf("A", "B")
        assertSame(itens, Busca.filtrar("   ", itens) { listOf(it) })
    }
}
