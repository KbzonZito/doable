package dev.martinvergara.tareas.vault

import android.content.ContentResolver
import android.net.Uri
import android.provider.DocumentsContract
import android.provider.DocumentsContract.Document
import java.io.FileNotFoundException

/** A Markdown file of the vault. [path] is relative to the vault root, with `/`. */
data class VaultFile(val path: String, val documentId: String, val lastModified: Long, val size: Long)

/**
 * Reads and writes the vault folder the user picked with the Storage Access Framework.
 * Every call does I/O: run it off the main thread.
 */
class VaultAccess(private val resolver: ContentResolver, val treeUri: Uri) {
    private val rootId: String = DocumentsContract.getTreeDocumentId(treeUri)

    /** Folder name of the vault, which is also the vault name in Obsidian. */
    val name: String get() = rootId.substringAfterLast(':').substringAfterLast('/').ifEmpty { rootId }

    private fun documentUri(id: String): Uri = DocumentsContract.buildDocumentUriUsingTree(treeUri, id)

    /** Every `.md` file under the root, skipping hidden folders (`.obsidian`, `.trash`). */
    fun listMarkdown(): List<VaultFile> {
        val result = mutableListOf<VaultFile>()
        val pending = ArrayDeque(listOf(rootId to ""))
        while (pending.isNotEmpty()) {
            val (folderId, folderPath) = pending.removeFirst()
            val children = DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId)
            resolver.query(
                children,
                arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME, Document.COLUMN_MIME_TYPE, Document.COLUMN_LAST_MODIFIED, Document.COLUMN_SIZE),
                null, null, null,
            )?.use { c ->
                while (c.moveToNext()) {
                    val id = c.getString(0)
                    val name = c.getString(1) ?: continue
                    val path = if (folderPath.isEmpty()) name else "$folderPath/$name"
                    if (c.getString(2) == Document.MIME_TYPE_DIR) {
                        if (!name.startsWith(".")) pending.add(id to path)
                    } else if (name.endsWith(".md", ignoreCase = true)) {
                        result += VaultFile(path, id, c.getLong(3), c.getLong(4))
                    }
                }
            }
        }
        return result
    }

    fun read(documentId: String): ByteArray =
        resolver.openInputStream(documentUri(documentId))?.use { it.readBytes() } ?: throw FileNotFoundException(documentId)

    fun write(documentId: String, bytes: ByteArray) {
        // "wt" truncates: the whole file is replaced with the edited bytes
        resolver.openOutputStream(documentUri(documentId), "wt")?.use { it.write(bytes) } ?: throw FileNotFoundException(documentId)
    }

    fun stat(documentId: String): VaultFile? = resolver.query(
        documentUri(documentId),
        arrayOf(Document.COLUMN_LAST_MODIFIED, Document.COLUMN_SIZE),
        null, null, null,
    )?.use { c -> if (c.moveToFirst()) VaultFile("", documentId, c.getLong(0), c.getLong(1)) else null }

    /** Creates the file (and its folders) if missing and returns its document id. */
    fun createFile(path: String): String {
        val parts = path.split('/').filter { it.isNotEmpty() }
        var folderId = rootId
        for (folder in parts.dropLast(1)) {
            folderId = childId(folderId, folder)
                ?: DocumentsContract.createDocument(resolver, documentUri(folderId), Document.MIME_TYPE_DIR, folder)
                    ?.let { DocumentsContract.getDocumentId(it) }
                ?: throw FileNotFoundException(folder)
        }
        val name = parts.last()
        childId(folderId, name)?.let { return it }
        // octet-stream: the provider keeps the name exactly as given (no extra extension)
        val created = DocumentsContract.createDocument(resolver, documentUri(folderId), "application/octet-stream", name)
            ?: throw FileNotFoundException(path)
        return DocumentsContract.getDocumentId(created)
    }

    private fun childId(folderId: String, name: String): String? = resolver.query(
        DocumentsContract.buildChildDocumentsUriUsingTree(treeUri, folderId),
        arrayOf(Document.COLUMN_DOCUMENT_ID, Document.COLUMN_DISPLAY_NAME),
        null, null, null,
    )?.use { c ->
        while (c.moveToNext()) if (c.getString(1) == name) return@use c.getString(0)
        null
    }
}
