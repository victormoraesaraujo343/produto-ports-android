package app.ports.core

import java.text.Normalizer
import java.util.Locale

/** Um jogo na lista: os ports dele (fontes) e o que a capa mostra. */
data class JogoNaTela(val chave: String, val fontes: List<PortNaTela>, val principal: PortNaTela, val sugerida: PortNaTela)

object Jogos {
    private val diacriticos = Regex("\\p{Mn}+")
    private val naoLetraNumero = Regex("[^\\p{L}\\p{N}]+")

    /**
     * Chave do jogo: título sem parênteses, sem acento, minúsculo, só letras e dígitos separados por espaço.
     * "&" e "e" entre palavras viram "and" (Nuts & Bolts = Nuts and Bolts) e um "The" inicial sai, pra
     * que "The Legend of Zelda" e "Legend of Zelda" caiam no mesmo jogo. Números romanos ficam como estão.
     */
    fun chave(titulo: String): String = chaves.getOrPut(titulo) { calcularChave(titulo) }

    /** Os títulos são sempre os mesmos e a lista se refaz a cada mudança. */
    private val chaves = java.util.concurrent.ConcurrentHashMap<String, String>()

    private fun calcularChave(titulo: String): String {
        val juntado = Titulo.semParenteses(titulo).replace("&", " and ")
        val semAcento = diacriticos.replace(Normalizer.normalize(juntado, Normalizer.Form.NFD), "")
        val palavras = naoLetraNumero.replace(semAcento.lowercase(Locale.ROOT), " ").trim()
            .split(' ').filter { it.isNotEmpty() }
        val normalizadas = palavras.mapIndexed { i, p -> if (p == "e" && i in 1 until palavras.lastIndex) "and" else p }
        val semArtigo = if (normalizadas.size > 1 && normalizadas[0] == "the") normalizadas.drop(1) else normalizadas
        return semArtigo.joinToString(" ")
    }

    /**
     * Ordem de sugestão: o que funciona melhor aqui primeiro; depois testado, estrelas, data mais
     * nova e id. O selo vem antes do testado porque o jogador decide pelo que roda no aparelho dele.
     */
    internal val ordemDeSugestao: Comparator<PortNaTela> = compareBy<PortNaTela> { ordemDoSelo(it.selo) }
        .thenByDescending { it.port.testado }
        .thenByDescending { it.port.estrelas ?: -1 }
        .thenComparator { a, b -> dataMaisNovaPrimeiro(a.port.atualizadoEm, b.port.atualizadoEm) }
        .thenBy { it.port.id }

    /** Sem selo fica no meio: não se sabe. Faltar memória vale menos do que ser experimental. */
    fun ordemDoSelo(s: Selo?): Int = when (s?.situacao) {
        Situacao.FUNCIONA -> 0
        Situacao.DEVE_FUNCIONAR -> 1
        Situacao.EM_PARTE -> if (s.quem == Quem.APARELHO) 5 else 2
        null -> 3
        Situacao.EXPERIMENTAL -> 4
        Situacao.NAO_FUNCIONA -> 6
    }

    /** Data ISO mais nova primeiro; sem data vai pro fim. */
    private fun dataMaisNovaPrimeiro(a: String?, b: String?): Int = when {
        a == b -> 0
        a == null -> 1
        b == null -> -1
        else -> b.compareTo(a)
    }

    /** A fonte que a tela sugere: a primeira pela ordem de sugestão. */
    fun sugerida(fontes: List<PortNaTela>): PortNaTela = fontes.sortedWith(ordemDeSugestao).first()

    /**
     * Um jogo é nome e ano: Most Wanted de 2005 e de 2012 são dois. Separa os ports de mesmo nome
     * pelo ano; sem ano nenhum, pela família do console. O sufixo não depende da ordem da lista.
     */
    private class Identidades(ports: List<Port>) {
        /** O primeiro ano de cada jogo; um ano a mais é o mesmo jogo lançado em outra região. */
        private val jogos: List<Int> = ports.mapNotNull { it.ano }.distinct().sorted().fold(emptyList()) { l, a -> if (l.isNotEmpty() && a - l.last() <= 1) l else l + a }
        private val familias: List<String> = ports.filter { it.ano == null }.mapNotNull { familiaDe(it.plataforma) }.distinct().sorted()

        fun sufixo(p: Port): String {
            val ano = p.ano
            if (ano != null) return jogos.last { it <= ano }.let { if (it == jogos.first()) "" else "|$it" }
            val familia = familiaDe(p.plataforma)
            return when {
                // nome que o robô já marcou como ambíguo, ou mais de um jogo possível: não se chuta
                jogos.size > 1 || (jogos.isNotEmpty() && p.mesmoNome.isNotEmpty()) -> "|?"
                jogos.size == 1 && (familia == null || familia == "1") -> ""
                familia == null || familia == familias.first() && jogos.isEmpty() -> ""
                else -> "|f$familia"
            }
        }
    }

    /**
     * No Switch e no Switch 2, um nome repetido costuma ser um remake (Star Fox, Link's Awakening).
     * Os demais consoles contam como uma família só; PC e Outros não têm família.
     */
    private fun familiaDe(plataforma: String): String? = when (plataforma) {
        "PC", Plataformas.OUTROS, "" -> null
        "Nintendo Switch", "Switch" -> "2"
        "Switch 2" -> "3"
        else -> "1"
    }

    /**
     * Agrupa os ports por jogo, mantendo a ordem de primeira aparição (a lista já vem A–Z).
     * `principal` é uma fonte instalada (a de uso mais recente); sem instalada, a que baixa; sem nenhuma, a sugerida.
     */
    fun agrupar(lista: List<PortNaTela>, usoRecente: (String) -> Long = { 0L }): List<JogoNaTela> {
        val porChave = LinkedHashMap<String, MutableList<PortNaTela>>()
        val identidades = lista.groupBy { chave(it.port.titulo) }.mapValues { (_, mesmos) -> Identidades(mesmos.map { it.port }) }
        for (p in lista) {
            val titulo = chave(p.port.titulo)
            porChave.getOrPut(titulo + identidades.getValue(titulo).sufixo(p.port)) { mutableListOf() }.add(p)
        }
        return porChave.map { (chave, grupo) ->
            val fontes = grupo.sortedWith(ordemDeSugestao)
            val sugerida = sugerida(grupo)
            val candidatas = fontes.filter { it.versaoInstalada != null }
                .ifEmpty { fontes.filter { it.estado == Estado.BAIXANDO } }
                .ifEmpty { listOf(sugerida) }
            val principal = candidatas.sortedByDescending { usoRecente(it.port.id) }.first()
            JogoNaTela(chave, fontes, principal, sugerida)
        }
    }
}
