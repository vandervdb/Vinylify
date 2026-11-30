package org.vander.android.vinylify.feature.player

import android.media.AudioDeviceInfo
import android.media.audiofx.Visualizer
import kotlin.math.abs
import kotlin.math.max
import kotlin.random.Random

/** Dispersion minimale, en millibels : en dessous, un son presque constant agiterait les aiguilles. */
private const val MIN_DEVIATION_MB = 150f

/** Largeur du cadran, en dispersions : plus elle est petite, plus les aiguilles voyagent. */
private const val DIAL_DEVIATIONS = 3.5f

/** Temps d'adaptation au niveau habituel du titre, puis à l'ampleur de ses variations. */
private const val MEAN_MEMORY_MS = 3_000f
private const val DEVIATION_MEMORY_MS = 4_000f

/** Sans signal aussi longtemps pendant la lecture, le son ne passe pas par ce téléphone. */
private const val NO_SIGNAL_MS = 3_000L

private const val SILENT_SAMPLE: Byte = -128

/**
 * Retard des aiguilles en Bluetooth. Le son est mesuré au mixage, avant la liaison : Android
 * annonçait 271 ms de latence de sortie sur le téléphone d'essai, et l'inertie des aiguilles en
 * fait déjà une petite part.
 */
private const val BLUETOOTH_DELAY_MS = 250L

/** La sortie peut changer en cours de lecture : on la reconsulte à cet intervalle. */
private const val OUTPUT_CHECK_MS = 1_000L

/** Retard à appliquer aux aiguilles pour une sortie son parmi [outputTypes] (`AudioDeviceInfo.TYPE_*`). */
internal fun outputDelayMs(outputTypes: List<Int>): Long {
    val wireless =
        outputTypes.any {
            it == AudioDeviceInfo.TYPE_BLUETOOTH_A2DP ||
                it == AudioDeviceInfo.TYPE_BLE_HEADSET ||
                it == AudioDeviceInfo.TYPE_BLE_SPEAKER
        }
    return if (wireless) BLUETOOTH_DELAY_MS else 0L
}

/** Rend chaque relevé avec un retard : ce que l'on entend maintenant a été mesuré un peu plus tôt. */
internal class DelayLine {
    private val pending = ArrayDeque<Pair<Long, Float?>>()
    private var current: Float? = 0f

    fun push(
        nowMs: Long,
        level: Float?,
        delayMs: Long,
    ): Float? {
        pending.addLast(nowMs to level)
        while (pending.isNotEmpty() && nowMs - pending.first().first >= delayMs) current = pending.removeFirst().second
        return current
    }
}

/**
 * Ramène un niveau en millibels entre 0 et 1 : le niveau habituel des dernières secondes tombe au
 * milieu du cadran, et l'écart habituel autour de lui fixe l'échelle. La mesure dépend du volume,
 * de la sortie et du titre : avec une échelle fixe, les aiguilles resteraient serrées d'un côté.
 */
internal class LevelNormalizer {
    private var mean = Float.NaN
    private var deviation = MIN_DEVIATION_MB * 1.5f

    fun normalize(
        rmsMb: Int,
        elapsedMs: Long,
    ): Float {
        val level = rmsMb.toFloat()
        if (mean.isNaN()) mean = level
        mean += (level - mean) * (elapsedMs / MEAN_MEMORY_MS).coerceAtMost(1f)
        deviation += (abs(level - mean) - deviation) * (elapsedMs / DEVIATION_MEMORY_MS).coerceAtMost(1f)
        val span = DIAL_DEVIATIONS * max(deviation, MIN_DEVIATION_MB)
        return (0.5f + (level - mean) / span).coerceIn(0f, 1f)
    }
}

/**
 * Variation aléatoire et lissée propre à une aiguille. La mesure d'Android est mono : sans elle, les
 * deux cadrans bougeraient à l'identique.
 */
internal class ChannelJitter(
    private val random: Random,
) {
    private var value = 0f
    private var target = 0f
    private var steps = 0

    /** Facteur à appliquer au niveau, appelé à chaque pas de simulation. */
    fun next(): Float {
        if (steps-- <= 0) {
            target = random.nextFloat() * 2f - 1f
            steps = random.nextInt(MIN_STEPS, MAX_STEPS)
        }
        value += (target - value) * 0.25f
        return 1f + value * AMPLITUDE
    }

    companion object {
        const val AMPLITUDE = 0.18f
        private const val MIN_STEPS = 4
        private const val MAX_STEPS = 12
    }
}

/**
 * Niveau du mixage de sortie du téléphone, lu avec [Visualizer]. Demande la permission
 * `RECORD_AUDIO` ; aucun son n'est enregistré ni conservé.
 */
internal class AudioLevelMeter private constructor(
    private val visualizer: Visualizer,
    private val outputDelay: () -> Long,
    openedAtMs: Long,
) {
    private val delayLine = DelayLine()
    private var delayMs = outputDelay()
    private var delayCheckedMs = openedAtMs
    private val normalizer = LevelNormalizer()
    private val waveform = ByteArray(visualizer.captureSize)
    private val measurement = Visualizer.MeasurementPeakRms()
    private var lastReadMs = openedAtMs
    private var lastSignalMs = openedAtMs

    /**
     * Niveau de 0 à 1, accordé à ce que l'on entend ; `null` quand aucun son ne passe par le
     * téléphone depuis [NO_SIGNAL_MS].
     */
    fun read(nowMs: Long): Float? {
        if (nowMs - delayCheckedMs >= OUTPUT_CHECK_MS) {
            delayCheckedMs = nowMs
            delayMs = outputDelay()
        }
        return delayLine.push(nowMs, measure(nowMs), delayMs)
    }

    private fun measure(nowMs: Long): Float? {
        val elapsed = nowMs - lastReadMs
        lastReadMs = nowMs
        if (visualizer.getWaveForm(waveform) != Visualizer.SUCCESS) return null
        // La mesure reste figée sur sa dernière valeur pendant un silence : la forme d'onde, elle, s'aplatit.
        if (waveform.all { it == SILENT_SAMPLE }) return if (nowMs - lastSignalMs > NO_SIGNAL_MS) null else 0f
        lastSignalMs = nowMs
        if (visualizer.getMeasurementPeakRms(measurement) != Visualizer.SUCCESS) return null
        return normalizer.normalize(measurement.mRms, elapsed)
    }

    fun release() = visualizer.release()

    companion object {
        /** `null` si l'appareil refuse l'accès au mixage de sortie : les aiguilles restent simulées. */
        fun open(
            nowMs: Long,
            outputDelay: () -> Long,
        ): AudioLevelMeter? =
            runCatching {
                val visualizer = Visualizer(0)
                try {
                    visualizer.enabled = false
                    visualizer.captureSize = Visualizer.getCaptureSizeRange()[0]
                    // Amplifie la forme d'onde, pour qu'elle ne soit plate qu'au vrai silence.
                    visualizer.scalingMode = Visualizer.SCALING_MODE_NORMALIZED
                    visualizer.measurementMode = Visualizer.MEASUREMENT_MODE_PEAK_RMS
                    visualizer.enabled = true
                    AudioLevelMeter(visualizer, outputDelay, nowMs)
                } catch (failure: RuntimeException) {
                    visualizer.release()
                    throw failure
                }
            }.getOrNull()
    }
}
