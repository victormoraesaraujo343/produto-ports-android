package app.ports.launcher.dados

import android.content.Context
import android.content.SharedPreferences
import android.security.keystore.KeyGenParameterSpec
import android.security.keystore.KeyProperties
import android.util.Base64
import java.security.KeyStore
import java.util.concurrent.ConcurrentHashMap
import javax.crypto.Cipher
import javax.crypto.KeyGenerator
import javax.crypto.SecretKey
import javax.crypto.spec.GCMParameterSpec

/**
 * As chaves das fontes de capa (SteamGridDB, IGDB), cifradas com uma chave do Android Keystore, que
 * não sai do aparelho. O arquivo "acessos" fica fora do backup (`res/xml/backup.xml`).
 */
class Cofre(ctx: Context) {
    private val prefs = ctx.getSharedPreferences("acessos", Context.MODE_PRIVATE)
    /** A tela pergunta se há chave a cada desenho: decifra uma vez só. */
    private val lidas = ConcurrentHashMap<String, String>()

    /** Vazio quando não há, ou quando o que está guardado não abre mais (aparelho restaurado). */
    fun ler(nome: String): String = lidas.getOrPut(nome) { runCatching { decifrar(prefs.getString(nome, null) ?: return@runCatching "") }.getOrDefault("") }

    /** Vazio apaga. */
    fun guardar(nome: String, valor: String) {
        val v = valor.trim()
        if (v.isEmpty()) prefs.edit().remove(nome).apply() else prefs.edit().putString(nome, cifrar(v)).apply()
        lidas[nome] = v
    }

    /** Traz as chaves que versões antigas deixaram em texto puro. A antiga só é apagada depois de a cifrada abrir certo. */
    fun trazerDe(antigo: SharedPreferences, nomes: List<String>) = nomes.forEach { nome ->
        val v = antigo.getString(nome, null)?.trim() ?: return@forEach
        runCatching {
            if (v.isNotEmpty() && !prefs.contains(nome)) {
                val c = cifrar(v)
                check(decifrar(c) == v && prefs.edit().putString(nome, c).commit())
            }
            antigo.edit().remove(nome).apply()
        }.onFailure { lidas[nome] = v } // sem Keystore agora: vale a antiga, e tenta de novo na próxima
    }

    private fun cifrar(v: String): String {
        val c = Cipher.getInstance(CIFRA).apply { init(Cipher.ENCRYPT_MODE, chave()) }
        val cifrado = c.doFinal(v.toByteArray())
        return Base64.encodeToString(c.iv + cifrado, Base64.NO_WRAP)
    }

    private fun decifrar(guardado: String): String {
        val b = Base64.decode(guardado, Base64.NO_WRAP)
        val c = Cipher.getInstance(CIFRA).apply { init(Cipher.DECRYPT_MODE, chave(), GCMParameterSpec(128, b, 0, 12)) }
        return String(c.doFinal(b, 12, b.size - 12))
    }

    private fun chave(): SecretKey {
        val ks = KeyStore.getInstance("AndroidKeyStore").apply { load(null) }
        (ks.getKey(NOME, null) as? SecretKey)?.let { return it }
        return KeyGenerator.getInstance(KeyProperties.KEY_ALGORITHM_AES, "AndroidKeyStore").apply {
            init(KeyGenParameterSpec.Builder(NOME, KeyProperties.PURPOSE_ENCRYPT or KeyProperties.PURPOSE_DECRYPT).setBlockModes(KeyProperties.BLOCK_MODE_GCM).setEncryptionPaddings(KeyProperties.ENCRYPTION_PADDING_NONE).build())
        }.generateKey()
    }

    companion object {
        const val STEAMGRID = "steamgriddb"
        const val IGDB_ID = "igdbId"
        const val IGDB_SEGREDO = "igdbSegredo"
        private const val CIFRA = "AES/GCM/NoPadding"
        private const val NOME = "acessos"
    }
}
