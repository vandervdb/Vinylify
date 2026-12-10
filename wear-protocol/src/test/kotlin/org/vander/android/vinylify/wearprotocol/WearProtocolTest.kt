package org.vander.android.vinylify.wearprotocol

import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Test

class WearProtocolTest {
    private val playing =
        WearState(WearStatus.Playing, "Marée basse", "Elia Faure", isPaused = false, saved = true, positionMs = 1_000, durationMs = 5_000)

    @Test
    fun `un etat survit a l'aller-retour`() {
        assertEquals(playing, WearState.decode(playing.encode()))
    }

    @Test
    fun `un message illisible ne donne rien`() {
        assertNull(WearState.decode("En pause".toByteArray()))
    }

    @Test
    fun `un champ inconnu est ignore`() {
        val bytes = """{"status":"Idle","nouveau":1}""".toByteArray()

        assertEquals(WearState(WearStatus.Idle), WearState.decode(bytes))
    }

    @Test
    fun `la position avance en lecture et s'arrete a la fin du titre`() {
        assertEquals(3_000, playing.positionAfter(2_000))
        assertEquals(5_000, playing.positionAfter(60_000))
    }

    @Test
    fun `la position ne bouge pas en pause`() {
        assertEquals(1_000, playing.copy(isPaused = true).positionAfter(2_000))
    }

    @Test
    fun `chaque commande se retrouve par son chemin`() {
        WearCommand.entries.forEach { assertEquals(it, WearCommand.fromPath(it.path)) }
        assertNull(WearCommand.fromPath("/vinylify/command/Inconnue"))
    }
}
