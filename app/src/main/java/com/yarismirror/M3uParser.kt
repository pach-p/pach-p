package com.yarismirror

import android.util.Base64
import org.json.JSONArray
import org.json.JSONObject

object M3uParser {
    fun parse(content: String): JSONArray {
        val output = JSONArray()
        var pendingTitle = "ช่องใหม่"
        var pendingGroup = "ไม่จัดกลุ่ม"
        var pendingLogo = ""
        var pendingTvgId = ""
        var pendingArtist = ""

        fun attr(line: String, key: String): String {
            val regex = Regex("""(?:^|\\s)$key="([^"]*)"""", RegexOption.IGNORE_CASE)
            return regex.find(line)?.groupValues?.getOrNull(1)?.trim().orEmpty()
        }

        content.lineSequence().map { it.trim() }.forEach { line ->
            when {
                line.startsWith("#EXTINF", true) -> {
                    val comma = line.indexOf(',')
                    pendingTitle = if (comma >= 0 && comma < line.length - 1) line.substring(comma + 1).trim() else "ช่องใหม่"
                    pendingGroup = attr(line, "group-title").ifBlank { "ไม่จัดกลุ่ม" }
                    pendingLogo = attr(line, "tvg-logo")
                    pendingTvgId = attr(line, "tvg-id")
                    pendingArtist = attr(line, "tvg-name")
                    if (pendingTitle.isBlank()) pendingTitle = pendingArtist.ifBlank { "ช่องใหม่" }
                }
                line.startsWith("#EXTGRP:", true) -> {
                    pendingGroup = line.substringAfter(':').trim().ifBlank { "ไม่จัดกลุ่ม" }
                }
                line.startsWith("#") || line.isBlank() -> Unit
                line.startsWith("http://", true) || line.startsWith("https://", true) -> {
                    output.put(
                        JSONObject()
                            .put("title", pendingTitle)
                            .put("url", line)
                            .put("group", pendingGroup)
                            .put("logo", pendingLogo)
                            .put("tvgId", pendingTvgId)
                            .put("tvgName", pendingArtist)
                            .put("favorite", false)
                    )
                    pendingTitle = "ช่องใหม่"
                    pendingGroup = "ไม่จัดกลุ่ม"
                    pendingLogo = ""
                    pendingTvgId = ""
                    pendingArtist = ""
                }
            }
        }
        return output
    }

    fun groupId(group: String): String =
        "group:" + Base64.encodeToString(group.toByteArray(Charsets.UTF_8), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING)

    fun decodeGroupId(id: String): String? {
        if (!id.startsWith("group:")) return null
        return try {
            String(Base64.decode(id.removePrefix("group:"), Base64.URL_SAFE or Base64.NO_WRAP or Base64.NO_PADDING), Charsets.UTF_8)
        } catch (_: Exception) {
            null
        }
    }
}