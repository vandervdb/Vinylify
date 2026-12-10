package org.vander.android.vinylify.wearprotocol

import kotlinx.serialization.Serializable
import kotlinx.serialization.json.Json

/** Chemin de l'état que le téléphone publie de lui-même quand la lecture change. */
const val STATE_PATH = "/vinylify/state"

/** Clé de l'état dans l'élément publié sous [STATE_PATH]. */
const val STATE_KEY = "state"

private const val COMMAND_PREFIX = "/vinylify/command/"

/** Ce que la montre demande ; le téléphone répond par un [WearState]. */
enum class WearCommand {
    Refresh,
    TogglePlayPause,
    Next,
    Previous,
    ToggleSave,
    ;

    val path: String get() = COMMAND_PREFIX + name

    companion object {
        fun fromPath(path: String): WearCommand? = entries.firstOrNull { it.path == path }
    }
}

enum class WearStatus { Playing, Idle, Disconnected }

@Serializable
data class WearState(
    val status: WearStatus,
    val title: String = "",
    val artist: String = "",
    val isPaused: Boolean = true,
    /** `null` : le téléphone n'a pas pu le savoir. */
    val saved: Boolean? = null,
    /** Position au moment de l'envoi. */
    val positionMs: Long = 0,
    val durationMs: Long = 0,
) {
    /**
     * Position [elapsedMs] après la réception. La montre compte avec sa propre horloge : celle du
     * téléphone ne lui dit rien.
     */
    fun positionAfter(elapsedMs: Long): Long {
        val position = if (isPaused) positionMs else positionMs + elapsedMs
        return if (durationMs > 0) position.coerceIn(0, durationMs) else position.coerceAtLeast(0)
    }

    fun encode(): ByteArray = json.encodeToString(serializer(), this).toByteArray()

    companion object {
        private val json = Json { ignoreUnknownKeys = true }

        /** `null` si le message est illisible, par exemple entre deux versions trop éloignées. */
        fun decode(bytes: ByteArray): WearState? = runCatching { json.decodeFromString(serializer(), bytes.decodeToString()) }.getOrNull()
    }
}
