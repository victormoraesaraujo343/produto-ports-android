package app.ports.core

/** Formato da mídia do console, pra desenhar a capa (cartucho, cartão ou disco). */
enum class Forma { CARTUCHO, CARTAO, DISCO }

object Formas {
    /** Consoles de cartucho, pelo nome da tela (`Plataformas.nome`). */
    private val cartuchos = setOf(
        "nintendo 64", "super nintendo", "nes", "game boy", "game boy color", "game boy advance", "mega drive", "arcade",
    )

    /** Consoles de disco: o jogo aparece como um CD na capinha. */
    private val discos = setOf(
        "playstation", "playstation 2", "playstation 3", "playstation 4", "gamecube", "wii", "wii u", "dreamcast", "saturn", "xbox", "xbox 360",
    )

    /** Matizes estáveis pra capa sem arte; a lista é fixa pra que o mesmo jogo tenha sempre a mesma cor. */
    private val tons = listOf(15, 55, 85, 130, 150, 190, 220, 235, 255, 300, 330)

    /** Forma pelo nome da plataforma ou pelo id. Switch, portáteis, PC e o que não se conhece usam o cartão, o cartucho de hoje. */
    fun de(plataforma: String): Forma {
        val nome = Plataformas.nome(plataforma).lowercase()
        return when {
            nome in cartuchos -> Forma.CARTUCHO
            nome in discos -> Forma.DISCO
            else -> Forma.CARTAO
        }
    }

    /** Matiz (graus) estável pela chave, com o mesmo hash da `Paleta`. */
    fun tom(chave: String): Int = tons[Paleta.hash(chave) % tons.size]
}
