package app.ports.launcher.dados

import android.content.Context
import android.content.Intent
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import app.ports.core.PastaDoJogo
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext

/**
 * As pastas dos jogos, pelo acesso a pastas do Android: o jogador confirma cada pasta (ou a pasta Ports,
 * que vale pra todas as de dentro) na tela do sistema, e o app só alcança essas. Não pede acesso a todos os arquivos.
 *
 * Um acesso é sempre um endereço de documento dentro de uma árvore liberada: a própria pasta, ou uma
 * pasta de dentro da Ports.
 */
class Pastas(private val contexto: Context) {
    private val resolver = contexto.contentResolver

    /** O pedido, já aberto na pasta certa (ou na raiz, se ela ainda não existe). */
    fun pedido(p: PastaDoJogo): Intent = pedido(p.caminho)

    fun pedido(caminho: String?): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(AUTORIDADE, "primary:${caminho.orEmpty()}"))

    /** Guarda o acesso dado e devolve o endereço da pasta. Nulo se a escolhida não é a do jogo: com essa não se faz nada. */
    fun recebida(uri: Uri, p: PastaDoJogo): Uri? {
        if (!serve(uri, p)) return null
        if (runCatching { resolver.takePersistableUriPermission(uri, MODO) }.isFailure) return null
        return DocumentsContract.buildDocumentUriUsingTree(uri, DocumentsContract.getTreeDocumentId(uri))
    }

    /**
     * Qualquer pasta própria de jogo (nunca a raiz nem as da pessoa): guarda o acesso e devolve o caminho,
     * ex.: `Ports` ou `nfsu2`. Nulo se não serve.
     */
    fun escolhida(uri: Uri): String? {
        if (uri.authority != AUTORIDADE || !DocumentsContract.isTreeUri(uri)) return null
        val caminho = DocumentsContract.getTreeDocumentId(uri).substringAfter(':', "").trim('/')
        if (PastaDoJogo.de(caminho, null) == null) return null
        return caminho.takeIf { runCatching { resolver.takePersistableUriPermission(uri, MODO) }.isSuccess }
    }

    /** O acesso a essa pasta, se ela existe: dado a ela mesma ou a uma pasta acima (a Ports). */
    suspend fun acesso(p: PastaDoJogo): Uri? = withContext(Dispatchers.IO) {
        resolver.persistedUriPermissions.asSequence().filter { it.isWritePermission && it.uri.authority == AUTORIDADE && DocumentsContract.isTreeUri(it.uri) }.mapNotNull { perm ->
            val arvore = DocumentsContract.getTreeDocumentId(perm.uri)
            val volume = arvore.substringBefore(':'); val base = arvore.substringAfter(':', "").trim('/')
            when {
                p.eEsta(arvore) -> DocumentsContract.buildDocumentUriUsingTree(perm.uri, arvore)
                base.isNotEmpty() && p.caminho.startsWith("$base/", ignoreCase = true) -> DocumentsContract.buildDocumentUriUsingTree(perm.uri, "$volume:$base/${p.caminho.substring(base.length + 1)}")
                else -> null
            }
        }.firstOrNull { existe(it) }
    }

    /** Cria `nome` dentro da pasta `acima` (já liberada). Se já existe, usa a que está lá. Devolve o caminho. */
    suspend fun criar(acima: Uri, nome: String): String? = withContext(Dispatchers.IO) {
        runCatching {
            val id = DocumentsContract.getDocumentId(acima)
            val ja = resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(acima, id), arrayOf(Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE), null, null, null)!!.use { c ->
                var achou = false; while (c.moveToNext()) if (c.getString(0).equals(nome, ignoreCase = true) && c.getString(1) == Document.MIME_TYPE_DIR) achou = true; achou
            }
            if (!ja) DocumentsContract.createDocument(resolver, acima, Document.MIME_TYPE_DIR, nome) ?: return@runCatching null
            id.substringAfter(':', "").trim('/') + "/" + nome
        }.getOrNull()
    }

    /** Soma dos arquivos. Nulo se não deu pra ler. */
    suspend fun tamanho(acesso: Uri): Long? = withContext(Dispatchers.IO) {
        val ctx = coroutineContext
        runCatching {
            var total = 0L
            val fila = ArrayDeque(listOf(DocumentsContract.getDocumentId(acesso)))
            while (fila.isNotEmpty()) {
                ctx.ensureActive()
                resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(acesso, fila.removeLast()), arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE), null, null, null)!!.use { c ->
                    while (c.moveToNext()) if (c.getString(1) == Document.MIME_TYPE_DIR) fila.add(c.getString(0)) else total += c.getLong(2)
                }
            }
            total
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
    }

    /** Apaga a pasta inteira. Confere de novo qual é, na hora. A pasta Ports nunca sai: só a do jogo. */
    suspend fun apagar(acesso: Uri, p: PastaDoJogo): Boolean = withContext(Dispatchers.IO) {
        if (!serve(acesso, p)) return@withContext false
        val ok = runCatching { DocumentsContract.deleteDocument(resolver, acesso) }.getOrDefault(false)
        // o acesso dado à própria pasta já não serve; o da Ports continua valendo pras outras
        val arvore = DocumentsContract.getTreeDocumentId(acesso)
        if (ok && p.eEsta(arvore)) runCatching { resolver.releasePersistableUriPermission(DocumentsContract.buildTreeDocumentUri(AUTORIDADE, arvore), MODO) }
        ok
    }

    private fun alvo(uri: Uri) = runCatching { DocumentsContract.getDocumentId(uri) }.getOrElse { DocumentsContract.getTreeDocumentId(uri) }
    private fun serve(uri: Uri, p: PastaDoJogo) = uri.authority == AUTORIDADE && DocumentsContract.isTreeUri(uri) && p.eEsta(alvo(uri))
    private fun existe(acesso: Uri) = runCatching { resolver.query(acesso, arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.moveToFirst() } == true }.getOrDefault(false)

    private companion object {
        const val AUTORIDADE = "com.android.externalstorage.documents"
        const val MODO = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
