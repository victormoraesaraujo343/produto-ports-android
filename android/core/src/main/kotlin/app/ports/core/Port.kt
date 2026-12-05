package app.ports.core

/** Uma recomp: uma entrada do `ports-catalogue` com o que o `android.json` sabe dela. */
data class Port(
    val id: String,
    val titulo: String,
    val nomePort: String,
    val plataforma: String,
    val repo: String,
    val descricao: String,
    val tamanho: String,
    val versaoMaisNova: String?,
    val pacote: String?,
    /** Vem do robô ou, se ele não achou, do SteamGridDB. */
    val capaUrl: String? = null,
    /** Regex do APK no GitHub (`assets.android.pattern`). */
    val padraoApk: String? = null,
    /** Canal das releases: `latest` ou `prerelease`. */
    val canal: String = "latest",
    val estrelas: Int? = null,
    /** Feito com IA (`aiFlag` do catálogo, marcado pelo awesome-decomp-games). Ausente é falso. */
    val aiFlag: Boolean = false,
    /** Testado no catálogo (`tested`) ou curado (`source == "curated"`). */
    val testado: Boolean = false,
    /** Data (ISO) da última atividade: `stats.pushedAt`, trocada pela da release quando ela é conhecida. */
    val atualizadoEm: String? = null,
    /** O que a recomp pede (`minSdk`, ABIs, memória conferida); vazio quando o APK ainda não foi lido. */
    val requisitos: Requisitos = Requisitos(),
    /** Quanto a jogabilidade foi verificada (vira o selo, ver `Selos`). */
    val avaliacao: Avaliacao = Avaliacao.NENHUMA,
    /** Preenchido quando a recomp roda dentro de um app de vários jogos (ex.: Peanuts Native). */
    val appMulti: AppMulti? = null,
    /** Capturas do jogo, em ordem; o app limita quantas mostra. */
    val capturas: List<String> = emptyList(),
    /** Ano do jogo original. Nulo quando não se sabe. */
    val ano: Int? = null,
    /** Anos dos jogos de mesmo nome, quando não deu pra saber de qual deles é esta recomp. */
    val mesmoNome: List<Int> = emptyList(),
    /** Imagem de fundo, na ordem de `Galeria.fundo`. */
    val fundo: String? = null,
    /** O fundo é arte feita pra isso, e não gameplay. */
    val fundoOficial: Boolean = false,
    /** O nome do jogo como ele é desenhado, em fundo transparente (Steam ou SteamGridDB). */
    val logo: String? = null,
    /** Onde ficam os arquivos do jogo, quando o projeto diz. */
    val pasta: PastaDoJogo? = null,
)

/** Jogo que roda dentro de um app de vários jogos. `jogoId` é o `title_id` que o app recebe pra abrir o jogo. */
data class AppMulti(val id: String, val nome: String, val pagina: String, val jogoId: String, val classe: String?, val extra: String?)

/** O que se lista na tela: o port e o estado já calculado. `selo` é nulo quando ninguém disse se funciona; `aviso` é o que convém saber antes. */
data class PortNaTela(
    val port: Port,
    val estado: Estado,
    val versaoInstalada: String?,
    val progresso: Int? = null,
    val selo: Selo? = null,
    val aviso: String? = null,
)

/** Ports de VR (Meta Quest) não rodam num portátil: ficam de fora de todas as listas. */
object Vr {
    private val marca = Regex("""\b(VR|Meta Quest|Quest \d)\b""", RegexOption.IGNORE_CASE)

    fun ehVr(titulo: String): Boolean = marca.containsMatchIn(titulo)
}

/** Emulador não é recomp: sai de todas as listas. Quem diz "sem emulador" fica. */
object Emulador {
    private val fala = Regex("""\bemulator\b""", RegexOption.IGNORE_CASE)
    private val nega = Regex("""\b(no|not an?|without( an?)?|isn't an?|never an?)\s+emulat""", RegexOption.IGNORE_CASE)

    fun eh(descricao: String): Boolean = fala.containsMatchIn(descricao) && !nega.containsMatchIn(descricao)
}

