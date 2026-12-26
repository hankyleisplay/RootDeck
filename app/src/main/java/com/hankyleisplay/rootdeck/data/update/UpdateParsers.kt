package com.hankyleisplay.rootdeck.data.update

import android.content.Context
import android.content.pm.PackageManager
import android.os.Build
import com.hankyleisplay.rootdeck.domain.model.ReleaseInfo
import java.io.File
import java.io.FileInputStream
import java.net.URI
import java.security.MessageDigest
import java.util.Locale

data class SemanticVersion(
    val major: Int,
    val minor: Int,
    val patch: Int,
    val preRelease: String? = null,
) : Comparable<SemanticVersion> {
    override fun compareTo(other: SemanticVersion): Int {
        if (major != other.major) return major.compareTo(other.major)
        if (minor != other.minor) return minor.compareTo(other.minor)
        if (patch != other.patch) return patch.compareTo(other.patch)
        return when {
            preRelease == null && other.preRelease == null -> 0
            preRelease == null -> 1
            other.preRelease == null -> -1
            else -> preRelease.compareTo(other.preRelease)
        }
    }
}

object AppVersionComparator {
    private val VERSION_REGEX = Regex("^v?(\\d+)\\.(\\d+)\\.(\\d+)(?:-([0-9A-Za-z.-]+))?$")

    fun parse(raw: String): SemanticVersion? {
        val match = VERSION_REGEX.matchEntire(raw.trim()) ?: return null
        return SemanticVersion(
            major = match.groupValues[1].toIntOrNull() ?: return null,
            minor = match.groupValues[2].toIntOrNull() ?: return null,
            patch = match.groupValues[3].toIntOrNull() ?: return null,
            preRelease = match.groupValues[4].takeIf { it.isNotBlank() },
        )
    }

    fun isNewer(remoteTag: String, currentVersion: String): Boolean {
        val remote = parse(remoteTag) ?: return false
        val current = parse(currentVersion) ?: return false
        return remote > current
    }
}

object UpdateUrlPolicy {
    private val ALLOWED_HOSTS = setOf(
        "api.github.com",
        "github.com",
        "objects.githubusercontent.com",
        "release-assets.githubusercontent.com",
    )

    fun isAllowedDownloadUrl(rawUrl: String): Boolean {
        val uri = runCatching { URI(rawUrl.trim()) }.getOrNull() ?: return false
        if (!uri.scheme.equals("https", ignoreCase = true)) return false
        val host = uri.host?.lowercase(Locale.ROOT) ?: return false
        if (host.isEmpty()) return false
        return host in ALLOWED_HOSTS || host.endsWith(".githubusercontent.com")
    }
}

/**
 * Pure-Kotlin JSON parser for GitHub Releases `/releases/latest` payload (avoids `org.json`
 * stubs in JVM unit tests). Handles nested `assets` array and escaped JSON strings.
 */
object GitHubReleaseParser {

    fun parseLatestRelease(json: String): ReleaseInfo? {
        val root = JsonLiteParser.parse(json) as? Map<*, *> ?: return null
        val isDraft = root["draft"] as? Boolean ?: false
        val isPreRelease = root["prerelease"] as? Boolean ?: false
        if (isDraft || isPreRelease) return null

        val tagName = (root["tag_name"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: return null
        val title = (root["name"] as? String)?.trim()?.takeIf { it.isNotBlank() } ?: tagName
        val body = (root["body"] as? String).orEmpty()
        val htmlUrl = (root["html_url"] as? String).orEmpty()
        val assets = root["assets"] as? List<*> ?: return null

        var apkName: String? = null
        var apkUrl: String? = null
        var apkSize = 0L
        var sumsUrl: String? = null

        for (item in assets) {
            val asset = item as? Map<*, *> ?: continue
            val name = (asset["name"] as? String)?.trim() ?: continue
            val downloadUrl = (asset["browser_download_url"] as? String)?.trim() ?: continue
            if (!UpdateUrlPolicy.isAllowedDownloadUrl(downloadUrl)) continue
            val size = (asset["size"] as? Number)?.toLong() ?: 0L

            when {
                name.equals("SHA256SUMS.txt", ignoreCase = true) -> {
                    sumsUrl = downloadUrl
                }
                name.endsWith(".apk", ignoreCase = true) -> {
                    val isPreferred = name.startsWith("RootDeck-", ignoreCase = true)
                    if (apkName == null || isPreferred) {
                        apkName = name
                        apkUrl = downloadUrl
                        apkSize = size
                    }
                }
            }
        }

        if (apkName == null || apkUrl == null) return null

        val versionName = tagName.removePrefix("v").removePrefix("V")
        return ReleaseInfo(
            tagName = tagName,
            versionName = versionName,
            title = title,
            releaseNotes = body.trim(),
            releaseNotesSummary = summarizeReleaseNotes(body),
            htmlUrl = htmlUrl,
            apkAssetName = apkName,
            apkDownloadUrl = apkUrl,
            apkSizeBytes = apkSize,
            checksumsDownloadUrl = sumsUrl,
        )
    }

    fun summarizeReleaseNotes(body: String, maxChars: Int = 600): String {
        val compact = body
            .replace("\r\n", "\n")
            .lineSequence()
            .map { it.trimEnd() }
            .fold(mutableListOf<String>()) { acc, line ->
                if (line.isBlank()) {
                    if (acc.isNotEmpty() && acc.last().isNotBlank()) acc.add("")
                } else {
                    acc.add(line)
                }
                acc
            }
            .joinToString("\n")
            .trim()
        return if (compact.length > maxChars) {
            compact.take(maxChars - 1).trimEnd() + "…"
        } else {
            compact
        }
    }
}

object Sha256SumsParser {
    private val LINE_REGEX = Regex("^([0-9a-fA-F]{64})\\s+\\*?(.+)$")

    fun parseAll(content: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        content.lineSequence().forEach { original ->
            val line = original.trim()
            if (line.isEmpty()) return@forEach
            val match = LINE_REGEX.matchEntire(line) ?: return@forEach
            val digest = match.groupValues[1].lowercase(Locale.ROOT)
            val fileName = match.groupValues[2].trim()
            map[fileName] = digest
        }
        return map
    }

    fun findDigestForAsset(content: String, assetFileName: String): String? {
        return parseAll(content)[assetFileName]
    }
}

sealed interface ApkVerificationResult {
    data class Valid(val sha256: String, val certSha256: String) : ApkVerificationResult
    data class Invalid(val reason: String) : ApkVerificationResult
}

object AppUpdateVerifier {
    /**
     * SHA-256 certificate fingerprint verified from the official v0.2.1 GitHub Actions
     * release build (`CN=HANSON, OU=breakthrough lab, O=breakthrough lab, L=TW, ST=Unknown, C=TW`).
     */
    const val OFFICIAL_SIGNING_CERT_SHA256 =
        "3ec171e7a74b1799a7d11ee6411a8b8ae4d8b8babfefa62317b4ad889c94943a"

    const val EXPECTED_PACKAGE_NAME = "com.hankyleisplay.rootdeck"
    private val HEX_64_REGEX = Regex("^[0-9a-f]{64}$")

    fun verifySha256(computedHex: String, expectedHex: String): Boolean {
        val c = computedHex.trim().lowercase(Locale.ROOT)
        val e = expectedHex.trim().lowercase(Locale.ROOT)
        if (!HEX_64_REGEX.matches(c) || !HEX_64_REGEX.matches(e)) return false
        return MessageDigest.isEqual(c.toByteArray(Charsets.US_ASCII), e.toByteArray(Charsets.US_ASCII))
    }

    fun verifyCertificateFingerprint(
        signerFingerprints: List<String>,
        expectedFingerprint: String = OFFICIAL_SIGNING_CERT_SHA256,
    ): Boolean {
        if (signerFingerprints.size != 1) return false
        return verifySha256(signerFingerprints.single(), expectedFingerprint)
    }

    fun computeFileSha256(file: File): String {
        val digest = MessageDigest.getInstance("SHA-256")
        FileInputStream(file).use { stream ->
            val buffer = ByteArray(16 * 1024)
            while (true) {
                val read = stream.read(buffer)
                if (read <= 0) break
                digest.update(buffer, 0, read)
            }
        }
        return digest.digest().toHexLower()
    }

    fun verifyDownloadedApk(
        context: Context,
        apkFile: File,
        expectedSha256: String,
        currentVersionCode: Long,
        expectedCertFingerprint: String = OFFICIAL_SIGNING_CERT_SHA256,
    ): ApkVerificationResult {
        if (!apkFile.exists() || apkFile.length() == 0L) {
            return ApkVerificationResult.Invalid("下載的 APK 檔案不存在或為空")
        }

        val computedSha256 = runCatching { computeFileSha256(apkFile) }.getOrElse { e ->
            apkFile.delete()
            return ApkVerificationResult.Invalid("無法計算 APK SHA-256：${e.message}")
        }
        if (!verifySha256(computedSha256, expectedSha256)) {
            apkFile.delete()
            return ApkVerificationResult.Invalid("APK SHA-256 校驗不符，已刪除檔案以策安全")
        }

        val pm = context.packageManager
        val archiveInfo = runCatching {
            if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.TIRAMISU) {
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.PackageInfoFlags.of(PackageManager.GET_SIGNING_CERTIFICATES.toLong()),
                )
            } else {
                @Suppress("DEPRECATION")
                pm.getPackageArchiveInfo(
                    apkFile.absolutePath,
                    PackageManager.GET_SIGNING_CERTIFICATES,
                )
            }
        }.getOrNull()

        if (archiveInfo == null) {
            apkFile.delete()
            return ApkVerificationResult.Invalid("無法解析下載的 APK 資訊，已刪除檔案")
        }
        if (archiveInfo.packageName != EXPECTED_PACKAGE_NAME) {
            apkFile.delete()
            return ApkVerificationResult.Invalid("APK 套件名稱不符（${archiveInfo.packageName}），已拒絕安裝")
        }
        if (archiveInfo.longVersionCode <= currentVersionCode) {
            apkFile.delete()
            return ApkVerificationResult.Invalid("APK 版本代碼（${archiveInfo.longVersionCode}）未高於目前版本")
        }

        val signingInfo = archiveInfo.signingInfo
        val certBytesList = when {
            signingInfo == null -> emptyList()
            signingInfo.hasMultipleSigners() -> signingInfo.apkContentsSigners.map { it.toByteArray() }
            else -> signingInfo.signingCertificateHistory?.map { it.toByteArray() }.orEmpty()
        }
        val fingerprints = certBytesList.map { bytes ->
            MessageDigest.getInstance("SHA-256").digest(bytes).toHexLower()
        }
        if (!verifyCertificateFingerprint(fingerprints, expectedCertFingerprint)) {
            apkFile.delete()
            return ApkVerificationResult.Invalid("APK 簽章憑證指紋與官方正式金鑰不符，已刪除檔案並拒絕安裝")
        }

        return ApkVerificationResult.Valid(
            sha256 = computedSha256,
            certSha256 = fingerprints.single(),
        )
    }

    private fun ByteArray.toHexLower(): String {
        val chars = "0123456789abcdef"
        val out = CharArray(size * 2)
        for (i in indices) {
            val v = this[i].toInt() and 0xFF
            out[i * 2] = chars[v ushr 4]
            out[i * 2 + 1] = chars[v and 0x0F]
        }
        return String(out)
    }
}

/**
 * Minimal pure-Kotlin RFC 8259 JSON parser supporting objects, arrays, strings (with escapes),
 * numbers, booleans, and null.
 */
internal class JsonLiteParser private constructor(private val input: String) {
    private var index = 0

    private fun parseValue(): Any? {
        skipWhitespace()
        if (index >= input.length) return null
        return when (input[index]) {
            '{' -> parseObject()
            '[' -> parseArray()
            '"' -> parseString()
            't' -> parseLiteral("true", true)
            'f' -> parseLiteral("false", false)
            'n' -> parseLiteral("null", null)
            else -> parseNumber()
        }
    }

    private fun parseObject(): Map<String, Any?> {
        val map = linkedMapOf<String, Any?>()
        index++ // '{'
        skipWhitespace()
        if (index < input.length && input[index] == '}') {
            index++
            return map
        }
        while (index < input.length) {
            skipWhitespace()
            if (index >= input.length || input[index] != '"') error("Expected object key")
            val key = parseString()
            skipWhitespace()
            if (index >= input.length || input[index] != ':') error("Expected ':'")
            index++
            map[key] = parseValue()
            skipWhitespace()
            when {
                index < input.length && input[index] == ',' -> index++
                index < input.length && input[index] == '}' -> {
                    index++
                    return map
                }
                else -> error("Expected ',' or '}'")
            }
        }
        error("Unterminated object")
    }

    private fun parseArray(): List<Any?> {
        val list = mutableListOf<Any?>()
        index++ // '['
        skipWhitespace()
        if (index < input.length && input[index] == ']') {
            index++
            return list
        }
        while (index < input.length) {
            list.add(parseValue())
            skipWhitespace()
            when {
                index < input.length && input[index] == ',' -> index++
                index < input.length && input[index] == ']' -> {
                    index++
                    return list
                }
                else -> error("Expected ',' or ']'")
            }
        }
        error("Unterminated array")
    }

    private fun parseString(): String {
        index++ // '"'
        val sb = StringBuilder()
        while (index < input.length) {
            val ch = input[index++]
            when (ch) {
                '"' -> return sb.toString()
                '\\' -> {
                    if (index >= input.length) error("Unterminated escape")
                    when (val esc = input[index++]) {
                        '"', '\\', '/' -> sb.append(esc)
                        'b' -> sb.append('\b')
                        'f' -> sb.append('\u000C')
                        'n' -> sb.append('\n')
                        'r' -> sb.append('\r')
                        't' -> sb.append('\t')
                        'u' -> {
                            if (index + 4 > input.length) error("Invalid unicode escape")
                            val hex = input.substring(index, index + 4)
                            sb.append(hex.toInt(16).toChar())
                            index += 4
                        }
                        else -> error("Invalid escape '\\$esc'")
                    }
                }
                else -> sb.append(ch)
            }
        }
        error("Unterminated string")
    }

    private fun parseLiteral(literal: String, value: Any?): Any? {
        if (!input.startsWith(literal, index)) error("Expected $literal")
        index += literal.length
        return value
    }

    private fun parseNumber(): Number {
        val start = index
        if (index < input.length && input[index] == '-') index++
        while (index < input.length && input[index].isDigit()) index++
        var isFloat = false
        if (index < input.length && input[index] == '.') {
            isFloat = true
            index++
            while (index < input.length && input[index].isDigit()) index++
        }
        if (index < input.length && (input[index] == 'e' || input[index] == 'E')) {
            isFloat = true
            index++
            if (index < input.length && (input[index] == '+' || input[index] == '-')) index++
            while (index < input.length && input[index].isDigit()) index++
        }
        val token = input.substring(start, index)
        return if (isFloat) token.toDouble() else token.toLong()
    }

    private fun skipWhitespace() {
        while (index < input.length && input[index].isWhitespace()) index++
    }

    companion object {
        fun parse(json: String): Any? = runCatching {
            val parser = JsonLiteParser(json)
            val result = parser.parseValue()
            parser.skipWhitespace()
            if (parser.index != json.length) return null
            result
        }.getOrNull()
    }
}
