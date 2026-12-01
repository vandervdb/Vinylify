package org.vander.android.vinylify.data.crate

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test
import org.vander.android.vinylify.data.history.LastPlay
import org.vander.android.vinylify.data.history.PlayKind
import kotlin.random.Random

private const val DAY = 24L * 60 * 60 * 1_000
private const val NOW = 1_000 * DAY

class CrateSelectionTest {
    private fun record(
        id: String,
        kind: RecordKind = RecordKind.Track,
    ) = CrateRecord(kind, id, id)

    private fun played(
        id: String,
        daysAgo: Long,
        kind: PlayKind = PlayKind.Single,
    ) = LastPlay(kind, id, NOW - daysAgo * DAY, title = id)

    @Test
    fun `les disques sans ecoute notee viennent d'abord, puis du plus ancien au plus recent`() {
        val sorted =
            datedAndSorted(
                listOf(record("hier"), record("jamais1"), record("vieux"), record("jamais2")),
                listOf(played("hier", 1, PlayKind.Track), played("vieux", 200, PlayKind.Track)),
            )

        assertEquals(listOf("jamais1", "jamais2", "vieux", "hier"), sorted.map { it.id })
        assertNull(sorted.first().lastPlayedAtMs)
    }

    @Test
    fun `chaque genre de disque n'est date que par ses propres ecoutes`() {
        val sorted =
            datedAndSorted(
                listOf(record("x", RecordKind.Playlist)),
                listOf(played("x", 3, PlayKind.Track), played("x", 9, PlayKind.Playlist)),
            )

        assertEquals(NOW - 9 * DAY, sorted.single().lastPlayedAtMs)
    }

    @Test
    fun `les oublies prennent les titres hors album et les albums, pas les playlists`() {
        val records =
            forgottenRecords(
                listOf(
                    played("titre", 200),
                    played("album", 100, PlayKind.Album),
                    played("liste", 300, PlayKind.Playlist),
                    played("titre", 5, PlayKind.Track),
                ),
                NOW,
            )

        assertEquals(listOf(RecordKind.Track to "titre", RecordKind.Album to "album"), records.map { it.kind to it.id })
    }

    @Test
    fun `sans disque de plus de trois mois, les moins recemment ecoutes remplissent la liste`() {
        val plays = (1L..30L).map { played("t$it", it) }

        val records = forgottenRecords(plays, NOW)

        assertEquals(MIN_FORGOTTEN, records.size)
        assertEquals("t30", records.first().id)
    }

    @Test
    fun `tous les disques de plus de trois mois sont oublies, meme au-dela du minimum`() {
        val plays = (1L..30L).map { played("vieux$it", 100 + it) } + played("hier", 1)

        val records = forgottenRecords(plays, NOW)

        assertEquals(30, records.size)
        assertTrue(records.none { it.id == "hier" })
    }

    @Test
    fun `le disque pose reste s'il est dans la selection, sinon le premier le remplace`() {
        val records = listOf(record("a"), record("b"))

        assertEquals("b", records.onCrate(record("b").key)?.id)
        assertEquals("a", records.onCrate(record("z").key)?.id)
        assertNull(emptyList<CrateRecord>().onCrate(null))
    }

    @Test
    fun `le tirage ne rend jamais le disque de depart`() {
        val records = listOf(record("a"), record("b"), record("c"))
        val random = Random(7)

        repeat(50) { assertTrue(records.draw(record("b").key, random)?.id != "b") }
    }

    @Test
    fun `avec un seul disque le tirage le rend, et rien si la selection est vide`() {
        assertEquals("a", listOf(record("a")).draw(record("a").key)?.id)
        assertNull(emptyList<CrateRecord>().draw(null))
    }

    @Test
    fun `un tirage feuillette les suivants puis revele un autre disque`() {
        val records = listOf(record("a"), record("b"), record("c"))

        val riffle = records.riffle(record("a").key, Random(3))

        assertEquals(listOf("b", "c", "a", "b"), riffle.dropLast(1).map { it.id })
        assertTrue(riffle.last().id != "a")
        assertTrue(listOf(record("a")).riffle(record("a").key).isEmpty())
    }

    @Test
    fun `le bac se feuillette en boucle dans les deux sens`() {
        val records = listOf(record("a"), record("b"), record("c"))

        assertEquals("a", records.step(record("c").key, 1)?.id)
        assertEquals("c", records.step(record("a").key, -1)?.id)
        assertNull(emptyList<CrateRecord>().step(null, 1))
    }
}
