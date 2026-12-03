package org.vander.android.vinylify.feature.player

import android.content.Context
import androidx.datastore.preferences.core.edit
import androidx.datastore.preferences.core.floatPreferencesKey
import androidx.datastore.preferences.core.stringPreferencesKey
import androidx.datastore.preferences.preferencesDataStore
import androidx.lifecycle.ViewModel
import androidx.lifecycle.viewModelScope
import dagger.hilt.android.lifecycle.HiltViewModel
import dagger.hilt.android.qualifiers.ApplicationContext
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.first
import kotlinx.coroutines.flow.updateAndGet
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.launch
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.SupervisorJob
import kotlinx.coroutines.flow.Flow
import kotlinx.coroutines.flow.map
import javax.inject.Inject
import javax.inject.Singleton

/** Formats du Lecteur en paysage, parcourus d'un balayage horizontal hors de la platine. */
enum class LandscapeFormat { TwoColumns, ThreeColumns, Night }

/**
 * Habillage de la platine, parcouru d'un balayage vertical sur la pochette.
 * Maquettes : à plat (A, B), socle en relief avec rail métal (C, D), socle seul (E, F).
 */
enum class DeckStyle { Flat, PlinthWithRail, Plinth }

/**
 * Habillage du reste de l'écran, parcouru d'un balayage vertical hors de la platine.
 * Maquettes : à plat (A, B), panneau en creux (C, D), en creux cerclé de métal (G, H).
 */
enum class PanelStyle { Flat, Recessed, Outlined }

/**
 * Écrans du mode nuit, parcourus d'un balayage vertical hors de la platine (page Lecteur paysage,
 * planches « Épuré nuit » et « Nuit 1 » à « Nuit 5 »).
 */
enum class NightScreen { Deck, Clock, SleepTimer, Amp, Tuner, Sleeve }

/** Le format choisi et, pour chacun des deux formats habillés, ses deux styles. */
data class LandscapeLayout(
    val format: LandscapeFormat = LandscapeFormat.TwoColumns,
    val twoColumns: Styles = Styles(),
    val threeColumns: Styles = Styles(),
    /** Assombrissement du mode nuit, de 0 (aucun) à [NIGHT_DIM_MAX]. */
    val nightDim: Float = 0f,
    val nightScreen: NightScreen = NightScreen.Deck,
) {
    data class Styles(
        val deck: DeckStyle = DeckStyle.Flat,
        val panel: PanelStyle = PanelStyle.Flat,
    )

    /** Les styles du format en cours ; le mode nuit n'en a pas et reprend ceux à deux colonnes. */
    val styles: Styles get() = if (format == LandscapeFormat.ThreeColumns) threeColumns else twoColumns

    fun withStyles(transform: (Styles) -> Styles): LandscapeLayout =
        when (format) {
            LandscapeFormat.TwoColumns -> copy(twoColumns = transform(twoColumns))
            LandscapeFormat.ThreeColumns -> copy(threeColumns = transform(threeColumns))
            LandscapeFormat.Night -> this
        }
}

/**
 * Plafond de l'assombrissement : au plus sombre l'heure reste lisible, et le potentiomètre,
 * dessiné hors du voile, permet toujours de remonter.
 */
const val NIGHT_DIM_MAX = 0.9f

/** La valeur suivante de l'énumération, en boucle ; [step] vaut 1 ou -1. */
internal inline fun <reified E : Enum<E>> E.cycle(step: Int): E {
    val values = enumValues<E>()
    return values[(ordinal + step).mod(values.size)]
}

private val Context.layoutStore by preferencesDataStore(name = "player_landscape")

/** Mémorise la mise en page paysage d'une ouverture du Lecteur à l'autre. */
@Singleton
class LandscapeLayoutStore
    @Inject
    constructor(
        @ApplicationContext private val context: Context,
    ) {
        val layout: Flow<LandscapeLayout> =
            context.layoutStore.data.map { prefs ->
                LandscapeLayout(
                    format = prefs[FORMAT].toEnum(LandscapeFormat.TwoColumns),
                    twoColumns = LandscapeLayout.Styles(prefs[DECK_2].toEnum(DeckStyle.Flat), prefs[PANEL_2].toEnum(PanelStyle.Flat)),
                    threeColumns = LandscapeLayout.Styles(prefs[DECK_3].toEnum(DeckStyle.Flat), prefs[PANEL_3].toEnum(PanelStyle.Flat)),
                    nightDim = (prefs[NIGHT_DIM] ?: 0f).coerceIn(0f, NIGHT_DIM_MAX),
                    nightScreen = prefs[NIGHT_SCREEN].toEnum(NightScreen.Deck),
                )
            }

        // Propre au store, pas à l'écran : une écriture lancée juste avant de quitter le Lecteur va
        // à son terme. Une seule à la fois, dans l'ordre d'appel : la dernière valeur l'emporte.
        private val writes = CoroutineScope(SupervisorJob() + Dispatchers.IO.limitedParallelism(1))

        fun save(layout: LandscapeLayout) {
            writes.launch { write(layout) }
        }

        private suspend fun write(layout: LandscapeLayout) {
            context.layoutStore.edit { prefs ->
                prefs[FORMAT] = layout.format.name
                prefs[DECK_2] = layout.twoColumns.deck.name
                prefs[PANEL_2] = layout.twoColumns.panel.name
                prefs[DECK_3] = layout.threeColumns.deck.name
                prefs[PANEL_3] = layout.threeColumns.panel.name
                prefs[NIGHT_DIM] = layout.nightDim
                prefs[NIGHT_SCREEN] = layout.nightScreen.name
            }
        }

        private companion object {
            val FORMAT = stringPreferencesKey("format")
            val DECK_2 = stringPreferencesKey("deck_2")
            val PANEL_2 = stringPreferencesKey("panel_2")
            val DECK_3 = stringPreferencesKey("deck_3")
            val PANEL_3 = stringPreferencesKey("panel_3")
            val NIGHT_DIM = floatPreferencesKey("night_dim")
            val NIGHT_SCREEN = stringPreferencesKey("night_screen")
        }
    }

/** Un nom enregistré par une version qui n'existe plus retombe sur [default]. */
private inline fun <reified E : Enum<E>> String?.toEnum(default: E): E = enumValues<E>().firstOrNull { it.name == this } ?: default

/** La mise en page paysage, lue au démarrage et enregistrée à chaque changement, et la minuterie de l'écran nuit. */
@HiltViewModel
class LandscapeLayoutViewModel
    @Inject
    constructor(
        private val store: LandscapeLayoutStore,
        private val sleepTimer: SleepTimer,
    ) : ViewModel() {
        // Changé sur-le-champ, enregistré ensuite : deux balayages rapprochés ne se perdent pas.
        private val _layout = MutableStateFlow(LandscapeLayout())
        val layout: StateFlow<LandscapeLayout> = _layout.asStateFlow()

        /** Vrai dès le premier changement : la lecture du disque, plus lente, ne doit pas l'écraser. */
        private var changed = false

        init {
            viewModelScope.launch {
                val saved = store.layout.first()
                if (!changed) _layout.value = saved
            }
            // À zéro, la minuterie a mis en pause : la pièce s'endort, le voile descend au plancher.
            viewModelScope.launch {
                sleepTimer.finished.collect { update { it.copy(nightDim = NIGHT_DIM_MAX) } }
            }
        }

        val sleep: StateFlow<SleepTimerState> = sleepTimer.state

        fun setSleepMinutes(minutes: Int) = sleepTimer.set(minutes)

        fun update(transform: (LandscapeLayout) -> LandscapeLayout) {
            changed = true
            store.save(_layout.updateAndGet(transform))
        }
    }
