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
 * A pasta dos arquivos de um jogo, pelo acesso a pastas do Android: o jogador a confirma na tela do
 * sistema, e o app só alcança aquela. Não pede acesso a todos os arquivos.
 */
class Pastas(private val contexto: Context) {
    private val resolver = contexto.contentResolver

    /** O pedido, já aberto na pasta certa. */
    fun pedido(p: PastaDoJogo): Intent = Intent(Intent.ACTION_OPEN_DOCUMENT_TREE)
        .putExtra(DocumentsContract.EXTRA_INITIAL_URI, DocumentsContract.buildDocumentUri(AUTORIDADE, "primary:${p.caminho}"))

    /** Guarda o acesso dado. Falso se a pasta escolhida não é a do jogo: com essa não se faz nada. */
    fun recebida(uri: Uri, p: PastaDoJogo): Boolean {
        if (!serve(uri, p)) return false
        return runCatching { resolver.takePersistableUriPermission(uri, MODO) }.isSuccess
    }

    /** O acesso que o jogador já deu a essa pasta, se ela ainda existe. */
    suspend fun acesso(p: PastaDoJogo): Uri? = withContext(Dispatchers.IO) {
        resolver.persistedUriPermissions.filter { it.isWritePermission && serve(it.uri, p) }.map { it.uri }.firstOrNull { existe(it) }
    }

    /** Soma dos arquivos. Nulo se não deu pra ler. */
    suspend fun tamanho(arvore: Uri): Long? = withContext(Dispatchers.IO) {
        val ctx = coroutineContext
        runCatching {
            var total = 0L
            val fila = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(arvore)))
            while (fila.isNotEmpty()) {
                ctx.ensureActive()
                resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(arvore, fila.removeLast()), arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_SIZE), null, null, null)!!.use { c ->
                    while (c.moveToNext()) if (c.getString(1) == Document.MIME_TYPE_DIR) fila.add(c.getString(0)) else total += c.getLong(2)
                }
            }
            total
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
    }

    /**
     * Os caminhos dentro da pasta, até `fundura` níveis, pastas com "/" no fim. Para em [LIMITE] itens:
     * pra conferir os arquivos do jogo (#7) não precisa ler um disco inteiro. Nulo se não deu pra ler.
     */
    suspend fun listar(arvore: Uri, fundura: Int): List<String>? = withContext(Dispatchers.IO) {
        val ctx = coroutineContext
        runCatching {
            val achados = ArrayList<String>()
            val fila = ArrayDeque(listOf(DocumentsContract.getTreeDocumentId(arvore) to ""))
            while (fila.isNotEmpty() && achados.size < LIMITE) {
                ctx.ensureActive()
                val (doc, antes) = fila.removeFirst()
                resolver.query(DocumentsContract.buildChildDocumentsUriUsingTree(arvore, doc), arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_MIME_TYPE, Document.COLUMN_DISPLAY_NAME), null, null, null)!!.use { c ->
                    while (c.moveToNext()) {
                        val caminho = antes + c.getString(2)
                        if (c.getString(1) == Document.MIME_TYPE_DIR) { achados += "$caminho/"; if (caminho.count { it == '/' } + 1 < fundura) fila.add(c.getString(0) to "$caminho/") } else achados += caminho
                    }
                }
            }
            achados
        }.onFailure { if (it is kotlinx.coroutines.CancellationException) throw it }.getOrNull()
    }

    /** Apaga a pasta inteira. Confere de novo qual é, na hora. */
    suspend fun apagar(arvore: Uri, p: PastaDoJogo): Boolean = withContext(Dispatchers.IO) {
        if (!serve(arvore, p)) return@withContext false
        val ok = runCatching { DocumentsContract.deleteDocument(resolver, documento(arvore)) }.getOrDefault(false)
        if (ok) runCatching { resolver.releasePersistableUriPermission(arvore, MODO) }
        ok
    }

    private fun documento(arvore: Uri) = DocumentsContract.buildDocumentUriUsingTree(arvore, DocumentsContract.getTreeDocumentId(arvore))
    private fun serve(uri: Uri, p: PastaDoJogo) = uri.authority == AUTORIDADE && DocumentsContract.isTreeUri(uri) && p.eEsta(DocumentsContract.getTreeDocumentId(uri))
    private fun existe(arvore: Uri) = runCatching { resolver.query(documento(arvore), arrayOf(Document.COLUMN_DOCUMENT_ID), null, null, null)?.use { it.moveToFirst() } == true }.getOrDefault(false)

    private companion object {
        const val AUTORIDADE = "com.android.externalstorage.documents"
        const val LIMITE = 5000
        const val MODO = Intent.FLAG_GRANT_READ_URI_PERMISSION or Intent.FLAG_GRANT_WRITE_URI_PERMISSION
    }
}
