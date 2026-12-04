package app.ports.launcher.dados

import android.content.Context
import android.content.pm.PackageManager
import java.io.File

/**
 * O que está instalado. O nome do pacote vem do catálogo ou, no que o launcher
 * instalou, do próprio APK. `dono` diz qual recomp ocupa o pacote: forks usam
 * o mesmo nome de pacote do original, e só um deles pode estar no aparelho.
 */
class Pacotes(contexto: Context) {
    class Instalado(val versao: String, val codigo: Long, val bytes: Long)

    private val prefs = contexto.getSharedPreferences("pacotes", Context.MODE_PRIVATE)
    private val pm = contexto.packageManager

    fun pacoteDe(repo: String): String? = prefs.getString(repo, null)
    fun donoDe(pacote: String): String? = prefs.getString("dono:$pacote", null)
    fun tagDe(pacote: String): String? = prefs.getString("tag:$pacote", null)

    /** Guardado só quando o sistema confirma a instalação. */
    fun gravar(repo: String, pacote: String, dono: String, tag: String) {
        prefs.edit().putString(repo, pacote).putString("dono:$pacote", dono).putString("tag:$pacote", tag).apply()
    }

    fun esquecer(pacote: String) = prefs.edit().remove("dono:$pacote").remove("tag:$pacote").apply()

    /** A lista inteira é redesenhada várias vezes por segundo num download: só pergunta ao sistema quando algo muda. */
    private val memoria = java.util.concurrent.ConcurrentHashMap<String, Any>()
    fun mudou() = memoria.clear()

    fun instalado(pacote: String): Instalado? = memoria.getOrPut(pacote) { consultar(pacote) ?: NADA } as? Instalado

    private fun consultar(pacote: String): Instalado? = try {
        val i = pm.getPackageInfo(pacote, 0)
        val app = i.applicationInfo
        val arquivos = listOfNotNull(app?.sourceDir) + app?.splitSourceDirs.orEmpty()
        Instalado(i.versionName ?: "?", i.longVersionCode, arquivos.sumOf { File(it).length() })
    } catch (_: PackageManager.NameNotFoundException) {
        null
    }

    private companion object { val NADA = Any() }
}
