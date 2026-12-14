package org.vander.android.vinylify.feature

import androidx.compose.foundation.clickable
import androidx.compose.runtime.Composable
import androidx.compose.runtime.staticCompositionLocalOf
import androidx.compose.ui.Modifier

/** Où mènent un titre (son album) et un nom d'artiste, d'où qu'on les touche. */
class MediaLinks(
    val openAlbum: (id: String) -> Unit = {},
    val openArtist: (id: String) -> Unit = {},
)

val LocalMediaLinks = staticCompositionLocalOf { MediaLinks() }

/** `null` tant que l'identifiant manque (fichier local, publicité) : rien vers quoi naviguer. */
@Composable
fun albumLink(id: String?): (() -> Unit)? {
    val links = LocalMediaLinks.current
    return id?.takeIf { it.isNotBlank() }?.let { known -> { links.openAlbum(known) } }
}

@Composable
fun artistLink(id: String?): (() -> Unit)? {
    val links = LocalMediaLinks.current
    return id?.takeIf { it.isNotBlank() }?.let { known -> { links.openArtist(known) } }
}

/** Sans destination, pas de zone cliquable : le toucher revient à la ligne qui porte le texte. */
fun Modifier.link(onClick: (() -> Unit)?): Modifier = if (onClick == null) this else clickable(onClick = onClick)
