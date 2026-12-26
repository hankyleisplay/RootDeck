package com.hankyleisplay.rootdeck.data.root

import android.content.Context
import android.net.Uri
import android.provider.OpenableColumns
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import java.io.File
import java.io.IOException
import java.util.UUID

data class StagedZipResult(
    val path: ValidStagedZipPath? = null,
    val displayName: String = "module.zip",
    val errorMessage: String? = null,
)

class ZipStagingHelper(
    private val context: Context,
) {
    private val stagingDir: File
        get() = File(context.applicationContext.cacheDir, "module_staging").apply { mkdirs() }

    suspend fun stageZip(uri: Uri): StagedZipResult = withContext(Dispatchers.IO) {
        val displayName = resolveDisplayName(uri) ?: "module.zip"
        val targetFile = File(stagingDir, "module_${UUID.randomUUID()}.zip")
        try {
            val input = context.applicationContext.contentResolver.openInputStream(uri)
                ?: return@withContext StagedZipResult(
                    displayName = displayName,
                    errorMessage = "無法讀取所選的檔案",
                )

            input.use { stream ->
                val header = ByteArray(4)
                val headerRead = stream.read(header)
                if (headerRead < 4 || !isZipMagic(header)) {
                    return@withContext StagedZipResult(
                        displayName = displayName,
                        errorMessage = "所選檔案不是有效的 ZIP 壓縮檔",
                    )
                }

                var totalBytes = headerRead.toLong()
                targetFile.outputStream().use { out ->
                    out.write(header, 0, headerRead)
                    val buffer = ByteArray(16 * 1024)
                    while (true) {
                        val read = stream.read(buffer)
                        if (read < 0) break
                        totalBytes += read
                        if (totalBytes > MAX_ZIP_BYTES) {
                            throw IOException("檔案超過大小上限（512 MB）")
                        }
                        out.write(buffer, 0, read)
                    }
                }
            }

            val validated = ValidStagedZipPath.parse(targetFile.absolutePath)
            if (validated == null) {
                targetFile.delete()
                return@withContext StagedZipResult(
                    displayName = displayName,
                    errorMessage = "暫存路徑驗證失敗",
                )
            }
            StagedZipResult(path = validated, displayName = displayName)
        } catch (e: Exception) {
            targetFile.delete()
            StagedZipResult(
                displayName = displayName,
                errorMessage = e.message ?: "複製模組 ZIP 失敗",
            )
        }
    }

    fun cleanup(stagedPath: String?) {
        if (stagedPath.isNullOrBlank()) return
        runCatching { File(stagedPath).delete() }
    }

    private fun resolveDisplayName(uri: Uri): String? {
        return runCatching {
            context.applicationContext.contentResolver.query(
                uri,
                arrayOf(OpenableColumns.DISPLAY_NAME),
                null,
                null,
                null,
            )?.use { cursor ->
                if (cursor.moveToFirst()) cursor.getString(0) else null
            }
        }.getOrNull()
    }

    private fun isZipMagic(bytes: ByteArray): Boolean =
        bytes[0] == 0x50.toByte() &&
            bytes[1] == 0x4B.toByte() &&
            bytes[2] == 0x03.toByte() &&
            bytes[3] == 0x04.toByte()

    companion object {
        const val MAX_ZIP_BYTES = 512L * 1024L * 1024L
    }
}
