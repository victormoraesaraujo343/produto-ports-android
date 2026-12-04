package app.ports.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class AtualizacaoTest {
    @Test fun `codigo maior e atualizacao, mesmo sem saber a tag`() = assertTrue(Atualizacao.existe(5, 6, null, "v6"))
    @Test fun `codigo menor nunca e`() = assertFalse(Atualizacao.existe(6, 5, "v6", "v7"))
    @Test fun `codigo parado usa a tag guardada`() = assertTrue(Atualizacao.existe(1, 1, "v1.0", "v1.1"))
    @Test fun `codigo e tag iguais nao e`() = assertFalse(Atualizacao.existe(1, 1, "v1.1", "v1.1"))
    @Test fun `instalado por fora com codigo igual nao promete nada`() = assertFalse(Atualizacao.existe(1, 1, null, "v1.1"))
    @Test fun `robo atrasado nao manda de volta pra versao anterior`() =
        assertFalse(Atualizacao.existe(1, 1, "v1.1", "v1.0", "2026-12-03T10:00:00Z", "2026-11-20T10:00:00Z"))
    @Test fun `release mais nova com numero parado e atualizacao`() =
        assertTrue(Atualizacao.existe(1, 1, "v1.0", "v1.1", "2026-11-20T10:00:00Z", "2026-12-03T10:00:00Z"))
    @Test fun `sem codigo novo, so a tag decide`() = assertTrue(Atualizacao.existe(3, null, "v3", "v4"))
}
