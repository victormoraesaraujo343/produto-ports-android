package app.ports.core

/** O que a conferência da pasta do jogo achou. */
sealed interface Conferido {
    /** Tudo o que o projeto pede está lá. */
    data object Pronto : Conferido
    /** A pasta existe e não tem nada. */
    data object Vazia : Conferido
    /** Tem arquivos, mas o projeto não diz quais conferir. */
    data object TemArquivos : Conferido
    /** `faltam`: o que o projeto pede e não está. `umDe`: alternativas, quando nenhuma está inteira. */
    data class Falta(val faltam: List<String>, val umDe: List<List<String>>) : Conferido
}

/**
 * Confere a pasta do jogo contra o que o projeto pede (#7). `achados` são os caminhos dentro dela,
 * pastas com "/" no fim. O armazenamento do Android não diferencia maiúsculas, então aqui também não.
 */
object Conferencia {
    fun conferir(pasta: PastaDoJogo, achados: Collection<String>): Conferido {
        if (achados.isEmpty()) return Conferido.Vazia
        if (!pasta.conferivel) return Conferido.TemArquivos
        val tem = achados.map { it.lowercase() }
        val faltam = pasta.precisa.filterNot { existe(it, tem) }
        val alguma = pasta.algumDe.isEmpty() || pasta.algumDe.any { l -> l.all { existe(it, tem) } }
        return if (faltam.isEmpty() && alguma) Conferido.Pronto else Conferido.Falta(faltam, if (alguma) emptyList() else pasta.algumDe)
    }

    /** "X/" é pasta; sem barra, arquivo. "*" vale qualquer nome dentro do mesmo nível. */
    fun existe(pedido: String, achados: Collection<String>): Boolean {
        val pasta = pedido.endsWith("/")
        val molde = Regex(pedido.trimEnd('/').lowercase().split('*').joinToString("[^/]*") { Regex.escape(it) } + if (pasta) "/" else "")
        return achados.any { molde.matches(it) }
    }

    /** Como mostrar um item na tela: "*.iso" vira "um arquivo .iso"; "NFS/", "a pasta NFS". */
    fun nome(pedido: String): String = when {
        pedido.endsWith("/") -> "a pasta ${pedido.trimEnd('/')}"
        pedido.startsWith("*.") && '/' !in pedido -> "um arquivo ${pedido.drop(1)}"
        pedido.contains('*') -> pedido.replace("*", "…")
        else -> pedido
    }
}
