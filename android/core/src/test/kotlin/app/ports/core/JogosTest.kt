package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test

class JogosTest {
    private fun porta(
        id: String,
        titulo: String = id,
        estrelas: Int? = null,
        testado: Boolean = false,
        atualizadoEm: String? = null,
        nivel: Nivel? = null,
    ) = PortNaTela(
        Port(
            id = id, titulo = titulo, logo = "", nomePort = "", tipo = "", plataforma = "PC", repo = "",
            descricao = "", arquivoQueServe = "", tamanho = "", versaoMaisNova = null, pacote = null, cores = null,
            estrelas = estrelas, testado = testado, atualizadoEm = atualizadoEm,
        ),
        Estado.DISPONIVEL,
        null,
        veredito = nivel?.let { Veredito(it, "", "") },
    )

    private fun instalada(p: PortNaTela) = p.copy(estado = Estado.PRONTO, versaoInstalada = "1.0")

    @Test fun `parenteses e pontuacao nao mudam a chave`() {
        assertEquals(Jogos.chave("Perfect Dark"), Jogos.chave("Perfect Dark (Perfect Dark Port [Android])"))
        assertEquals(Jogos.chave("Need for Speed Carbon"), Jogos.chave("Need for Speed: Carbon"))
    }

    @Test fun `acento e caixa nao mudam a chave`() {
        assertEquals(Jogos.chave("Pokemon Gold"), Jogos.chave("Pokémon GOLD"))
    }

    @Test fun `jogos diferentes continuam diferentes`() {
        assertTrue(Jogos.chave("Mario Kart 64 (SpaghettiKart)") != Jogos.chave("Mario Kart Wii"))
        assertEquals("mario kart 64", Jogos.chave("Mario Kart 64 (SpaghettiKart)"))
    }

    @Test fun `testado vence estrelas`() {
        val a = porta("a", estrelas = 100)
        val b = porta("b", estrelas = 1, testado = true)
        assertEquals("b", Jogos.sugerida(listOf(a, b)).port.id)
    }

    @Test fun `estrelas vencem a data`() {
        val a = porta("a", estrelas = 10, atualizadoEm = "2020-01-01T00:00:00Z")
        val b = porta("b", estrelas = 5, atualizadoEm = "2026-01-01T00:00:00Z")
        assertEquals("a", Jogos.sugerida(listOf(b, a)).port.id)
    }

    @Test fun `data vence a falta de data`() {
        val a = porta("a", atualizadoEm = "2024-01-01T00:00:00Z")
        val b = porta("b")
        assertEquals("a", Jogos.sugerida(listOf(b, a)).port.id)
    }

    @Test fun `fonte unica vira o jogo com ela como sugerida e principal`() {
        val unica = porta("a", titulo = "Sonic")
        val jogo = Jogos.agrupar(listOf(unica)).single()
        assertEquals(listOf(unica), jogo.fontes)
        assertEquals(unica, jogo.sugerida)
        assertEquals(unica, jogo.principal)
    }

    @Test fun `principal e a instalada mesmo quando nao e a sugerida`() {
        val sugerida = porta("a", titulo = "Doom", testado = true)
        val instalada = instalada(porta("b", titulo = "Doom (Port)"))
        val jogo = Jogos.agrupar(listOf(sugerida, instalada)).single()
        assertEquals("a", jogo.sugerida.port.id)
        assertEquals("b", jogo.principal.port.id)
        assertEquals("a", jogo.fontes.first().port.id)
    }

    @Test fun `com duas instaladas vence a de uso mais recente`() {
        val a = instalada(porta("a", titulo = "Doom", testado = true))
        val b = instalada(porta("b", titulo = "Doom"))
        val uso = mapOf("a" to 100L, "b" to 500L)
        val jogo = Jogos.agrupar(listOf(a, b)) { uso[it] ?: 0L }.single()
        assertEquals("b", jogo.principal.port.id)
    }

    @Test fun `sem instalada a principal e a que baixa, depois a sugerida`() {
        val sugerida = porta("a", titulo = "Doom", testado = true)
        val baixando = porta("b", titulo = "Doom").copy(estado = Estado.BAIXANDO, progresso = 40)
        assertEquals("b", Jogos.agrupar(listOf(sugerida, baixando)).single().principal.port.id)
        assertEquals("a", Jogos.agrupar(listOf(sugerida, porta("b", titulo = "Doom"))).single().principal.port.id)
    }

    @Test fun `a ordem dos jogos segue a primeira aparicao`() {
        val lista = listOf(
            porta("z1", titulo = "Ancient Game"),
            porta("m1", titulo = "Mario Kart"),
            porta("z2", titulo = "Ancient Game (Port)"),
            porta("m2", titulo = "Zelda"),
        )
        val jogos = Jogos.agrupar(lista)
        assertEquals(listOf("ancient game", "mario kart", "zelda"), jogos.map { it.chave })
        assertEquals(listOf("z1", "z2"), jogos[0].fontes.map { it.port.id }.sorted())
    }

    @Test fun `titulos com e sem The, com & ou and, com e, agrupam juntos`() {
        assertEquals(Jogos.chave("The Legend of Zelda: Ocarina of Time"), Jogos.chave("Legend of Zelda Ocarina of Time"))
        assertEquals(Jogos.chave("Banjo-Kazooie: Nuts & Bolts"), Jogos.chave("Banjo-Kazooie Nuts and Bolts"))
        assertEquals(Jogos.chave("Sonic e Knuckles"), Jogos.chave("Sonic and Knuckles"))
        assertEquals("the", Jogos.chave("The"))
    }

    @Test fun `numeros romanos nao sao trocados e jogos diferentes continuam diferentes`() {
        assertEquals("final fantasy vii", Jogos.chave("Final Fantasy VII"))
        assertTrue(Jogos.chave("Perfect Dark") != Jogos.chave("Perfect Dark Zero"))
        assertTrue(Jogos.chave("Final Fantasy VII") != Jogos.chave("Final Fantasy VIII"))
    }

    @Test fun `o melhor veredito vem antes de testado e estrelas`() {
        val naoRoda = porta("a", estrelas = 999, testado = true, nivel = Nivel.NAO_RODA)
        val vale = porta("b")
        assertEquals("b", Jogos.sugerida(listOf(naoRoda, vale)).port.id)
    }

    @Test fun `a ordem de veredito e vale, ressalvas, sem avaliacao, cedo, pede mais, nao vale, nao roda`() {
        val ordem = listOf(Nivel.VALE, Nivel.RESSALVAS, null, Nivel.CEDO, Nivel.PEDE_MAIS, Nivel.NAO_VALE, Nivel.NAO_RODA)
        val embaralhados = ordem.reversed().mapIndexed { i, n -> porta("p$i", nivel = n) }
        val ordenados = embaralhados.sortedWith(Jogos.ordemDeSugestao).map { it.veredito?.nivel }
        assertEquals(ordem, ordenados)
    }

    @Test fun `sem veredito conta como sem avaliacao, antes de cedo`() {
        val semVeredito = porta("a", titulo = "Doom")
        val cedo = porta("b", titulo = "Doom", nivel = Nivel.CEDO, testado = true)
        assertEquals("a", Jogos.sugerida(listOf(cedo, semVeredito)).port.id)
    }

    @Test fun `dentro do mesmo veredito continua valendo testado`() {
        val a = porta("a", titulo = "Doom", nivel = Nivel.VALE, estrelas = 100)
        val b = porta("b", titulo = "Doom", nivel = Nivel.VALE, testado = true)
        assertEquals("b", Jogos.sugerida(listOf(a, b)).port.id)
    }

    private fun no(id: String, titulo: String, plataforma: String) = porta(id, titulo).let { it.copy(port = it.port.copy(plataforma = plataforma)) }

    @Test fun `mesmo nome no Super Nintendo e no Switch 2 sao dois jogos`() {
        val jogos = Jogos.agrupar(listOf(no("a", "Star Fox", "Super Nintendo"), no("b", "Star Fox", "Switch 2")))
        assertEquals(listOf(listOf("a"), listOf("b")), jogos.map { j -> j.fontes.map { it.port.id } })
        assertEquals(2, jogos.map { it.chave }.toSet().size)
    }

    @Test fun `port de PC se junta ao console, e o classico tem preferencia`() {
        val jogos = Jogos.agrupar(listOf(no("sw", "Zelda", "Nintendo Switch"), no("pc", "Zelda", "PC"), no("gb", "Zelda", "Game Boy")))
        assertEquals(setOf("gb", "pc"), jogos.first { j -> j.fontes.any { it.port.id == "gb" } }.fontes.map { it.port.id }.toSet())
        assertEquals(1, Jogos.agrupar(listOf(no("sw", "Dead Cells", "Nintendo Switch"), no("o", "Dead Cells", "Outros"))).size)
    }

    @Test fun `consoles da mesma epoca continuam juntos`() =
        assertEquals(1, Jogos.agrupar(listOf(no("a", "Perfect Dark", "Nintendo 64"), no("b", "Perfect Dark", "Xbox 360"))).size)

    private fun doAno(id: String, titulo: String, ano: Int?, plataforma: String = "PC") = no(id, titulo, plataforma).let { it.copy(port = it.port.copy(ano = ano)) }

    @Test fun `mesmo nome em anos diferentes sao jogos diferentes`() {
        val jogos = Jogos.agrupar(listOf(doAno("a", "Need for Speed: Most Wanted", 2005), doAno("b", "Need for Speed: Most Wanted", 2012), doAno("c", "Need for Speed Most Wanted", 2005, "Xbox")))
        assertEquals(setOf(setOf("a", "c"), setOf("b")), jogos.map { j -> j.fontes.map { it.port.id }.toSet() }.toSet())
        assertEquals(2, jogos.map { it.chave }.toSet().size)
    }

    @Test fun `um ano de diferenca e o mesmo jogo lancado em outra regiao`() =
        assertEquals(1, Jogos.agrupar(listOf(doAno("a", "Banjo", 1998), doAno("b", "Banjo", 1999))).size)

    @Test fun `sem ano, fica com o jogo se so houver um`() =
        assertEquals(1, Jogos.agrupar(listOf(doAno("a", "Mafia", 2002), doAno("b", "Mafia", null))).size)

    @Test fun `sem ano e com mais de um jogo possivel, nao se junta a nenhum`() {
        val jogos = Jogos.agrupar(listOf(doAno("a", "Prey", 2006), doAno("b", "Prey", 2017), doAno("c", "Prey", null)))
        assertEquals(3, jogos.size)
        assertEquals(3, jogos.map { it.chave }.toSet().size)
    }

    @Test fun `a ordem da lista nao muda a chave`() {
        val l = listOf(doAno("a", "Prey", 2006), doAno("b", "Prey", 2017))
        assertEquals(Jogos.agrupar(l).associate { it.principal.port.id to it.chave }, Jogos.agrupar(l.reversed()).associate { it.principal.port.id to it.chave })
    }
}
