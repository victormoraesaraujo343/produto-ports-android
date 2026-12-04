package app.ports.core

/** Formato da mídia do console, pra desenhar a capa (cartucho, cartão ou disco). */
enum class Forma { CARTUCHO, CARTAO, DISCO }

object Formas {
    /** Consoles de cartucho, pelo nome da tela (`Plataformas.nome`). */
    private val cartuchos = setOf(
        "nintendo 64", "super nintendo", "nes", "game boy", "game boy color", "game boy advance", "mega drive", "arcade",
    )

    /** Portáteis e consoles de cartão. Switch aparece com e sem "Nintendo" por causa de `Plataformas`. */
    private val cartoes = setOf(
        "nintendo switch", "switch", "switch 2", "nintendo ds", "ds", "nintendo 3ds", "3ds", "psp", "vita", "ps vita",
    )

    /** Matizes estáveis pra capa sem arte; a lista é fixa pra que o mesmo jogo tenha sempre a mesma cor. */
    private val tons = listOf(15, 55, 85, 130, 150, 190, 220, 235, 255, 300, 330)

    /** Forma pelo nome da plataforma; o que não está nas listas (disco) é o padrão. Aceita também o id. */
    fun de(plataforma: String): Forma {
        val nome = Plataformas.nome(plataforma).lowercase()
        return when {
            nome in cartuchos -> Forma.CARTUCHO
            nome in cartoes -> Forma.CARTAO
            else -> Forma.DISCO
        }
    }

    /** Matiz (graus) estável pela chave, com o mesmo hash da `Paleta`. */
    fun tom(chave: String): Int = tons[Paleta.hash(chave) % tons.size]
}
