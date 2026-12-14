package org.vander.android.vinylify.feature.player

import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import org.vander.spotify.model.Playlist
import org.vander.spotify.model.PlaylistId

class PlaylistPickerTest {
    private fun playlist(
        name: String,
        ownerId: String? = "moi",
        collaborative: Boolean = false,
    ) = Playlist(PlaylistId(name), name, ownerId = ownerId, collaborative = collaborative)

    @Test
    fun `on peut ecrire dans ses playlists`() {
        assertTrue(playlist("a", ownerId = "moi").isEditableBy("moi"))
    }

    @Test
    fun `on ne peut pas ecrire dans la playlist d'un autre`() {
        assertFalse(playlist("a", ownerId = "autre").isEditableBy("moi"))
    }

    @Test
    fun `une playlist collaborative d'un autre reste modifiable`() {
        assertTrue(playlist("a", ownerId = "autre", collaborative = true).isEditableBy("moi"))
    }

    @Test
    fun `sans proprietaire connu on ne la propose pas`() {
        assertFalse(playlist("a", ownerId = null).isEditableBy("moi"))
    }

    @Test
    fun `la recherche ignore la casse et les espaces autour`() {
        val all = listOf(playlist("Late Night"), playlist("House"), playlist("Nuit blanche"))

        assertEquals(listOf("Late Night"), all.matching("  night ").map { it.name })
    }

    @Test
    fun `une recherche vide garde tout`() {
        val all = listOf(playlist("A"), playlist("B"))

        assertEquals(all, all.matching("   "))
    }
}
