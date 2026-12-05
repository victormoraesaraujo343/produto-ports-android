package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class GaleriaTest {
    private fun urls(prefixo: String, n: Int) = (1..n).map { "https://x/$prefixo$it.jpg" }

    @Test fun `ordem artes depois robo depois telas, com no maximo duas artes`() {
        val g = Galeria.montar(artes = urls("arte", 3), robo = listOf("https://x/gameplay.jpg", "https://x/captura.jpg"), telas = listOf("https://x/tela.jpg"))
        assertEquals(listOf("https://x/arte1.jpg", "https://x/arte2.jpg", "https://x/gameplay.jpg", "https://x/captura.jpg", "https://x/tela.jpg"), g)
    }

    @Test fun `nunca passa do maximo, nem com listas enormes`() {
        val g = Galeria.montar(artes = urls("a", 50), robo = urls("r", 50), telas = urls("t", 50))
        assertEquals(Galeria.MAXIMA, g.size)
        assertTrue(Galeria.montar(emptyList(), urls("r", 3), urls("t", 40)).size <= Galeria.MAXIMA)
        assertEquals(10, Galeria.MAXIMA)
    }

    @Test fun `nao repete imagem que aparece em mais de uma lista`() {
        val g = Galeria.montar(artes = listOf("https://x/a.jpg"), robo = listOf("https://x/a.jpg", "https://x/b.jpg"), telas = listOf("https://x/b.jpg", "https://x/c.jpg"))
        assertEquals(listOf("https://x/a.jpg", "https://x/b.jpg", "https://x/c.jpg"), g)
    }

    @Test fun `sem nenhuma imagem a galeria fica vazia`() {
        assertTrue(Galeria.montar(emptyList(), emptyList(), emptyList()).isEmpty())
    }

    @Test fun `a arte larga do SteamGridDB fecha a galeria`() {
        assertEquals(listOf("https://x/r1.jpg", "https://x/larga.jpg"), Galeria.montar(emptyList(), urls("r", 1), emptyList(), "https://x/larga.jpg"))
    }

    @Test fun `o fundo prefere arte oficial, e so na falta dela usa gameplay`() {
        val robo = listOf("https://x/gameplay.jpg", "https://x/captura.jpg")
        assertEquals("https://x/arte1.jpg", Galeria.fundo(urls("arte", 2), "https://x/larga.jpg", "https://x/steam.jpg", robo))
        assertEquals("https://x/larga.jpg", Galeria.fundo(emptyList(), "https://x/larga.jpg", "https://x/steam.jpg", robo))
        assertEquals("https://x/steam.jpg", Galeria.fundo(emptyList(), null, "https://x/steam.jpg", robo))
        assertEquals("https://x/gameplay.jpg", Galeria.fundo(emptyList(), null, null, robo))
        assertNull(Galeria.fundo(emptyList(), null, null, emptyList()))
    }
}
