package org.vander.android.vinylify

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import com.google.firebase.FirebaseApp
import com.google.firebase.analytics.FirebaseAnalytics
import com.google.firebase.crashlytics.FirebaseCrashlytics
import com.google.firebase.perf.FirebasePerformance
import dagger.hilt.android.HiltAndroidApp
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import org.vander.android.vinylify.data.history.scheduleHistorySync
import org.vander.android.vinylify.feature.wear.WearUpdates
import org.vander.android.vinylify.feature.widget.WidgetUpdates
import javax.inject.Inject
import org.vander.android.vinylify.util.coverImageLoader

@HiltAndroidApp
class MainApplication :
    Application(),
    ImageLoaderFactory {
    @Inject
    lateinit var widgetUpdates: WidgetUpdates

    @Inject
    lateinit var wearUpdates: WearUpdates

    override fun onCreate() {
        super.onCreate()
        configureFirebase()
        val appScope = CoroutineScope(SupervisorJob() + Dispatchers.Main)
        widgetUpdates.start(appScope)
        wearUpdates.start(appScope)
        scheduleHistorySync(this)
    }

    // Sans google-services.json, Firebase n'est pas initialisé : on ne touche à rien.
    // Collecte désactivée en debug pour ne pas polluer les statistiques.
    private fun configureFirebase() {
        if (FirebaseApp.getApps(this).isEmpty()) return
        val enabled = !BuildConfig.DEBUG
        FirebaseCrashlytics.getInstance().isCrashlyticsCollectionEnabled = enabled
        FirebaseAnalytics.getInstance(this).setAnalyticsCollectionEnabled(enabled)
        FirebasePerformance.getInstance().isPerformanceCollectionEnabled = enabled
    }

    override fun newImageLoader(): ImageLoader = coverImageLoader(this)
}
