package app.ports.launcher.dados

import org.junit.Assert.assertEquals
import org.junit.Test

class ChaveDaBuscaTest {
    @Test fun `o ano separa os jogos de mesmo nome`() {
        assertEquals("Need for Speed: Most Wanted|2005", chaveDaBusca("Need for Speed: Most Wanted (2005)", 2005, false))
        assertEquals("Need for Speed: Most Wanted|2012", chaveDaBusca("Need for Speed: Most Wanted", 2012, false))
    }

    @Test fun `sem ano e ambiguo marca com interrogacao, sem ambiguo so o nome limpo`() {
        assertEquals("Prey|?", chaveDaBusca("Prey", null, true))
        assertEquals("Pokémon Gold", chaveDaBusca("Pokémon Gold (USA)", null, false))
        assertEquals("Prey", chaveDaBusca("Prey", null, false))
    }
}
