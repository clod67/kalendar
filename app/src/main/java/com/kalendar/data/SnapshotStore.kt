package com.kalendar.data

import kotlinx.serialization.json.Json
import java.io.File

class SnapshotStore(
    private val file: File,
    private val seed: () -> AppSnapshot,
) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    fun load(): AppSnapshot = runCatching {
        if (!file.exists()) return@runCatching seed()
        json.decodeFromString<AppSnapshot>(file.readText())
    }.getOrElse { seed() }

    fun save(snapshot: AppSnapshot) {
        runCatching {
            file.parentFile?.mkdirs()
            file.writeText(json.encodeToString(AppSnapshot.serializer(), snapshot))
        }
    }
}
