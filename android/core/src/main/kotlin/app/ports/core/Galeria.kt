package app.ports.core

/**
 * Galeria de uma recomp (#2). Ordem: artes oficiais do IGDB (até 2), gameplay e capturas do robô,
 * screenshots oficiais do IGDB e, no fim, a arte larga do SteamGridDB; sem repetir e no máximo [MAXIMA].
 */
object Galeria {
    /** Limite da galeria num lugar só: a UI e os testes leem daqui. */
    const val MAXIMA = 10
    const val ARTES_MAXIMAS = 2

    /**
     * `artes`: artes de paisagem do IGDB, da mais larga pra menor. `robo`: gameplay (na frente) e capturas do robô.
     * `telas`: screenshots do IGDB. `larga`: a arte do SteamGridDB.
     */
    fun montar(artes: List<String>, robo: List<String>, telas: List<String>, larga: String? = null): List<String> =
        (artes.take(ARTES_MAXIMAS) + robo + telas + listOfNotNull(larga)).distinct().take(MAXIMA)

    /** A imagem atrás da tela: arte do IGDB, arte larga do SteamGridDB, a da Steam e, por último, gameplay. */
    fun fundo(artes: List<String>, larga: String?, daSteam: String?, robo: List<String>): String? = artes.firstOrNull() ?: larga ?: daSteam ?: robo.firstOrNull()
}
