package org.vander.android.vinylify.component

import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Audiotrack
import androidx.compose.material.icons.filled.Error
import androidx.compose.runtime.Composable
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.painter.Painter
import androidx.compose.ui.graphics.vector.rememberVectorPainter
import androidx.compose.ui.layout.ContentScale
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.painterResource
import androidx.compose.ui.tooling.preview.Preview
import androidx.compose.ui.unit.dp
import coil.compose.AsyncImage
import coil.request.ImageRequest
import org.vander.android.vinylify.R

@Composable
fun SpotifyTrackCover(
    modifier: Modifier = Modifier,
    imageUri: String? = null,
    painter: Painter? = null,
    model: Any? = null,
    /** Clé sous laquelle Coil garde cette image, quelle que soit sa taille : un autre écran peut s'en servir de placeholder. */
    memoryCacheKey: String? = null,
    /** Clé d'une image déjà en cache (voir [memoryCacheKey]), affichée en attendant la bonne taille. */
    placeholderMemoryCacheKey: String? = null,
) {
    val shape =
        RoundedCornerShape(
            topEnd = 4.dp,
            topStart = 4.dp,
            bottomEnd = 4.dp,
            bottomStart = 4.dp,
        )

    if (painter != null) {
        Image(
            painter = painter,
            contentDescription = null,
            modifier = modifier.clip(shape),
            contentScale = ContentScale.Crop,
        )
        return
    }

    val request =
        ImageRequest
            .Builder(LocalContext.current)
            .data(model ?: imageUri)
            .memoryCacheKey(memoryCacheKey)
            .placeholderMemoryCacheKey(placeholderMemoryCacheKey)
            .crossfade(true)
            .build()

    AsyncImage(
        model = request,
        contentDescription = null,
        placeholder = rememberVectorPainter(Icons.Default.Audiotrack),
        error = rememberVectorPainter(Icons.Default.Error),
        contentScale = ContentScale.Crop,
        modifier = modifier.clip(shape),
    )
}

@Preview(showBackground = true)
@Composable
fun SpotifyTrackCoverPreview() {
    val painter = painterResource(id = R.drawable.mr_scurff_test_cover)
    val modifier = Modifier.size(48.dp)
    SpotifyTrackCover(modifier, null, painter)
}
