package org.vander.android.vinylify.designsystem

import androidx.compose.ui.graphics.Color

val Purple80 = Color(0xFFD0BCFF)
val PurpleGrey80 = Color(0xFFCCC2DC)
val Pink80 = Color(0xFFEFB8C8)

val Purple40 = Color(0xFF6650a4)
val PurpleGrey40 = Color(0xFF625b71)
val Pink40 = Color(0xFF7D5260)

val SpotifyGreen = Color(0xFF1ED760)

// Vinyl O'Tech brand palette (Claude Design canvas "Vinyl OTech - App Android",
// screen 01 "Connexion Spotify") — dark-only brand identity, distinct from the
// starter-template Purple/Pink tones above.
//
// Each name mirrors its `vot_*` counterpart in res/values/colors.xml so the
// Compose palette and the XML theme cannot drift apart unnoticed
// (`./gradlew checkColorPalette`).
val VinylInk = Color(0xFF0B0D12) // vot_bg
val VinylPurple = Color(0xFFD9783F) // vot_accent
val VinylTextPrimary = Color(0xFFEEF1F6) // vot_text_primary
val VinylTextSecondary = Color(0xFF92A0B2) // vot_text_secondary
val VinylTextMuted = Color(0xFF9BA8BA) // vot_text_muted
val VinylTextTertiary = Color(0xFF637083) // vot_text_tertiary

// Complément du kit d'implémentation (android-assets/compose/Color.kt). Les tokens
// des sillons du disque (VinylDisc*) et du bras de platine (VinylArm*) ne sont pas
// repris : leurs seuls consommateurs, VinylDisc/VinylLoader, arriveront avec l'écran 02.
val VinylPurpleDim = Color(0xFF8C4F2E) // vot_accent_dim
val VinylPurpleSoft = Color(0xFFF4BE95) // vot_accent_soft
val VinylOnPurple = Color(0xFF0B0D12) // vot_on_accent
val VinylSurface = Color(0xFF0F131B) // vot_surface
val VinylSurfaceHigh = Color(0xFF151B25) // vot_surface_high
val VinylSurfaceCard = Color(0xFF1F2836) // vot_surface_card — carte du MiniPlayer
val VinylOutline = Color(0x12FFFFFF) // vot_outline
val VinylOutlineStrong = Color(0x29FFFFFF) // vot_outline_strong

// Dock flottant (écrans 02 · 03 · 04 · 10). Relevés dans la maquette, où ils sont
// systématiques : #6F7C90 apparaît 13 fois, #E89A66 10 fois. Ni l'un ni l'autre ne
// se déduit de la palette existante — VinylTextTertiary (#637083) est trop sombre
// pour une icône, VinylPurpleSoft (#F4BE95) trop clair.
val VinylNavIconInactive = Color(0xFF6F7C90)

// Libellé des vignettes de collection (écran 02). Ni VinylTextPrimary (#EEF1F6, réservé
// au texte de contenu) ni VinylTextMuted (#9BA8BA, trop effacé) : la maquette pose une
// valeur propre sous les pochettes.
val VinylTileLabel = Color(0xFFE3E8F0) // vot_tile_label

// Dégradé héros de l'écran 02 (155° : 0 % / 42 % / 100 %)
val VinylGradStart = Color(0xFF9E4526) // vot_grad_start
val VinylGradMid = Color(0xFFC2693C) // vot_grad_mid
val VinylGradEnd = Color(0xFF1B2A40) // vot_grad_end

// Sous-titre posé sur le dégradé héros (« Elia Faure · 2023 · 11 titres »)
val VinylTextOnGradient = Color(0xFFE6D6CC) // vot_text_on_gradient

// One-off pure-white emphasis used only for hero headlines (e.g. "Ta discothèque,
// à ta façon.") — the design's default text color elsewhere is VinylTextPrimary,
// not pure white.
val VinylTextEmphasis = Color.White // vot_text_on_media

// Sillons du disque, du centre vers le bord
val VinylDiscHole = Color(0xFF0B0D12) // vot_vinyl_hole
val VinylDiscDeep = Color(0xFF0E1014) // vot_vinyl_deep
val VinylDiscBase = Color(0xFF111317) // vot_vinyl_base
val VinylDiscMid = Color(0xFF15171B) // vot_vinyl_mid
val VinylDiscGroove = Color(0xFF282C33) // vot_vinyl_groove
val VinylDiscGrooveHi = Color(0xFF2E323A) // vot_vinyl_groove_hi
val VinylDiscRim = Color(0xFF474E59) // vot_vinyl_rim

// Platine
val VinylArmMetal = Color(0xFFDEE4EC) // vot_arm_metal
val VinylArmMetalDim = Color(0xFF7F8A9B) // vot_arm_metal_dim
val VinylArmShadow = Color(0xFF272E3A) // vot_arm_shadow

// Feedback — snackbar haute (tons Error / Success / Info / Offline)
val VinylFeedbackError = Color(0xFFFF5C6E) // vot_feedback_error
val VinylFeedbackErrorText = Color(0xFFFF8A96) // vot_feedback_error_text
val VinylFeedbackSuccess = Color(0xFF4ADE9B) // vot_feedback_success
val VinylFeedbackSuccessText = Color(0xFF6FE7B2) // vot_feedback_success_text
val VinylFeedbackNeutralText = Color(0xFFDEE4EC) // vot_feedback_neutral_text
val VinylSnackSurface = Color(0xFF171E29) // vot_snack_surface
