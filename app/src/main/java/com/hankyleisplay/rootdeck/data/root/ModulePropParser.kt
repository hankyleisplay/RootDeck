package com.hankyleisplay.rootdeck.data.root

import com.hankyleisplay.rootdeck.domain.model.ModuleIconType
import com.hankyleisplay.rootdeck.domain.model.RootModule
import java.util.Locale

object ModulePropParser {

    fun parseModuleProp(raw: String): Map<String, String> {
        val map = linkedMapOf<String, String>()
        raw.lineSequence().forEach { originalLine ->
            val line = originalLine.trimEnd('\r').trim()
            if (line.isEmpty() || line.startsWith("#")) return@forEach
            val idx = line.indexOf('=')
            if (idx <= 0) return@forEach
            val key = line.substring(0, idx).trim()
            val value = line.substring(idx + 1).trim()
            if (key.isNotEmpty()) {
                map[key] = value
            }
        }
        return map
    }

    fun parseModulesListing(stdout: String): List<RootModule> {
        val modules = mutableListOf<RootModule>()
        val lines = stdout.lineSequence().map { it.trimEnd('\r') }.toList()
        var index = 0

        while (index < lines.size) {
            if (lines[index].trim() != RootCommandBuilder.MOD_START) {
                index++
                continue
            }
            index++
            val meta = mutableMapOf<String, String>()
            val propLines = mutableListOf<String>()
            var inProp = false

            while (index < lines.size && lines[index].trim() != RootCommandBuilder.MOD_END) {
                val line = lines[index]
                if (!inProp) {
                    if (line.trim() == RootCommandBuilder.MOD_PROP_START) {
                        inProp = true
                    } else {
                        val eq = line.indexOf('=')
                        if (eq > 0) {
                            meta[line.substring(0, eq).trim()] = line.substring(eq + 1).trim()
                        }
                    }
                } else {
                    propLines.add(line)
                }
                index++
            }
            index++ // advance past MOD_END

            val dirId = meta["DIR_ID"]?.trim().orEmpty()
            val props = parseModuleProp(propLines.joinToString("\n"))
            val id = props["id"]?.takeIf { it.isNotBlank() } ?: dirId
            if (id.isBlank()) continue

            val name = props["name"]?.takeIf { it.isNotBlank() } ?: id
            val version = props["version"]?.takeIf { it.isNotBlank() } ?: "v0.0"
            val versionCode = props["versionCode"]?.toIntOrNull() ?: 0
            val author = props["author"]?.takeIf { it.isNotBlank() } ?: "Unknown"
            val description = props["description"]?.takeIf { it.isNotBlank() } ?: ""

            val disabled = meta["DISABLED"] == "1"
            val remove = meta["REMOVE"] == "1"
            val update = meta["UPDATE"] == "1"
            val sizeBytes = (meta["SIZE_KB"]?.toLongOrNull() ?: 0L).coerceAtLeast(0L) * 1024L

            val tags = inferTags(id, name, description)
            val iconType = inferIconType(id, name, description)

            modules.add(
                RootModule(
                    id = id,
                    name = name,
                    version = version,
                    versionCode = versionCode,
                    author = author,
                    descriptionZh = description,
                    descriptionEn = description,
                    tags = tags,
                    sizeBytes = sizeBytes,
                    isEnabled = !disabled,
                    initiallyEnabled = !disabled,
                    iconType = iconType,
                    isMarkedForRemoval = remove,
                    initiallyMarkedForRemoval = remove,
                    isPendingUpdate = update,
                ),
            )
        }

        return modules.sortedWith(compareByDescending<RootModule> { it.isEnabled }.thenBy { it.name.lowercase(Locale.ROOT) })
    }

    internal fun inferTags(id: String, name: String, description: String): List<String> {
        val haystack = "$id $name $description".lowercase(Locale.ROOT)
        val tags = mutableListOf<String>()
        if (haystack.contains("zygisk")) tags.add("Zygisk")
        if (haystack.contains("integrity") || haystack.contains("safetynet") || haystack.contains("pif")) tags.add("Integrity")
        if (haystack.contains("lsposed") || haystack.contains("xposed") || haystack.contains("framework")) tags.add("Framework")
        if (haystack.contains("key") || haystack.contains("tricky") || haystack.contains("shamiko")) tags.add("Security")
        if (haystack.contains("hosts") || haystack.contains("network") || haystack.contains("adaway") || haystack.contains("dns")) tags.add("Network")
        if (haystack.contains("audio") || haystack.contains("viper") || haystack.contains("dolby")) tags.add("Audio")
        if (haystack.contains("font") || haystack.contains("noto")) tags.add("Font")
        if (tags.isEmpty()) tags.add("Module")
        return tags.take(3)
    }

    internal fun inferIconType(id: String, name: String, description: String): ModuleIconType {
        val haystack = "$id $name $description".lowercase(Locale.ROOT)
        return when {
            haystack.contains("zygisk") -> ModuleIconType.ZYGISK
            haystack.contains("lsposed") || haystack.contains("xposed") || haystack.contains("framework") -> ModuleIconType.FRAMEWORK
            haystack.contains("tricky") || haystack.contains("key") -> ModuleIconType.KEY
            haystack.contains("integrity") || haystack.contains("security") || haystack.contains("shamiko") -> ModuleIconType.SECURITY
            haystack.contains("dns") || haystack.contains("cert") -> ModuleIconType.DNS
            haystack.contains("hosts") || haystack.contains("network") -> ModuleIconType.NETWORK
            haystack.contains("audio") || haystack.contains("viper") || haystack.contains("dolby") -> ModuleIconType.AUDIO
            else -> ModuleIconType.SYSTEM
        }
    }
}
