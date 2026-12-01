package org.vander.android.vinylify

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.vander.android.vinylify.data.history.scheduleHistorySync
import org.vander.android.vinylify.feature.widget.WidgetUpdates
import javax.inject.Inject
import org.vander.android.vinylify.util.coverImageLoader

@HiltAndroidApp
class MainApplication :
    Application(),
    ImageLoaderFactory {
    @Inject
    lateinit var widgetUpdates: WidgetUpdates

    override fun onCreate() {
        super.onCreate()
        widgetUpdates.start(CoroutineScope(SupervisorJob() + Dispatchers.Main))
        scheduleHistorySync(this)
    }

    override fun newImageLoader(): ImageLoader = coverImageLoader(this)
}
