package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNotNull
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class PastaDoJogoTest {
    @Test fun `aceita a pasta propria de um jogo e le onde fica o progresso`() {
        listOf("nfsu2", "BioShock/game", "jogos/ForzaHorizon2", "NieR Automata").forEach { assertNotNull(it, PastaDoJogo.de(it, null)) }
        assertEquals(Progresso.NO_PORT, PastaDoJogo.de("a", "port")!!.progresso)
        assertEquals(Progresso.NA_PASTA, PastaDoJogo.de("a", "folder")!!.progresso)
        assertEquals(Progresso.EM_OUTRO_LUGAR, PastaDoJogo.de("a", "elsewhere")!!.progresso)
        assertNull(PastaDoJogo.de("a", "talvez")!!.progresso)
    }

    @Test fun `nunca aceita a raiz, um desvio ou uma pasta da pessoa`() {
        listOf(null, "", "/", "/sdcard/nfsu2", "..", "a/../b", "Download", "downloads", "Android", "Android/data/x", "DCIM", "jogos", "ROMs", ".oculta", "a//b", "primary:nfsu2", "a/b/c/d").forEach { assertNull("$it", PastaDoJogo.de(it, null)) }
    }

    @Test fun `so e a mesma pasta se o Android devolver exatamente ela`() {
        val p = PastaDoJogo.de("BioShock/game", null)!!
        assertTrue(p.eEsta("primary:BioShock/game")); assertTrue("cartão SD", p.eEsta("1A2B-3C4D:bioshock/game/"))
        listOf("primary:BioShock", "primary:", "primary", "primary:BioShock/game/x", "primary:game", "").forEach { assertFalse(it, p.eEsta(it)) }
    }
}
