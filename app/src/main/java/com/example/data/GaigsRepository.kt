package com.example.data

import android.content.Context
import com.example.domain.model.CreatorLibraryIndex
import com.example.domain.model.CreatorLibraryItem
import com.example.domain.model.GaigsPersistedState
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.encodeToString
import kotlinx.serialization.json.Json
import java.io.File

class GaigsRepository(private val context: Context) {
    private val json = Json {
        ignoreUnknownKeys = true
        encodeDefaults = true
        prettyPrint = false
    }

    private val stateFile: File
        get() = File(context.filesDir, "gaigs_state_v1.json")

    suspend fun loadState(): GaigsPersistedState = withContext(Dispatchers.IO) {
        if (!stateFile.exists()) return@withContext GaigsPersistedState()
        runCatching {
            json.decodeFromString<GaigsPersistedState>(stateFile.readText(Charsets.UTF_8))
        }.getOrElse {
            GaigsPersistedState()
        }
    }

    suspend fun saveState(state: GaigsPersistedState) = withContext(Dispatchers.IO) {
        runCatching {
            stateFile.writeText(json.encodeToString(state), Charsets.UTF_8)
        }
    }

    suspend fun clearState() = withContext(Dispatchers.IO) {
        if (stateFile.exists()) stateFile.delete()
    }

    suspend fun loadCreatorLibrary(): CreatorLibraryIndex = withContext(Dispatchers.IO) {
        runCatching {
            val raw = context.assets.open("creator_library.json").bufferedReader(Charsets.UTF_8).use { it.readText() }
            val parsed = json.decodeFromString<CreatorLibraryIndex>(raw)
            // Normalize folder labels onto nested items so search/filtering stays clean
            val normalizedFolders = parsed.folders.map { folder ->
                folder.copy(
                    items = folder.items.map { item ->
                        item.copy(folder = folder.name, folderId = folder.id)
                    }
                )
            }
            val normalizedRoot = parsed.rootFiles.map { it.copy(folder = "Drive root", folderId = "root") }
            parsed.copy(rootFiles = normalizedRoot, folders = normalizedFolders)
        }.getOrElse {
            CreatorLibraryIndex()
        }
    }

    fun allLibraryItems(index: CreatorLibraryIndex): List<CreatorLibraryItem> {
        val nested = index.folders.flatMap { it.items }
        return index.rootFiles + nested
    }
}
