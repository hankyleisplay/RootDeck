package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.SuPolicy

data class RawPolicyEntry(
    val uid: Int,
    val packageName: String? = null,
    val policy: SuPolicy,
    val until: Long = 0L,
    val logging: Boolean = true,
    val notification: Boolean = true,
)

data class KsuProfileRecord(
    val packageName: String,
    val uid: Int?,
    val stored: Boolean,
    val allowSu: Boolean,
)

object MagiskPoliciesParser {

    /**
     * Parses Magisk's policies table output from either:
     * 1) `magisk --sqlite`: `logging=1|notification=1|policy=2|uid=10241|until=0`
     * 2) `sqlite3` positional (5 cols): `10241|2|0|1|1`
     * 3) legacy `sqlite3` positional (6 cols with package_name): `10241|com.termux|2|0|1|1`
     */
    fun parse(stdout: String): List<RawPolicyEntry> {
        val entries = mutableListOf<RawPolicyEntry>()
        stdout.lineSequence().forEach { originalLine ->
            val line = originalLine.trim()
            if (line.isEmpty()) return@forEach
            val entry = if (line.contains('=')) {
                parseKeyValueLine(line)
            } else {
                parsePositionalLine(line)
            }
            if (entry != null) {
                entries.add(entry)
            }
        }
        return entries.sortedBy { it.uid }
    }

    private fun parseKeyValueLine(line: String): RawPolicyEntry? {
        val pairs = mutableMapOf<String, String>()
        line.split('|').forEach { part ->
            val eq = part.indexOf('=')
            if (eq > 0) {
                pairs[part.substring(0, eq).trim()] = part.substring(eq + 1).trim()
            }
        }
        val uid = pairs["uid"]?.toIntOrNull() ?: return null
        if (uid < 0) return null
        val policyCode = pairs["policy"]?.toIntOrNull() ?: return null
        val until = pairs["until"]?.toLongOrNull() ?: 0L
        val logging = (pairs["logging"]?.toIntOrNull() ?: 1) != 0
        val notification = (pairs["notification"]?.toIntOrNull() ?: 1) != 0
        val pkg = pairs["package_name"]?.takeIf { it.isNotBlank() }

        return RawPolicyEntry(
            uid = uid,
            packageName = pkg,
            policy = if (policyCode >= 2) SuPolicy.ALLOW else SuPolicy.DENY,
            until = until,
            logging = logging,
            notification = notification,
        )
    }

    private fun parsePositionalLine(line: String): RawPolicyEntry? {
        val cols = line.split('|').map { it.trim() }
        return when (cols.size) {
            5 -> {
                val uid = cols[0].toIntOrNull() ?: return null
                val policyCode = cols[1].toIntOrNull() ?: return null
                if (uid < 0) return null
                RawPolicyEntry(
                    uid = uid,
                    packageName = null,
                    policy = if (policyCode >= 2) SuPolicy.ALLOW else SuPolicy.DENY,
                    until = cols[2].toLongOrNull() ?: 0L,
                    logging = (cols[3].toIntOrNull() ?: 1) != 0,
                    notification = (cols[4].toIntOrNull() ?: 1) != 0,
                )
            }
            6 -> {
                val uid = cols[0].toIntOrNull() ?: return null
                val policyCode = cols[2].toIntOrNull() ?: return null
                if (uid < 0) return null
                RawPolicyEntry(
                    uid = uid,
                    packageName = cols[1].takeIf { it.isNotBlank() },
                    policy = if (policyCode >= 2) SuPolicy.ALLOW else SuPolicy.DENY,
                    until = cols[3].toLongOrNull() ?: 0L,
                    logging = (cols[4].toIntOrNull() ?: 1) != 0,
                    notification = (cols[5].toIntOrNull() ?: 1) != 0,
                )
            }
            else -> null
        }
    }
}

/**
 * Pure-Kotlin parser matching KernelSU-Next `userspace/ksud/src/profile.rs` `AppProfile` JSON schema:
 * ```json
 * {
 *   "key": "com.termux",
 *   "uid": 10241,
 *   "stored": true,
 *   "allow_su": true,
 *   "root": { ... }
 * }
 * ```
 * KernelSU-Next has NO `ksud profile list` or `ksud allowlist list` command; we query installed
 * packages via `ksud profile get <package>` and parse each response here.
 */
object KsuProfileParser {

    private val STRING_FIELD_REGEX = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*\"((?:\\\\.|[^\"\\\\])*)\"")
    private val PRIMITIVE_FIELD_REGEX = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(true|false|-?\\d+|null)")

    fun parseSingleProfileJson(
        rawJson: String,
        fallbackPackage: String? = null,
    ): KsuProfileRecord? {
        val trimmed = rawJson.trim()
        val startIdx = trimmed.indexOf('{')
        val endIdx = trimmed.lastIndexOf('}')
        if (startIdx < 0 || endIdx <= startIdx) return null

        // Extract top-level fields only (ignore nested `root` / `non_root` objects).
        val objectText = trimmed.substring(startIdx, endIdx + 1)
        val topLevel = extractTopLevelFields(objectText)
        if (!topLevel.containsKey("allow_su")) return null

        val key = topLevel["key"]?.takeIf { it.isNotBlank() }
            ?: fallbackPackage?.takeIf { it.isNotBlank() }
            ?: return null
        val uid = topLevel["uid"]?.toIntOrNull()?.takeIf { it >= 0 }
        val stored = topLevel["stored"]?.equals("true", ignoreCase = true) ?: false
        val allowSu = topLevel["allow_su"].equals("true", ignoreCase = true)

        return KsuProfileRecord(
            packageName = key,
            uid = uid,
            stored = stored,
            allowSu = allowSu,
        )
    }

    fun parseBatchOutput(stdout: String): List<KsuProfileRecord> {
        val records = mutableListOf<KsuProfileRecord>()
        val lines = stdout.lineSequence().map { it.trimEnd('\r') }.toList()
        var index = 0

        while (index < lines.size) {
            if (lines[index].trim() != RootCommandBuilder.KSU_PROF_START) {
                index++
                continue
            }
            index++
            var pkg: String? = null
            val jsonLines = mutableListOf<String>()

            while (index < lines.size && lines[index].trim() != RootCommandBuilder.KSU_PROF_END) {
                val line = lines[index]
                if (pkg == null && line.startsWith("PKG=")) {
                    pkg = line.removePrefix("PKG=").trim().takeIf { it.isNotBlank() }
                } else {
                    jsonLines.add(line)
                }
                index++
            }
            index++

            val parsed = parseSingleProfileJson(jsonLines.joinToString("\n"), fallbackPackage = pkg)
            if (parsed != null) {
                records.add(parsed)
            }
        }

        return records
    }

    /**
     * Converts KernelSU profile records into policy entries.
     * - `allow_su = true` -> ALLOW
     * - `stored = true` && `allow_su = false` -> DENY (explicitly configured non-root profile)
     * - `stored = false` && `allow_su = false` -> skipped (kernel fallback default, never granted/denied)
     */
    fun toPolicyEntries(records: List<KsuProfileRecord>): List<RawPolicyEntry> {
        return records
            .filter { it.allowSu || it.stored }
            .mapNotNull { record ->
                val uid = record.uid ?: return@mapNotNull null
                RawPolicyEntry(
                    uid = uid,
                    packageName = record.packageName,
                    policy = if (record.allowSu) SuPolicy.ALLOW else SuPolicy.DENY,
                )
            }
            .sortedBy { it.uid }
    }

    private fun extractTopLevelFields(objectText: String): Map<String, String> {
        val sb = StringBuilder()
        var depth = 0
        var inString = false
        var escaped = false

        for (ch in objectText) {
            if (escaped) {
                if (depth == 1) sb.append(ch)
                escaped = false
                continue
            }
            if (ch == '\\' && inString) {
                if (depth == 1) sb.append(ch)
                escaped = true
                continue
            }
            if (ch == '"') {
                inString = !inString
                if (depth == 1) sb.append(ch)
                continue
            }
            if (!inString) {
                when (ch) {
                    '{' -> {
                        depth++
                        continue
                    }
                    '}' -> {
                        depth--
                        continue
                    }
                    '[' -> {
                        depth++
                        continue
                    }
                    ']' -> {
                        depth--
                        continue
                    }
                }
            }
            if (depth == 1) sb.append(ch)
        }

        val topLevelText = sb.toString()
        val result = mutableMapOf<String, String>()
        STRING_FIELD_REGEX.findAll(topLevelText).forEach { m ->
            result[m.groupValues[1]] = m.groupValues[2]
        }
        PRIMITIVE_FIELD_REGEX.findAll(topLevelText).forEach { m ->
            val key = m.groupValues[1]
            if (!result.containsKey(key)) {
                result[key] = m.groupValues[2]
            }
        }
        return result
    }
}
