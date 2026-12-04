package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class OrdemDaCapaTest {
    private val escolhida = "https://e/escolhida.jpg"
    private val robo = "https://r/robo.jpg"
    private val sgdb = "https://s/sgdb.jpg"
    private val igdb = "https://i/igdb.jpg"

    @Test fun `a escolhida pelo jogador vence tudo`() {
        assertEquals(escolhida, OrdemDaCapa.escolher(escolhida, robo, false, sgdb, igdb))
        assertEquals(escolhida, OrdemDaCapa.escolher(escolhida, null, false, null, null))
    }

    @Test fun `sem escolha, a do robo certa vence as fontes de fora`() {
        assertEquals(robo, OrdemDaCapa.escolher(null, robo, false, sgdb, igdb))
    }

    @Test fun `robo com capa provisoria cede pro SteamGridDB e depois pro IGDB`() {
        assertEquals(sgdb, OrdemDaCapa.escolher(null, robo, true, sgdb, igdb))
        assertEquals(igdb, OrdemDaCapa.escolher(null, robo, true, null, igdb))
    }

    @Test fun `a provisoria so aparece quando nenhuma fonte achou`() {
        assertEquals(robo, OrdemDaCapa.escolher(null, robo, true, null, null))
    }

    @Test fun `sem nada, nulo`() {
        assertNull(OrdemDaCapa.escolher(null, null, false, null, null))
    }
}
