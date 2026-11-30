package org.vander.android.vinylify

import android.app.Application
import coil.ImageLoader
import coil.ImageLoaderFactory
import dagger.hilt.android.HiltAndroidApp
import org.vander.android.vinylify.util.coverImageLoader

@HiltAndroidApp
class MainApplication :
    Application(),
    ImageLoaderFactory {
    override fun newImageLoader(): ImageLoader = coverImageLoader(this)
}
