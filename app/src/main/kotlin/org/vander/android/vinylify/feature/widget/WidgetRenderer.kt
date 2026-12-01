package org.vander.android.vinylify.feature.widget

import android.app.PendingIntent
import android.appwidget.AppWidgetManager
import android.content.ComponentName
import android.content.Context
import android.content.Intent
import android.graphics.Bitmap
import android.graphics.drawable.BitmapDrawable
import android.os.SystemClock
import android.view.View
import android.widget.RemoteViews
import coil.imageLoader
import coil.request.ImageRequest
import dagger.hilt.android.qualifiers.ApplicationContext
import org.vander.android.vinylify.MainActivity
import org.vander.android.vinylify.R
import org.vander.android.vinylify.feature.player.interpolatePosition
import org.vander.android.vinylify.util.spotifyImageUrl
import kotlinx.coroutines.withTimeoutOrNull
import org.vander.spotify.SpotifyClient
import javax.inject.Inject

/** Côté de la pochette demandée, en pixels : assez pour la platine du grand format, léger à transmettre au lanceur. */
private const val COVER_PX = 400

private const val SAVED_TIMEOUT_MS = 1_500L

/** Dessine [WidgetState] sur tous les widgets posés. */
class WidgetRenderer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
        private val spotify: SpotifyClient,
    ) {
        /**
         * @param live la suite arrivera d'elle-même ; sinon la touche centrale n'affirme plus rien.
         * @return `false` si la pochette ou l'état « liké » manquent, faute de réseau en arrière-plan
         *   par exemple : [WidgetJobs] peut alors compléter l'image.
         */
        suspend fun render(
            state: WidgetState,
            live: Boolean,
        ): Boolean {
            val manager = AppWidgetManager.getInstance(context)

            fun placed(provider: Class<*>) = manager.getAppWidgetIds(ComponentName(context, provider))
            val medium = placed(PlayerWidget::class.java)
            val large = placed(PlayerWidgetLarge::class.java)
            val small = placed(PlayerWidgetSmall::class.java)
            if (medium.isEmpty() && large.isEmpty() && small.isEmpty()) return true
            val playing = (state as? WidgetState.Playing)?.nowPlaying
            val url = playing?.let { spotifyImageUrl(it.coverImageUri) }
            val cover = loadCover(url)
            var complete = url == null || cover != null

            // Les deux petits formats montrent la même image, avec des commandes différentes.
            for ((ids, layout) in listOf(medium to R.layout.widget_medium, small to R.layout.widget_small)) {
                if (ids.isEmpty()) continue
                val views = views(layout, state, live)
                val sounding = playing != null && !playing.isPaused
                views.setImageViewBitmap(R.id.widget_art, widgetArtwork(cover, sounding, context.resources.displayMetrics.density))
                manager.updateAppWidget(ids, views)
            }
            if (large.isNotEmpty()) {
                val views = views(R.layout.widget_large, state, live)
                val progress =
                    playing
                        ?.takeIf { !it.isPaused && it.durationMs > 0 }
                        ?.let { interpolatePosition(it).toFloat() / it.durationMs }
                views.setImageViewBitmap(R.id.widget_art, widgetDeck(cover, progress))
                // Seul le grand format porte le cœur : l'état n'est demandé que s'il est posé.
                val known = playing?.track?.let { withTimeoutOrNull(SAVED_TIMEOUT_MS) { spotify.isSaved(it).getOrNull() } }
                if (playing?.track != null && known == null) complete = false
                val saved = known == true
                views.setImageViewResource(R.id.widget_heart, if (saved) R.drawable.ic_widget_heart_filled else R.drawable.ic_widget_heart)
                views.setContentDescription(
                    R.id.widget_heart,
                    context.getString(if (saved) R.string.content_desc_remove_from_library else R.string.content_desc_save_to_library),
                )
                views.setViewVisibility(R.id.widget_heart, if (playing == null) View.GONE else View.VISIBLE)
                views.setOnClickPendingIntent(R.id.widget_heart, command(WidgetAction.ToggleSave))
                manager.updateAppWidget(large, views)
            }
            return complete
        }

        /** Ce que les formats ont en commun : textes, compteur et touches. Un format sans l'une de ces vues l'ignore. */
        private fun views(
            layout: Int,
            state: WidgetState,
            live: Boolean,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, layout)
            val playing = (state as? WidgetState.Playing)?.nowPlaying
            val sounding = playing != null && !playing.isPaused
            val title =
                playing?.title
                    ?: context.getString(if (state is WidgetState.Disconnected) R.string.widget_disconnected else R.string.player_nothing_playing)
            val subtitle =
                playing?.artist
                    ?: context.getString(if (state is WidgetState.Disconnected) R.string.widget_disconnected_hint else R.string.widget_idle_hint)
            views.setTextViewText(R.id.widget_title, title)
            views.setTextViewText(R.id.widget_artist, subtitle)

            views.setViewVisibility(R.id.widget_counter, if (playing == null) View.GONE else View.VISIBLE)
            if (playing != null) {
                val base = SystemClock.elapsedRealtime() - interpolatePosition(playing)
                views.setChronometer(R.id.widget_counter, base, null, sounding)
            }
            val (icon, label) =
                when {
                    !live -> R.drawable.ic_widget_play_pause to R.string.widget_play_pause
                    sounding -> R.drawable.ic_widget_pause to R.string.content_desc_pause
                    else -> R.drawable.ic_widget_play to R.string.content_desc_play
                }
            views.setImageViewResource(R.id.widget_play, icon)
            views.setContentDescription(R.id.widget_play, context.getString(label))

            views.setOnClickPendingIntent(R.id.widget_previous, command(WidgetAction.Previous))
            views.setOnClickPendingIntent(R.id.widget_play, command(WidgetAction.TogglePlayPause))
            views.setOnClickPendingIntent(R.id.widget_next, command(WidgetAction.Next))
            views.setOnClickPendingIntent(R.id.widget_root, openApp())
            return views
        }

        private fun command(action: WidgetAction): PendingIntent =
            PendingIntent.getBroadcast(
                context,
                action.ordinal,
                PlayerWidgetReceiver.intent(context, action),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        /** Comme un appui sur l'icône : l'application reprend là où elle en était. */
        private fun openApp(): PendingIntent =
            PendingIntent.getActivity(
                context,
                0,
                Intent(context, MainActivity::class.java)
                    .setAction(Intent.ACTION_MAIN)
                    .addCategory(Intent.CATEGORY_LAUNCHER)
                    .addFlags(Intent.FLAG_ACTIVITY_NEW_TASK or Intent.FLAG_ACTIVITY_RESET_TASK_IF_NEEDED),
                PendingIntent.FLAG_IMMUTABLE or PendingIntent.FLAG_UPDATE_CURRENT,
            )

        private suspend fun loadCover(url: String?): Bitmap? {
            if (url == null) return null
            // Dessinée sur un Canvas logiciel : une image matérielle ne pourrait pas l'être.
            val request = ImageRequest.Builder(context).data(url).size(COVER_PX).allowHardware(false).build()
            val result = context.imageLoader.execute(request)
            return (result.drawable as? BitmapDrawable)?.bitmap
        }
    }
