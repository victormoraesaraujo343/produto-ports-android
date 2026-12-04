package app.ports.core

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class CapaDoAnoTest {
    private val mostWanted = listOf("Need for Speed: Most Wanted" to 2012, "Need for Speed: Most Wanted" to 2005, "Need for Speed: Carbon" to 2006)
    private fun achar(consulta: String, lista: List<Pair<String, Int?>>, ano: Int?, ambiguo: Boolean = false) =
        Casamento.melhorDoAno(consulta, lista, ano, ambiguo, { it.first }, { it.second })?.second

    @Test fun `com o ano, vem o jogo certo mesmo sendo o segundo da lista`() = assertEquals(2005, achar("Need for Speed Most Wanted", mostWanted, 2005))
    @Test fun `ano que nao existe na lista nao pega outro`() = assertNull(achar("Need for Speed Most Wanted", mostWanted, 1999))
    @Test fun `sem ano e com dois jogos iguais, nenhum`() = assertNull(achar("Need for Speed Most Wanted", mostWanted, null))
    @Test fun `sem ano e com um so, ele`() = assertEquals(2006, achar("Need for Speed Carbon", mostWanted, null))
    @Test fun `nome marcado como ambiguo, nenhum`() = assertNull(achar("Marathon", listOf("Marathon" to 2026), null, ambiguo = true))
    @Test fun `lancamento em outra regiao no ano seguinte serve`() = assertEquals(1999, achar("Silent Hill", listOf("Silent Hill" to 1999), 1998))
}
