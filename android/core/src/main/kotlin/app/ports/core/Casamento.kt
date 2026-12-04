package app.ports.core

import java.text.Normalizer
import java.util.Locale

/**
 * Diz se um nome devolvido pelo SteamGridDB é o jogo que buscamos. A busca
 * do SteamGridDB devolve jogos parecidos; sem essa conta, o primeiro acerto
 * vira capa de outro jogo (era o caso do Pokémon Gold/Silver/Crystal).
 */
object Casamento {
    private const val LIMITE_JACCARD = 0.6
    private val pontuacao = Regex("[^\\p{L}\\p{N}\\s]")
    private val marcas = Regex("\\p{Mn}+")
    private val espacos = Regex("\\s+")

    /** Minúsculas, sem acento, sem pontuação e com espaços únicos. "&" vira "and", como no título "Nuts & Bolts". */
    fun normalizar(texto: String): String {
        val semAcento = marcas.replace(Normalizer.normalize(texto.replace("&", " and "), Normalizer.Form.NFD), "")
        return espacos.replace(pontuacao.replace(semAcento.lowercase(Locale.ROOT), " "), " ").trim()
    }

    /**
     * Nota de 0 a 1 se `nome` é o jogo de `consulta`, ou nulo se não é. A
     * consulta vale inteira ou pela primeira parte (antes de " / "), porque
     * "Pokemon Gold / Silver / Crystal" é, na prática, o Pokémon Gold.
     *
     * - Nomes iguais depois de normalizar: 1.
     * - O nome do SteamGridDB tem palavras a mais que a consulta ("Real Steel"
     *   e "Real Steel World Robot Boxing"): 0,9 mais a parte de Jaccard. Decisão:
     *   é o mesmo jogo, só com o subtítulo oficial, e um nome exato sempre vence.
     * - A consulta tem palavras a mais que o nome ("Banjo-Kazooie: Nuts & Bolts"
     *   e "Banjo-Kazooie"): recusado. O subtítulo é o que diferencia os jogos.
     * - Senão, Jaccard sobre as palavras, aceito a partir de 0,6.
     */
    fun pontuar(consulta: String, nome: String): Double? {
        val alvo = normalizar(nome)
        if (alvo.isEmpty()) return null
        return listOf(consulta, consulta.substringBefore(" / "))
            .map(::normalizar)
            .filter { it.isNotEmpty() }
            .distinct()
            .mapNotNull { notaUma(it, alvo) }
            .maxOrNull()
    }

    /** O item de maior nota que passa. Empate fica com o primeiro da lista. */
    fun <T> melhor(consulta: String, itens: List<T>, nome: (T) -> String): T? {
        var escolhido: T? = null
        var nota = -1.0
        for (item in itens) {
            val n = pontuar(consulta, nome(item)) ?: continue
            if (n > nota) {
                nota = n
                escolhido = item
            }
        }
        return escolhido
    }

    /**
     * Como [melhor], mas conferindo o ano, porque remake costuma ter o nome do original.
     * Com ano: só serve quem saiu nele (ou um ano ao lado). Sem ano: só serve se não houver
     * dois jogos de anos diferentes com a mesma nota. Na dúvida, nulo: sem capa é melhor que capa errada.
     */
    fun <T> melhorDoAno(consulta: String, itens: List<T>, ano: Int?, ambiguo: Boolean, nome: (T) -> String, anoDe: (T) -> Int?): T? {
        if (ano != null) return melhor(consulta, itens.filter { i -> anoDe(i)?.let { it in ano - 1..ano + 1 } == true }, nome)
        if (ambiguo) return null
        val escolhido = melhor(consulta, itens, nome) ?: return null
        val nota = pontuar(consulta, nome(escolhido))
        val anos = itens.filter { pontuar(consulta, nome(it)) == nota }.mapNotNull(anoDe)
        return escolhido.takeIf { anos.isEmpty() || anos.max() - anos.min() <= 1 }
    }

    private fun notaUma(a: String, b: String): Double? {
        if (a == b) return 1.0
        val ta = a.split(" ").toSet()
        val tb = b.split(" ").toSet()
        val jaccard = ta.intersect(tb).size.toDouble() / ta.union(tb).size
        return when {
            " $a ".contains(" $b ") -> null
            " $b ".contains(" $a ") -> 0.9 + 0.1 * jaccard
            jaccard >= LIMITE_JACCARD -> jaccard
            else -> null
        }
    }
}
