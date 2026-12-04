package app.ports.core

/** Decide se a release mais nova é mesmo uma atualização do que está instalado. */
object Atualizacao {
    /**
     * O número do APK (`versionCode`) é a melhor pista, mas muitos ports deixam ele parado em 1.
     * Por isso, quando foi o launcher que instalou, vale também a tag guardada na hora.
     * Versão menor que a instalada nunca é atualização: o Android recusaria.
     */
    fun existe(codigoInstalado: Long, codigoNovo: Long?, tagInstalada: String?, tagNova: String?): Boolean {
        if (codigoNovo != null && codigoNovo < codigoInstalado) return false
        if (codigoNovo != null && codigoNovo > codigoInstalado) return true
        return tagInstalada != null && tagNova != null && tagInstalada != tagNova
    }
}
