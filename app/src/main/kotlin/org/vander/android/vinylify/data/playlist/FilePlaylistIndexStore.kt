package org.vander.android.vinylify.data.playlist

import co.touchlab.kermit.Logger
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.withContext
import kotlinx.serialization.json.Json
import java.io.File

/**
 * Un fichier JSON dans `noBackupFilesDir` : l'index se reconstruit, il n'a rien à faire dans une
 * sauvegarde. Un fichier illisible vaut un index vide.
 */
class FilePlaylistIndexStore(
    private val file: File,
    logger: Logger,
) : PlaylistIndexStore {
    private val log = logger.withTag("PlaylistIndexStore")
    private val json = Json { ignoreUnknownKeys = true }

    override suspend fun load(): PlaylistIndexData? =
        withContext(Dispatchers.IO) {
            if (!file.exists()) return@withContext null
            runCatching { json.decodeFromString<PlaylistIndexData>(file.readText()) }
                .onFailure { log.w { "Unreadable index (${it::class.simpleName}), ignored" } }
                .getOrNull()
        }

    override suspend fun save(data: PlaylistIndexData) {
        withContext(Dispatchers.IO) {
            runCatching {
                // Écrit à côté puis renomme : un arrêt en cours d'écriture ne laisse pas un fichier tronqué.
                val temp = File(file.parentFile, file.name + ".tmp")
                temp.writeText(json.encodeToString(PlaylistIndexData.serializer(), data))
                check(temp.renameTo(file)) { "rename failed" }
            }.onFailure { log.w { "Index not saved (${it::class.simpleName})" } }
        }
    }
}
