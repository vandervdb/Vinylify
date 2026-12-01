package org.vander.android.vinylify.data.crate

/** Ce que l'on feuillette : les titres likés, les playlists, ou ce qui n'a pas tourné depuis longtemps. */
enum class CrateSource { Liked, Playlists, Forgotten }

enum class RecordKind { Track, Album, Playlist }

/**
 * Un disque du bac.
 *
 * @property subtitle artistes d'un titre ou d'un album ; `null` pour une playlist.
 * @property trackCount nombre de titres d'une playlist ; `0` si inconnu.
 * @property position rang dans la collection d'origine, nécessaire pour lire la suite des titres likés.
 * @property lastPlayedAtMs `null` : aucune écoute notée sur ce téléphone.
 */
data class CrateRecord(
    val kind: RecordKind,
    val id: String,
    val title: String,
    val subtitle: String? = null,
    val coverUrl: String? = null,
    val trackCount: Int = 0,
    val position: Int = 0,
    val lastPlayedAtMs: Long? = null,
) {
    /** Unique dans une sélection : un titre et un album peuvent partager un identifiant. */
    val key: String get() = "${kind.name}:$id"
}
