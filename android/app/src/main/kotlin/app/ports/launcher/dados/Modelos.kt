package app.ports.launcher.dados

import android.content.Intent
import app.ports.core.PortNaTela
import app.ports.core.Requisitos

/** O que as telas recebem do Repositorio. */
sealed interface EstadoCatalogo {
    data object Carregando : EstadoCatalogo

    /** `doCache`: a lista veio do arquivo salvo ou da cópia embutida (sem rede agora ou ainda válida). */
    data class Pronto(
        val ports: List<PortNaTela>,
        val apps: List<AppNaTela>,
        val atualizadoEm: String?,
        val doCache: Boolean,
    ) : EstadoCatalogo

    data class Erro(val mensagem: String) : EstadoCatalogo
}

sealed interface ResultadoInstalacao {
    /** O download acabou e a instalação foi entregue ao sistema. O resultado chega depois. */
    data object Iniciado : ResultadoInstalacao
    data object Cancelado : ResultadoInstalacao

    /** Falta liberar "instalar apps desconhecidos" pro app. `intent` abre essa tela. */
    data class PrecisaPermissao(val intent: Intent) : ResultadoInstalacao
    data class Falhou(val mensagem: String) : ResultadoInstalacao
}

/** Uma release do GitHub, com o APK que bate com o padrão do port. */
data class Release(
    val tag: String,
    val apkUrl: String,
    val tamanhoBytes: Long,
    val publicadoEm: String?,
    val versao: String? = null,
    val codigo: Long? = null,
)

/** O que o robô descobriu lendo o APK de um port (`android.json`). */
class InfoAndroid(val pacote: String?, val requisitos: Requisitos, val release: Release?, val capturas: List<String>, val capa: String? = null, val gameplay: List<String> = emptyList(), val ano: Int? = null, val mesmoNome: List<Int> = emptyList())

/** App que roda vários jogos (Peanuts Native e afins), como vem do `android.json`. */
class AppVarios(
    val id: String,
    val nome: String,
    val repo: String?,
    val pagina: String,
    val plataforma: String,
    val info: InfoAndroid,
    val classe: String?,
    val extra: String?,
    val jogos: List<JogoDoApp>,
)

class JogoDoApp(val id: String, val nome: String, val avaliacao: String?, val capa: String?, val ano: Int?, val mesmoNome: List<Int>)

/** O app de vários jogos pronto pra tela. `jogos` são as recomps sintéticas dele. */
data class AppNaTela(
    val id: String,
    val nome: String,
    val plataforma: String,
    val pagina: String,
    val instalavel: Boolean,
    val instalado: Boolean,
    val atualizar: Boolean,
    val progresso: Int?,
    val tamanho: String,
    val jogos: List<PortNaTela>,
)
