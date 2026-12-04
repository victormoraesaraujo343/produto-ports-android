package app.ports.core

import java.text.Normalizer
import java.util.Locale

/**
 * Busca da tela de Ports e Descobrir. Acento, caixa e pontuação não contam
 * ("pokemon" acha "Pokémon", "banjo kaz" acha "Banjo-Kazooie"); cada palavra
 * digitada tem que ser começo de alguma palavra dos campos.
 */
object Busca {
    private val marcas = Regex("\\p{Mn}+")
    private val naoLetraNumero = Regex("[^\\p{L}\\p{N}]+")

    /**
     * Os itens que casam, com os que começam pelo texto (no primeiro campo)
     * na frente. Dentro de cada grupo, a ordem da lista. Texto vazio devolve a lista.
     */
    fun <T> filtrar(texto: String, itens: List<T>, campos: (T) -> List<String>): List<T> {
        val consulta = normalizar(texto)
        if (consulta.isEmpty()) return itens
        val palavras = consulta.split(' ')
        return itens.mapNotNull { item ->
            val textos = campos(item).map(::normalizar)
            val todas = textos.flatMap { it.split(' ') }.filter { it.isNotEmpty() }
            if (palavras.all { p -> todas.any { it.startsWith(p) } }) {
                item to (textos.firstOrNull()?.startsWith(consulta) == true)
            } else {
                null
            }
        }.sortedByDescending { it.second }.map { it.first }
    }

    /** Minúsculas, sem acento, só letras e números separados por um espaço. */
    private fun normalizar(texto: String): String {
        val semAcento = marcas.replace(Normalizer.normalize(texto, Normalizer.Form.NFD), "")
        return naoLetraNumero.replace(semAcento.lowercase(Locale.ROOT), " ").trim()
    }
}
