package app.ports.core

/** Arte larga e logo de um jogo, achados a partir do que já se sabe dele. */
class Artes(val fundo: String?, val logo: String?) {
    companion object {
        private val naSteam = Regex("""/steam/apps/(\d+)/library_600x900""")

        /** Quem tem a capa da biblioteca da Steam tem também a arte larga e, quase sempre, o logo. */
        fun daSteam(capa: String?): Artes? = capa?.let(naSteam::find)?.groupValues?.get(1)?.let { id ->
            val base = "https://cdn.cloudflare.steamstatic.com/steam/apps/$id"
            Artes("$base/library_hero.jpg", "$base/logo.png")
        }

        private val chaveDoSteamGrid = Regex("(?<![0-9a-zA-Z])[0-9a-fA-F]{32}(?![0-9a-zA-Z])")

        /** A chave do SteamGridDB dentro de um texto colado ou da página do site. */
        fun chaveEm(texto: String): String? = chaveDoSteamGrid.find(texto)?.value?.lowercase()
    }
}
