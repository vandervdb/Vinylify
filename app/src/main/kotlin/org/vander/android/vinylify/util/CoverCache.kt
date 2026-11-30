package org.vander.android.vinylify.util

import android.content.Context
import coil.ImageLoader
import coil.disk.DiskCache
import coil.memory.MemoryCache
import coil.request.ImageRequest

private const val MEMORY_SHARE = 0.25
private const val DISK_BYTES = 100L * 1024 * 1024

/** Côté des grandes pochettes de Spotify, en pixels. */
private const val LARGE_COVER_PX = 640

/**
 * Les adresses d'images de Spotify désignent un contenu qui ne change pas : une pochette
 * téléchargée est gardée sur l'appareil, quoi que disent les en-têtes HTTP.
 */
fun coverImageLoader(context: Context): ImageLoader =
    ImageLoader
        .Builder(context)
        .memoryCache { MemoryCache.Builder(context).maxSizePercent(MEMORY_SHARE).build() }
        .diskCache {
            DiskCache
                .Builder()
                .directory(context.cacheDir.resolve("covers"))
                .maxSizeBytes(DISK_BYTES)
                .build()
        }.respectCacheHeaders(false)
        .build()

/**
 * Requête d'une grande pochette. Le préchargement et l'affichage passent par elle : même clé et
 * même taille, donc l'image préchargée est retrouvée en mémoire sans nouveau chargement.
 */
fun largeCoverRequest(
    context: Context,
    url: String?,
): ImageRequest =
    ImageRequest
        .Builder(context)
        .data(url)
        .memoryCacheKey(url?.let { "large:$it" })
        .placeholderMemoryCacheKey(url?.let { "large:$it" })
        .size(LARGE_COVER_PX)
        .build()
