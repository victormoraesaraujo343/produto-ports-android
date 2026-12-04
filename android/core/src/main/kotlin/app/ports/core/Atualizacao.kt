package app.ports.core

/** Decide se a release mais nova é mesmo uma atualização do que está instalado. */
object Atualizacao {
    /**
     * O número do APK (`versionCode`) é a melhor pista, mas muitos ports deixam ele parado em 1.
     * Por isso, quando foi o launcher que instalou, vale também a tag guardada na hora, e só se a
     * release for mais nova: o robô roda uma vez por dia e pode estar atrás do que já foi instalado.
     * Versão menor que a instalada nunca é atualização: o Android recusaria.
     */
    fun existe(codigoInstalado: Long, codigoNovo: Long?, tagInstalada: String?, tagNova: String?, dataInstalada: String? = null, dataNova: String? = null): Boolean {
        if (codigoNovo != null && codigoNovo != codigoInstalado) return codigoNovo > codigoInstalado
        if (tagInstalada == null || tagNova == null || tagInstalada == tagNova) return false
        return dataInstalada == null || dataNova == null || maisNova(dataNova, dataInstalada)
    }

    /** Datas ISO em UTC, como as do GitHub: a ordem do texto é a do tempo. */
    fun maisNova(a: String?, b: String?): Boolean = a.orEmpty() > b.orEmpty()
}
