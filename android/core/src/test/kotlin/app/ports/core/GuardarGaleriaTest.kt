package app.ports.core

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class GuardarGaleriaTest {
    @Test fun `so guarda quando todas as fontes responderam`() {
        assertTrue(GuardarGaleria.deve(listOf(true, true)))
    }

    @Test fun `uma fonte que falhou impede de guardar`() {
        assertFalse(GuardarGaleria.deve(listOf(true, false)))
        assertFalse(GuardarGaleria.deve(listOf(false)))
    }

    @Test fun `sem fonte nenhuma nao guarda`() {
        assertFalse(GuardarGaleria.deve(emptyList()))
    }
}
