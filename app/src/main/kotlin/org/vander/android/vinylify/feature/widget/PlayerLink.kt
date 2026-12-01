package org.vander.android.vinylify.feature.widget

import org.vander.spotify.android.SpotifyPlayer
import javax.inject.Inject
import javax.inject.Singleton

/**
 * Qui se sert de la liaison App Remote, partagée par l'application et le widget : elle n'est
 * fermée que quand plus personne ne la tient. Sans cela, le widget couperait le lecteur de
 * l'application, ou l'inverse.
 */
@Singleton
class PlayerLink
    @Inject
    constructor(
        private val player: SpotifyPlayer,
    ) {
        private var holders = 0

        /** Quelqu'un tient la liaison. */
        val held: Boolean
            @Synchronized get() = holders > 0

        @Synchronized
        fun retain() {
            holders++
        }

        @Synchronized
        fun release() {
            if (holders > 0 && --holders == 0) player.disconnect()
        }
    }
