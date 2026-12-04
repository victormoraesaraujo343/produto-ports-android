package app.ports.core

/**
 * Galeria e fundo de uma recomp (#2). Ordem da galeria: artes oficiais do IGDB (até 2), gameplay e
 * capturas do robô, screenshots oficiais do IGDB; sem repetir e no máximo [MAXIMA].
 */
object Galeria {
    /** Limite da galeria num lugar só: a UI e os testes leem daqui. */
    const val MAXIMA = 10
    const val ARTES_MAXIMAS = 2

    /**
     * `artes`: artes de paisagem do IGDB, da mais larga pra menor. `robo`: gameplay (na frente) e capturas do robô.
     * `telas`: screenshots do IGDB.
     */
    fun montar(artes: List<String>, robo: List<String>, telas: List<String>): List<String> =
        (artes.take(ARTES_MAXIMAS) + robo + telas).distinct().take(MAXIMA)

    /** A arte mais larga; sem ela, o primeiro item do robô (gameplay antes das capturas). */
    fun fundo(artes: List<String>, robo: List<String>): String? = artes.firstOrNull() ?: robo.firstOrNull()
}
