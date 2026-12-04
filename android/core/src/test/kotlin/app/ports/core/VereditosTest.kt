package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.time.Instant

class VereditosTest {
    private val agora = Instant.parse("2026-12-03T12:00:00Z").toEpochMilli()
    private val odin = Aparelho("Odin 2", sdk = 33, abis = listOf("arm64-v8a"), ramGb = 8)

    private fun calc(
        av: Avaliacao = Avaliacao.JOGAVEL,
        atualizadoEm: String? = "2026-10-01T00:00:00Z",
        req: Requisitos = Requisitos(),
        nota: Nota? = null,
        aparelho: Aparelho = odin,
    ) = Vereditos.calcular(av, atualizadoEm, req, aparelho, nota, agora)

    @Test fun `status vindo de fonte confiavel vira avaliacao`() {
        assertEquals(Avaliacao.JOGAVEL, Vereditos.avaliacao("playable", "curated"))
        assertEquals(Avaliacao.JOGAVEL, Vereditos.avaliacao("Playable", "auto"))
        assertEquals(Avaliacao.EM_PARTE, Vereditos.avaliacao("partial", "curated"))
        assertEquals(Avaliacao.EXPERIMENTAL, Vereditos.avaliacao("experimental", "auto"))
    }

    @Test fun `fonte github ou origem desconhecida nao avalia, nem status estranho`() {
        assertEquals(Avaliacao.NENHUMA, Vereditos.avaliacao("playable", "github-release"))
        assertEquals(Avaliacao.NENHUMA, Vereditos.avaliacao("playable", null))
        assertEquals(Avaliacao.NENHUMA, Vereditos.avaliacao("broken", "curated"))
        assertEquals(Avaliacao.NENHUMA, Vereditos.avaliacao(null, "curated"))
    }

    @Test fun `jogavel e recente vale a pena com o motivo do projeto`() {
        val v = calc()
        assertEquals(Nivel.VALE, v.nivel)
        assertEquals("Vale a pena", v.rotulo)
        assertEquals("O projeto diz que já dá para jogar.", v.motivo)
    }

    @Test fun `jogavel parada ha mais de 1 ano tem ressalvas`() {
        val v = calc(atualizadoEm = "2025-12-02T23:00:00Z")
        assertEquals(Nivel.RESSALVAS, v.nivel)
        assertEquals("Com ressalvas", v.rotulo)
        assertEquals("Jogável, mas parada há mais de 1 ano.", v.motivo)
    }

    @Test fun `exatamente 1 ano ainda nao e mais de 1 ano`() {
        assertEquals(Nivel.VALE, calc(atualizadoEm = "2025-12-03").nivel)
    }

    @Test fun `jogavel sem data conhecida nao e tratada como parada`() {
        assertEquals(Nivel.VALE, calc(atualizadoEm = null).nivel)
        assertEquals(Nivel.VALE, calc(atualizadoEm = "não é data").nivel)
    }

    @Test fun `parcial tem ressalvas e experimental e cedo`() {
        val parcial = calc(av = Avaliacao.EM_PARTE)
        assertEquals(Nivel.RESSALVAS, parcial.nivel)
        assertEquals("Já abre o jogo, mas ainda falta coisa.", parcial.motivo)

        val cedo = calc(av = Avaliacao.EXPERIMENTAL)
        assertEquals(Nivel.CEDO, cedo.nivel)
        assertEquals("Ainda é cedo", cedo.rotulo)
        assertEquals("Ainda é experimental.", cedo.motivo)
    }

    @Test fun `sem avaliacao diz que ninguem avaliou`() {
        val v = calc(av = Avaliacao.NENHUMA)
        assertEquals(Nivel.SEM_AVALIACAO, v.nivel)
        assertEquals("Sem avaliação", v.rotulo)
        assertEquals("Ninguém avaliou esta recomp ainda.", v.motivo)
    }

    @Test fun `nota do jogador manda sobre tudo`() {
        val ruim = Requisitos(minSdk = 40)
        assertEquals(Nivel.VALE, calc(nota = Nota.VALE, req = ruim, av = Avaliacao.NENHUMA).nivel)
        val meio = calc(nota = Nota.MEIO)
        assertEquals(Nivel.RESSALVAS, meio.nivel)
        assertEquals("Sua nota", meio.motivo)
        val nao = calc(nota = Nota.NAO, req = Requisitos(ramGb = 99))
        assertEquals(Nivel.NAO_VALE, nao.nivel)
        assertEquals("Não vale", nao.rotulo)
        assertEquals("Sua nota", nao.motivo)
    }

    @Test fun `android menor que o minimo nao roda, com o motivo`() {
        val v = calc(req = Requisitos(minSdk = 34))
        assertEquals(Nivel.NAO_RODA, v.nivel)
        assertEquals("Não roda aqui", v.rotulo)
        assertEquals("Precisa do Android 14, o seu é o 13.", v.motivo)
    }

    @Test fun `processador diferente nao roda, e lista vazia aceita qualquer um`() {
        val v = calc(req = Requisitos(abis = listOf("x86_64")))
        assertEquals(Nivel.NAO_RODA, v.nivel)
        assertEquals("Feita para outro tipo de processador.", v.motivo)
        assertEquals(Nivel.VALE, calc(req = Requisitos(abis = listOf("x86_64", "arm64-v8a"))).nivel)
        assertEquals(Nivel.VALE, calc(req = Requisitos(abis = emptyList())).nivel)
    }

    @Test fun `memoria pedida acima da do aparelho pede mais, e e so aviso`() {
        val v = calc(req = Requisitos(ramGb = 12))
        assertEquals(Nivel.PEDE_MAIS, v.nivel)
        assertEquals("Pede 12 GB", v.rotulo)
        assertEquals("Pede 12 GB de memória, o seu tem 8.", v.motivo)
        assertEquals(Nivel.VALE, calc(req = Requisitos(ramGb = 8)).nivel)
    }

    @Test fun `memoria nao conferida nao gera aviso`() {
        assertEquals(Nivel.VALE, calc(req = Requisitos(ramGb = null)).nivel)
    }

    @Test fun `nao roda vem antes de pede mais`() {
        val v = calc(req = Requisitos(minSdk = 34, ramGb = 12))
        assertEquals(Nivel.NAO_RODA, v.nivel)
    }

    @Test fun `ramNominal arredonda pra cima na escala de memoria`() {
        val gib = 1024.0 * 1024 * 1024
        assertEquals(8, Vereditos.ramNominal((7.03 * gib).toLong()))
        assertEquals(12, Vereditos.ramNominal((11.2 * gib).toLong()))
        assertEquals(6, Vereditos.ramNominal((5.5 * gib).toLong()))
        assertEquals(16, Vereditos.ramNominal((15.1 * gib).toLong()))
        assertEquals(2, Vereditos.ramNominal(2 * gib.toLong()))
        assertEquals(24, Vereditos.ramNominal((30 * gib).toLong()))
        assertEquals(0, Vereditos.ramNominal(0L))
    }

    @Test fun `androids tem o nome de cada api`() {
        assertEquals("Android 10", Androids.nome(29))
        assertEquals("Android 11", Androids.nome(30))
        assertEquals("Android 12", Androids.nome(31))
        assertEquals("Android 12L", Androids.nome(32))
        assertEquals("Android 13", Androids.nome(33))
        assertEquals("Android 17", Androids.nome(37))
        assertEquals("Android (API 28)", Androids.nome(28))
        assertEquals("Android (API 38)", Androids.nome(38))
    }

    @Test fun `cada nivel tem o rotulo da tela`() {
        val rotulos = Nivel.values().associateWith { nivel ->
            when (nivel) {
                Nivel.VALE -> calc(nota = Nota.VALE)
                Nivel.RESSALVAS -> calc(nota = Nota.MEIO)
                Nivel.NAO_VALE -> calc(nota = Nota.NAO)
                Nivel.NAO_RODA -> calc(req = Requisitos(minSdk = 40))
                Nivel.PEDE_MAIS -> calc(req = Requisitos(ramGb = 12))
                Nivel.CEDO -> calc(av = Avaliacao.EXPERIMENTAL)
                Nivel.SEM_AVALIACAO -> calc(av = Avaliacao.NENHUMA)
            }.rotulo
        }
        assertEquals("Ainda é cedo", rotulos[Nivel.CEDO])
        assertEquals("Sem avaliação", rotulos[Nivel.SEM_AVALIACAO])
        assertEquals("Não roda aqui", rotulos[Nivel.NAO_RODA])
        assertEquals(7, rotulos.size)
        assertTrue(rotulos.values.all { it.isNotBlank() })
    }
}
