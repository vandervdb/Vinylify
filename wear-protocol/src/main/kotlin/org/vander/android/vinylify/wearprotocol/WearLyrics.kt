package org.vander.android.vinylify.wearprotocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** La montre demande les paroles du titre en cours ; le téléphone répond par un [WearLyrics]. */
const val LYRICS_PATH = "/vinylify/lyrics"

enum class WearLyricsStatus { Synced, NotSynced, Instrumental, NotFound, Failed }

@Serializable
data class WearLine(
    val startMs: Long,
    val text: String,
)

@Serializable
data class WearLyrics(
    val status: WearLyricsStatus,
    /** Titre auquel ces paroles répondent : une réponse tardive ne doit pas passer pour le suivant. */
    val title: String = "",
    val lines: List<WearLine> = emptyList(),
) {
    /** Indice de la ligne chantée à [positionMs], `-1` avant la première. [lines] est trié. */
    fun lineIndexAt(positionMs: Long): Int = lines.indexOfLast { it.startMs <= positionMs }

    fun encode(): ByteArray = json.encodeToString(serializer(), this).toByteArray()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        fun decode(bytes: ByteArray): WearLyrics? = runCatching { json.decodeFromString(serializer(), bytes.decodeToString()) }.getOrNull()
    }
}
