package app.ports.core

/** Qual capa a recomp mostra (#12, #13). Função pura pra ficar testável. */
object OrdemDaCapa {
    /**
     * Ordem: escolhida pelo jogador > capa do robô certa > SteamGridDB > IGDB > capa provisória do robô
     * (de outro console, só enquanto nenhuma fonte achou a do próprio console).
     */
    fun escolher(escolhida: String?, robo: String?, roboProvisoria: Boolean, steamGridDb: String?, igdb: String?): String? =
        escolhida ?: robo?.takeUnless { roboProvisoria } ?: steamGridDb ?: igdb ?: robo
}
