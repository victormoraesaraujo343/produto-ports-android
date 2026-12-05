package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class SelosTest {
    private val odin = Aparelho("Odin 2", sdk = 33, abis = listOf("arm64-v8a"), ramGb = 8)
    private fun calc(av: Avaliacao = Avaliacao.JOGAVEL, req: Requisitos = Requisitos(), nota: Nota? = null) = Selos.calcular(av, req, odin, nota)

    @Test fun `status vindo de fonte confiavel vira avaliacao`() {
        assertEquals(Avaliacao.JOGAVEL, Selos.avaliacao("playable", "curated"))
        assertEquals(Avaliacao.JOGAVEL, Selos.avaliacao("Playable", "auto"))
        assertEquals(Avaliacao.EM_PARTE, Selos.avaliacao("partial", "curated"))
        assertEquals(Avaliacao.EXPERIMENTAL, Selos.avaliacao("experimental", "auto"))
    }

    @Test fun `fonte github ou origem desconhecida nao avalia, nem status estranho`() {
        assertEquals(Avaliacao.NENHUMA, Selos.avaliacao("playable", "github-release"))
        assertEquals(Avaliacao.NENHUMA, Selos.avaliacao("playable", null))
        assertEquals(Avaliacao.NENHUMA, Selos.avaliacao("broken", "curated"))
        assertEquals(Avaliacao.NENHUMA, Selos.avaliacao(null, "curated"))
    }

    @Test fun `o que o projeto diz vira o selo, com quem falou`() {
        assertEquals(Selo(Situacao.DEVE_FUNCIONAR, Quem.PROJETO), calc())
        assertEquals(Selo(Situacao.EM_PARTE, Quem.PROJETO), calc(av = Avaliacao.EM_PARTE))
        assertEquals(Selo(Situacao.EXPERIMENTAL, Quem.PROJETO), calc(av = Avaliacao.EXPERIMENTAL))
        assertEquals("Segundo o projeto", Quem.PROJETO.texto)
    }

    @Test fun `sem informacao, sem selo`() = assertNull(calc(av = Avaliacao.NENHUMA))

    @Test fun `a nota do jogador manda sobre tudo, e so ela diz Funciona`() {
        val ruim = Requisitos(minSdk = 40)
        assertEquals(Selo(Situacao.FUNCIONA, Quem.VOCE), calc(nota = Nota.FUNCIONOU, req = ruim, av = Avaliacao.NENHUMA))
        assertEquals(Selo(Situacao.EM_PARTE, Quem.VOCE), calc(nota = Nota.EM_PARTE))
        assertEquals(Selo(Situacao.NAO_FUNCIONA, Quem.VOCE), calc(nota = Nota.NAO_FUNCIONOU))
        assertTrue(Avaliacao.entries.none { calc(av = it)?.situacao == Situacao.FUNCIONA })
    }

    @Test fun `as notas dadas antes da troca de nomes continuam valendo`() {
        assertEquals(Nota.FUNCIONOU, Nota.de("VALE")); assertEquals(Nota.EM_PARTE, Nota.de("MEIO")); assertEquals(Nota.NAO_FUNCIONOU, Nota.de("NAO"))
        Nota.entries.forEach { assertEquals(it, Nota.de(it.name)) }
        assertNull(Nota.de(null)); assertNull(Nota.de("outra"))
    }

    @Test fun `o aparelho que nao atende impede, com o motivo`() {
        val android = calc(req = Requisitos(minSdk = 34))!!
        assertEquals(Situacao.NAO_FUNCIONA, android.situacao); assertEquals("Precisa do Android 14, o seu é o 13.", android.motivo); assertTrue(android.impede)
        val chip = calc(req = Requisitos(abis = listOf("x86_64")))!!
        assertEquals("Feita para outro tipo de processador.", chip.motivo); assertTrue(chip.impede)
        assertEquals(Situacao.DEVE_FUNCIONAR, calc(req = Requisitos(abis = listOf("x86_64", "arm64-v8a")))!!.situacao)
        assertTrue("vale mesmo sem avaliação", calc(av = Avaliacao.NENHUMA, req = Requisitos(minSdk = 34))!!.impede)
    }

    @Test fun `nota ruim do jogador nao impede de abrir nem de instalar`() = assertFalse(calc(nota = Nota.NAO_FUNCIONOU)!!.impede)

    @Test fun `memoria de menos tira o Deve funcionar, mas nao impede`() {
        val s = calc(req = Requisitos(ramGb = 12))!!
        assertEquals(Selo(Situacao.EM_PARTE, Quem.APARELHO, "Pede 12 GB de memória, o seu tem 8."), s); assertFalse(s.impede)
        assertEquals(Situacao.DEVE_FUNCIONAR, calc(req = Requisitos(ramGb = 8))!!.situacao)
        assertEquals(Situacao.EXPERIMENTAL, calc(av = Avaliacao.EXPERIMENTAL, req = Requisitos(ramGb = 12))!!.situacao)
        assertNull("memória não é informação de funcionamento", calc(av = Avaliacao.NENHUMA, req = Requisitos(ramGb = 12)))
        assertEquals("Pede 12 GB de memória, o seu tem 8.", Selos.avisoDeMemoria(Requisitos(ramGb = 12), odin)); assertNull(Selos.avisoDeMemoria(Requisitos(), odin))
    }

    @Test fun `ramNominal arredonda pra cima na escala de memoria`() {
        val gib = 1024.0 * 1024 * 1024
        assertEquals(8, Selos.ramNominal((7.03 * gib).toLong()))
        assertEquals(12, Selos.ramNominal((11.2 * gib).toLong()))
        assertEquals(6, Selos.ramNominal((5.5 * gib).toLong()))
        assertEquals(16, Selos.ramNominal((15.1 * gib).toLong()))
        assertEquals(2, Selos.ramNominal(2 * gib.toLong()))
        assertEquals(24, Selos.ramNominal((30 * gib).toLong()))
        assertEquals(0, Selos.ramNominal(0L))
    }

    @Test fun `androids tem o nome de cada api`() {
        assertEquals("Android 10", Androids.nome(29))
        assertEquals("Android 12L", Androids.nome(32))
        assertEquals("Android 17", Androids.nome(37))
        assertEquals("Android (API 28)", Androids.nome(28))
    }
}
