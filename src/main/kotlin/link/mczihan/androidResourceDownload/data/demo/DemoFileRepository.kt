package link.mczihan.androidResourceDownload.data.demo

import link.mczihan.androidResourceDownload.data.file.FileRepository
import link.mczihan.androidResourceDownload.domain.model.FileNode
import link.mczihan.androidResourceDownload.domain.model.FilePreviewContent
import link.mczihan.androidResourceDownload.domain.webdav.WebDavException
import link.mczihan.androidResourceDownload.domain.webdav.WebDavPath
import link.mczihan.androidResourceDownload.domain.webdav.WebDavUpload

/**
 * 演示模式用的内存文件仓库：不连接 WebDAV，所有增删改都只改内存里的假数据。
 * 这样文件浏览、预览、重命名、复制、移动、删除这些界面流程在无后端时也能完整点通。
 */
class DemoFileRepository(
    seed: List<FileNode> = DemoContent.initialFiles(),
) : FileRepository {
    private val entries = LinkedHashMap<String, FileNode>().apply {
        seed.forEach { put(it.path, it) }
    }
    private val textContents = HashMap<String, String>(DemoContent.initialTextContents())
    private var version = 1

    override suspend fun list(path: WebDavPath): List<FileNode> {
        val key = keyOf(path)
        if (key == UNAVAILABLE_DIRECTORY) {
            throw WebDavException.InvalidResponse("演示：此目录暂时无法加载")
        }
        return entries.values
            .filter { parentOf(it.path) == key }
            .sortedWith(compareByDescending<FileNode> { it.isDirectory }.thenBy { it.name.lowercase() })
    }

    override suspend fun preview(file: FileNode): FilePreviewContent =
        DemoContent.previewFor(file, textContents[file.path])
            ?: throw UnsupportedOperationException("演示文件没有可用的预览内容")

    override suspend fun updateText(
        file: FileNode,
        original: FilePreviewContent.Text,
        text: String,
    ) {
        val current = entries[file.path] ?: throw WebDavException.NotFound()
        textContents[file.path] = text
        entries[file.path] = current.copy(
            size = text.toByteArray().size.toLong(),
            etag = nextEtag(),
            lastModified = System.currentTimeMillis(),
        )
    }

    override suspend fun upload(
        path: WebDavPath,
        upload: WebDavUpload,
        overwrite: Boolean,
        onCommitting: () -> Unit,
    ) {
        val key = keyOf(path)
        if (entries.containsKey(key) && !overwrite) {
            throw WebDavException.Conflict()
        }
        var received = 0L
        upload.openStream().use { stream ->
            val buffer = ByteArray(DEFAULT_BUFFER_SIZE)
            while (true) {
                val read = stream.read(buffer)
                if (read < 0) break
                received += read
                upload.onProgress(received)
            }
        }
        onCommitting()
        val name = path.name ?: throw WebDavException.UnsafePath("Cannot upload to the WebDAV root")
        entries[key] = FileNode(
            name = name,
            path = key,
            isDirectory = false,
            size = upload.contentLength ?: received,
            lastModified = System.currentTimeMillis(),
            mimeType = upload.contentType?.substringBefore(';')?.trim()?.ifBlank { null },
            etag = nextEtag(),
        )
    }

    override suspend fun isCollection(path: WebDavPath): Boolean =
        entries[keyOf(path)]?.isDirectory ?: path.isRoot

    override suspend fun resourceExists(path: WebDavPath): Boolean =
        path.isRoot || entries.containsKey(keyOf(path))

    override suspend fun createDirectory(path: WebDavPath) {
        val key = keyOf(path)
        if (entries.containsKey(key)) throw WebDavException.Conflict()
        val name = path.name ?: throw WebDavException.UnsafePath("Cannot create the WebDAV root")
        entries[key] = FileNode(
            name = name,
            path = key,
            isDirectory = true,
            lastModified = System.currentTimeMillis(),
            etag = nextEtag(),
        )
    }

    override suspend fun move(
        source: WebDavPath,
        destination: WebDavPath,
        overwrite: Boolean,
        sourceIsCollection: Boolean,
        sourceEtag: String?,
    ) {
        transfer(source, destination, overwrite, copy = false)
    }

    override suspend fun copy(
        source: WebDavPath,
        destination: WebDavPath,
        overwrite: Boolean,
        sourceIsCollection: Boolean,
        sourceEtag: String?,
    ) {
        transfer(source, destination, overwrite, copy = true)
    }

    override suspend fun delete(
        path: WebDavPath,
        isCollection: Boolean,
        etag: String?,
    ) {
        val key = keyOf(path)
        if (key.isEmpty()) throw WebDavException.PermissionDenied()
        if (!entries.containsKey(key)) throw WebDavException.NotFound()
        removeTree(key)
    }

    private fun transfer(source: WebDavPath, destination: WebDavPath, overwrite: Boolean, copy: Boolean) {
        val from = keyOf(source)
        val to = keyOf(destination)
        if (from.isEmpty() || to.isEmpty()) {
            throw WebDavException.UnsafePath("Cannot transfer the WebDAV root")
        }
        if (!entries.containsKey(from)) throw WebDavException.NotFound()
        if (to == from || to.startsWith("$from/")) {
            throw WebDavException.Conflict()
        }
        if (entries.containsKey(to)) {
            if (!overwrite) throw WebDavException.Conflict()
            removeTree(to)
        }

        val affected = entries.values.filter { it.path == from || it.path.startsWith("$from/") }
        val movedTexts = affected.mapNotNull { node ->
            val text = textContents[node.path] ?: return@mapNotNull null
            node.path to text
        }
        if (!copy) {
            affected.forEach { entries.remove(it.path) }
            movedTexts.forEach { (path, _) -> textContents.remove(path) }
        }
        affected.forEach { node ->
            val newPath = to + node.path.removePrefix(from)
            entries[newPath] = node.copy(
                name = newPath.substringAfterLast('/'),
                path = newPath,
                etag = nextEtag(),
            )
            val text = textContents[node.path]
            if (copy && text != null) textContents[newPath] = text
        }
        movedTexts.forEach { (path, text) ->
            if (!copy) textContents[to + path.removePrefix(from)] = text
        }
    }

    private fun removeTree(key: String) {
        entries.keys
            .filter { it == key || it.startsWith("$key/") }
            .forEach {
                entries.remove(it)
                textContents.remove(it)
            }
    }

    private fun nextEtag(): String = "demo-etag-${version++}"

    private fun keyOf(path: WebDavPath): String = if (path.isRoot) "" else path.toString()

    private fun parentOf(path: String): String = path.substringBeforeLast('/')

    private companion object {
        const val UNAVAILABLE_DIRECTORY = "/暂不可用"
    }
}
