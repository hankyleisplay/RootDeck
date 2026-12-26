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

object KsuPoliciesParser {

    /**
     * Parses KernelSU allowlist/profile output if the installed `ksud` exposes a list command.
     * Supports JSON arrays (`[{"key":"com.termux","uid":10241,"allow_su":true}]`) or
     * delimited lines (`10241|com.termux|1` or `10241 com.termux allow`).
     * Uses a pure-Kotlin parser so it runs identically on Android and JVM unit tests.
     */
    fun parse(stdout: String): List<RawPolicyEntry> {
        val trimmed = stdout.trim()
        if (trimmed.isEmpty()) return emptyList()
        if (trimmed.startsWith("[")) {
            return parseJsonArray(trimmed)
        }
        return parseTextLines(trimmed)
    }

    private fun parseJsonArray(raw: String): List<RawPolicyEntry> {
        if (!raw.endsWith("]")) return emptyList()
        val entries = mutableListOf<RawPolicyEntry>()
        val objectRegex = Regex("\\{([^{}]*)\\}")
        val fieldRegex = Regex("\"([A-Za-z0-9_]+)\"\\s*:\\s*(\"((?:\\\\.|[^\"\\\\])*)\"|true|false|-?\\d+|null)")

        val matches = objectRegex.findAll(raw).toList()
        if (matches.isEmpty() && raw.removeSurrounding("[", "]").isNotBlank()) {
            return emptyList()
        }

        matches.forEach { match ->
            val fields = mutableMapOf<String, String>()
            fieldRegex.findAll(match.groupValues[1]).forEach { fm ->
                val key = fm.groupValues[1]
                val rawVal = fm.groupValues[2]
                val unquoted = if (rawVal.startsWith("\"")) fm.groupValues[3] else rawVal
                fields[key] = unquoted
            }
            val uid = fields["uid"]?.toIntOrNull()
                ?: fields["current_uid"]?.toIntOrNull()
                ?: return@forEach
            if (uid < 0) return@forEach
            val pkg = fields["package"]?.takeIf { it.isNotBlank() }
                ?: fields["key"]?.takeIf { it.isNotBlank() }
            val allow = when {
                fields.containsKey("allow_su") -> fields["allow_su"].equals("true", ignoreCase = true)
                fields.containsKey("allow") -> fields["allow"].equals("true", ignoreCase = true)
                else -> (fields["policy"]?.toIntOrNull() ?: 1) >= 2
            }
            entries.add(
                RawPolicyEntry(
                    uid = uid,
                    packageName = pkg,
                    policy = if (allow) SuPolicy.ALLOW else SuPolicy.DENY,
                ),
            )
        }
        return entries.sortedBy { it.uid }
    }

    private fun parseTextLines(raw: String): List<RawPolicyEntry> {
        val entries = mutableListOf<RawPolicyEntry>()
        raw.lineSequence().forEach { originalLine ->
            val line = originalLine.trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val parts = if (line.contains('|')) {
                line.split('|').map { it.trim() }
            } else {
                line.split(Regex("\\s+"))
            }
            if (parts.size < 2) return@forEach
            val uid = parts[0].toIntOrNull() ?: return@forEach
            if (uid < 0) return@forEach
            val pkg = parts[1].takeIf { it.contains('.') }
            val allowToken = parts.getOrNull(2)?.lowercase() ?: "allow"
            val allow = allowToken == "1" || allowToken == "true" || allowToken == "allow" || allowToken == "2"
            entries.add(
                RawPolicyEntry(
                    uid = uid,
                    packageName = pkg,
                    policy = if (allow) SuPolicy.ALLOW else SuPolicy.DENY,
                ),
            )
        }
        return entries.sortedBy { it.uid }
    }
}
