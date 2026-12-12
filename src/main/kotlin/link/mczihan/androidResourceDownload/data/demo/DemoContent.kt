package link.mczihan.androidResourceDownload.data.demo

import java.util.Base64
import link.mczihan.androidResourceDownload.domain.model.DownloadStatus
import link.mczihan.androidResourceDownload.domain.model.DownloadTask
import link.mczihan.androidResourceDownload.domain.model.FileNode
import link.mczihan.androidResourceDownload.domain.model.FilePreviewContent
import link.mczihan.androidResourceDownload.domain.model.LoginType
import link.mczihan.androidResourceDownload.domain.model.Role
import link.mczihan.androidResourceDownload.domain.model.User

/**
 * 演示模式使用的假数据，内容与安卓端 data/mock/MockData.kt 保持一致。
 * 仅在 BuildConfig.DEMO_MODE = true 时被引用。
 */
object DemoContent {
    private const val HOUR_MILLIS = 60L * 60L * 1_000L
    private const val DAY_MILLIS = 24L * HOUR_MILLIS

    const val GITHUB_DEMO_USER_ID = "mock-github-user"
    const val QQ_DEMO_USER_ID = "mock-qq-user"
    const val EMAIL_DEMO_USER_ID = "mock-email-user"

    fun githubUser(): User = User(
        id = GITHUB_DEMO_USER_ID,
        name = "GitHub 用户",
        email = "demo@qq.com",
        role = Role.ADMIN,
        loginType = LoginType.GITHUB,
    )

    fun qqUser(): User = User(
        id = QQ_DEMO_USER_ID,
        name = "QQ 用户",
        email = null,
        role = Role.USER,
        loginType = LoginType.QQ,
    )

    fun emailUser(email: String): User = User(
        id = EMAIL_DEMO_USER_ID,
        name = "邮箱用户",
        email = email.ifBlank { "demo@qq.com" },
        role = Role.USER,
        loginType = LoginType.EMAIL,
    )

    fun initialFiles(now: Long = System.currentTimeMillis()): List<FileNode> = listOf(
        FileNode("应用发布", "/应用发布", true, lastModified = now - HOUR_MILLIS),
        FileNode("设计资料", "/设计资料", true, lastModified = now - DAY_MILLIS),
        FileNode("归档", "/归档", true, lastModified = now - 8L * DAY_MILLIS),
        FileNode("暂不可用", "/暂不可用", true, lastModified = now - 2L * DAY_MILLIS),
        FileNode(
            name = "使用说明.pdf",
            path = "/使用说明.pdf",
            isDirectory = false,
            size = 2_840_576L,
            lastModified = now - 3L * HOUR_MILLIS,
            mimeType = "application/pdf",
            etag = "mock-guide-v2",
        ),
        FileNode(
            name = "预览示例.png",
            path = "/预览示例.png",
            isDirectory = false,
            size = 68L,
            lastModified = now - 4L * HOUR_MILLIS,
            mimeType = "image/png",
            etag = "mock-image-v1",
        ),
        FileNode(
            name = "android-client-1.1.0.apk",
            path = "/应用发布/android-client-1.1.0.apk",
            isDirectory = false,
            size = 38_624_256L,
            lastModified = now - 2L * HOUR_MILLIS,
            mimeType = "application/vnd.android.package-archive",
            etag = "mock-apk-110",
        ),
        FileNode(
            name = "release-notes.txt",
            path = "/应用发布/release-notes.txt",
            isDirectory = false,
            size = 8_192L,
            lastModified = now - 2L * HOUR_MILLIS,
            mimeType = "text/plain",
            etag = "mock-notes-110",
        ),
        FileNode(
            name = "界面规范.pdf",
            path = "/设计资料/界面规范.pdf",
            isDirectory = false,
            size = 12_582_912L,
            lastModified = now - DAY_MILLIS,
            mimeType = "application/pdf",
            etag = "mock-design-v4",
        ),
    )

    fun initialDownloads(ownerId: String, now: Long = System.currentTimeMillis()): List<DownloadTask> = listOf(
        DownloadTask(
            id = "mock-running",
            ownerId = ownerId,
            fileName = "android-client-1.1.0.apk",
            remotePath = "/应用发布/android-client-1.1.0.apk",
            mimeType = "application/vnd.android.package-archive",
            totalBytes = 38_624_256L,
            downloadedBytes = 24_117_248L,
            status = DownloadStatus.RUNNING,
            supportRange = true,
            createdAt = now - 720_000L,
            updatedAt = now,
        ),
        DownloadTask(
            id = "mock-success",
            ownerId = ownerId,
            fileName = "使用说明.pdf",
            remotePath = "/使用说明.pdf",
            mimeType = "application/pdf",
            totalBytes = 2_840_576L,
            downloadedBytes = 2_840_576L,
            status = DownloadStatus.SUCCESS,
            supportRange = true,
            createdAt = now - DAY_MILLIS,
            updatedAt = now - DAY_MILLIS,
        ),
        DownloadTask(
            id = "mock-failed",
            ownerId = ownerId,
            fileName = "界面规范.pdf",
            remotePath = "/设计资料/界面规范.pdf",
            mimeType = "application/pdf",
            totalBytes = 12_582_912L,
            downloadedBytes = 3_145_728L,
            status = DownloadStatus.FAILED,
            supportRange = true,
            errorMessage = "演示数据：连接中断",
            createdAt = now - 2L * DAY_MILLIS,
            updatedAt = now - 2L * DAY_MILLIS,
        ),
    )

    fun downloadTaskFor(file: FileNode, ownerId: String, now: Long = System.currentTimeMillis()) = DownloadTask(
        id = "mock-${file.path.hashCode()}-$now",
        ownerId = ownerId,
        fileName = file.name,
        remotePath = file.path,
        mimeType = file.mimeType,
        totalBytes = file.size,
        status = DownloadStatus.PENDING,
        supportRange = true,
        etag = file.etag,
        createdAt = now,
        updatedAt = now,
    )

    /** 可编辑文本文件的初始内容，让预览和「保存修改」在演示模式里也能走通。 */
    fun initialTextContents(): Map<String, String> = mapOf(
        "/应用发布/release-notes.txt" to """
            Android Resource Download 2.3.0

            - 新增云端文件管理能力
            - 优化下载任务恢复
            - 完善深色模式显示
        """.trimIndent(),
    )

    fun previewFor(file: FileNode, text: String? = null): FilePreviewContent? = when (file.path) {
        "/应用发布/release-notes.txt" -> FilePreviewContent.Text(
            text = text ?: initialTextContents().getValue(file.path),
            contentType = "text/plain; charset=utf-8",
            entityTag = file.etag,
        )
        "/预览示例.png" -> FilePreviewContent.Image(
            bytes = Base64.getDecoder().decode(
                "iVBORw0KGgoAAAANSUhEUgAAAAEAAAABCAQAAAC1HAwCAAAAC0lEQVR42mNk+A8AAQUBAScY42YAAAAASUVORK5CYII=",
            ),
            mimeType = "image/png",
        )
        else -> null
    }
}
