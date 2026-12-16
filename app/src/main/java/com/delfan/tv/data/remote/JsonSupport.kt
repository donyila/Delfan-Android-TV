package com.delfan.tv.data.remote

import org.json.JSONArray
import org.json.JSONObject

/** Tolerant JSON helpers for the loosely typed original API. */
object JsonSupport {

    fun JSONObject.stringOrNull(name: String): String? {
        if (!has(name) || isNull(name)) return null
        val value = opt(name) ?: return null
        return value.toString().takeIf { it.isNotBlank() && it != "null" }
    }

    fun JSONObject.string(name: String, fallback: String = ""): String = stringOrNull(name) ?: fallback

    fun JSONObject.intOrNull(name: String): Int? {
        val raw = stringOrNull(name) ?: return null
        return raw.trim().toIntOrNull()
    }

    fun JSONObject.doubleOrNull(name: String): Double? {
        val raw = stringOrNull(name) ?: return null
        return raw.trim().replace(',', '.').toDoubleOrNull()
    }

    fun JSONObject.boolFlag(name: String): Boolean =
        stringOrNull(name)?.trim()?.uppercase() == "T"

    /** Some responses use a real JSON array, others put a JSON string in a field. */
    fun JSONObject.array(name: String): JSONArray {
        if (!has(name) || isNull(name)) return JSONArray()
        val value = opt(name)
        return when (value) {
            is JSONArray -> value
            is String -> runCatching {
                val trimmed = value.trim()
                if (trimmed.startsWith("[")) JSONArray(trimmed) else JSONArray()
            }.getOrDefault(JSONArray())
            else -> JSONArray()
        }
    }

    fun JSONObject.objectOrNull(name: String): JSONObject? {
        if (!has(name) || isNull(name)) return null
        return when (val value = opt(name)) {
            is JSONObject -> value
            is String -> runCatching { JSONObject(value) }.getOrNull()
            else -> null
        }
    }

    fun parseObject(raw: String): JSONObject = JSONObject(raw)

    fun parseArray(raw: String): JSONArray = JSONArray(raw)
}
