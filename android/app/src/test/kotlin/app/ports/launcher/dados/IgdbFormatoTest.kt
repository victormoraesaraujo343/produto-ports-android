package app.ports.launcher.dados

import org.json.JSONObject
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Assert.fail
import org.junit.Test

class IgdbFormatoTest {
    private val resposta = """
        [
          {
            "id": 1942, "name": "Banjo-Kazooie", "first_release_date": 911865600,
            "platforms": [4],
            "cover": { "image_id": "co1abc" },
            "artworks": [
              { "image_id": "ar_retrato", "width": 1000, "height": 1500 },
              { "image_id": "ar_largo", "width": 1920, "height": 1080 },
              { "image_id": "ar_medio", "width": 1600, "height": 900 }
            ],
            "screenshots": [ { "image_id": "sc1" }, { "image_id": "sc2" } ]
          },
          { "id": 77, "name": "Sem capa e sem data" },
          { "id": 78, "name": "Antigo", "first_release_date": -31536000, "cover": { "image_id": "old1" } },
          { "id": 79, "name": "Capa estranha", "cover": { "image_id": "../x" }, "artworks": [ { "image_id": "ok", "width": 5, "height": 10 } ] },
          { "name": "Sem id" },
          { "id": 80 }
        ]
    """.trimIndent()

    private val jogos get() = IgdbFormato.lista(resposta)

    @Test fun `busca escapa aspas e barras no nome`() {
        val consulta = IgdbFormato.busca("Zelda \"Ocarina\" \\ teste")
        assertTrue(consulta.startsWith("search \"Zelda \\\"Ocarina\\\" \\\\ teste\";"))
        assertTrue(consulta.endsWith("limit 25;"))
        assertTrue(consulta.contains("fields name,first_release_date,platforms,cover.image_id,artworks.image_id,artworks.width,artworks.height,screenshots.image_id;"))
    }

    @Test fun `escapar nao mexe em nome comum`() {
        assertEquals("Banjo-Kazooie: Nuts and Bolts", IgdbFormato.escapar("Banjo-Kazooie: Nuts and Bolts"))
    }

    @Test fun `imagem monta o endereco do tamanho pedido e recusa id estranho`() {
        assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big_2x/co1abc.jpg", IgdbFormato.imagem("co1abc", "t_cover_big_2x"))
        assertNull(IgdbFormato.imagem("../x", "t_1080p"))
        assertNull(IgdbFormato.imagem("", "t_1080p"))
        assertNull(IgdbFormato.imagem(null, "t_1080p"))
    }

    @Test fun `le o jogo com capa, artes e telas`() {
        val banjo = jogos.first { it.id == 1942L }
        assertEquals("Banjo-Kazooie", banjo.nome)
        assertEquals(1998, banjo.ano)
        assertEquals(listOf(4), banjo.plataformas)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big_2x/co1abc.jpg", banjo.capa)
        assertEquals(3, banjo.artes.size)
        assertEquals(listOf("https://images.igdb.com/igdb/image/upload/t_720p/sc1.jpg", "https://images.igdb.com/igdb/image/upload/t_720p/sc2.jpg"), banjo.telas)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_1080p/ar_largo.jpg", banjo.artes.first { it.largura == 1920 }.url)
    }

    @Test fun `artes de paisagem saem da mais larga pra menor e sem retrato`() {
        val banjo = jogos.first { it.id == 1942L }
        assertEquals(
            listOf("https://images.igdb.com/igdb/image/upload/t_1080p/ar_largo.jpg", "https://images.igdb.com/igdb/image/upload/t_1080p/ar_medio.jpg"),
            banjo.artesDePaisagem,
        )
        assertFalse(banjo.artesDePaisagem.any { it.contains("ar_retrato") })
    }

    @Test fun `jogo sem capa, sem data e sem artes ainda e jogo`() {
        val semCapa = jogos.first { it.id == 77L }
        assertEquals("Sem capa e sem data", semCapa.nome)
        assertNull(semCapa.capa)
        assertNull(semCapa.ano)
        assertTrue(semCapa.artes.isEmpty())
        assertTrue(semCapa.telas.isEmpty())
        assertTrue(semCapa.plataformas.isEmpty())
    }

    @Test fun `data negativa e de antes de 1970 e vira o ano certo`() {
        val antigo = jogos.first { it.id == 78L }
        assertEquals(1969, antigo.ano)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big_2x/old1.jpg", antigo.capa)
    }

    @Test fun `artwork de retrato nao vira fundo e id estranho nao vira endereco`() {
        val estranho = jogos.first { it.id == 79L }
        assertNull(estranho.capa)
        assertEquals(1, estranho.artes.size)
        assertTrue(estranho.artesDePaisagem.isEmpty())
    }

    @Test fun `entradas sem id ou sem nome sao descartadas`() {
        assertEquals(listOf(1942L, 77L, 78L, 79L), jogos.map { it.id })
    }

    @Test fun `resposta que nao e lista falha`() {
        try {
            IgdbFormato.lista("{\"erro\": true}")
            fail("devia falhar")
        } catch (_: org.json.JSONException) {
        }
    }

    @Test fun `o jogo lido do cache tem o mesmo conteudo`() {
        val o = JSONObject(
            """{"id": 5, "name": "Prey", "first_release_date": 1154563200, "cover": {"image_id": "p1"}}""",
        )
        val j = IgdbFormato.jogo(o)!!
        assertEquals(2006, j.ano)
        assertEquals("https://images.igdb.com/igdb/image/upload/t_cover_big_2x/p1.jpg", j.capa)
    }
}
