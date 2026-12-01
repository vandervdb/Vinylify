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
import javax.inject.Inject

/** Côté de la pochette demandée, en pixels : assez pour 92 dp, léger à transmettre au lanceur. */
private const val COVER_PX = 288

/** Dessine [WidgetState] sur tous les widgets posés. */
class WidgetRenderer
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        suspend fun render(state: WidgetState) {
            val manager = AppWidgetManager.getInstance(context)
            val ids = manager.getAppWidgetIds(ComponentName(context, PlayerWidget::class.java))
            if (ids.isEmpty()) return
            val playing = (state as? WidgetState.Playing)?.nowPlaying
            val cover = playing?.let { loadCover(spotifyImageUrl(it.coverImageUri)) }
            manager.updateAppWidget(ids, views(state, cover))
        }

        private fun views(
            state: WidgetState,
            cover: Bitmap?,
        ): RemoteViews {
            val views = RemoteViews(context.packageName, R.layout.widget_medium)
            val playing = (state as? WidgetState.Playing)?.nowPlaying
            val sounding = playing != null && !playing.isPaused
            views.setImageViewBitmap(R.id.widget_art, widgetArtwork(cover, sounding, context.resources.displayMetrics.density))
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
            views.setImageViewResource(R.id.widget_play, if (sounding) R.drawable.ic_widget_pause else R.drawable.ic_widget_play)
            views.setContentDescription(
                R.id.widget_play,
                context.getString(if (sounding) R.string.content_desc_pause else R.string.content_desc_play),
            )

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
                PlayerWidget.intent(context, action),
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
            return (context.imageLoader.execute(request).drawable as? BitmapDrawable)?.bitmap
        }
    }
