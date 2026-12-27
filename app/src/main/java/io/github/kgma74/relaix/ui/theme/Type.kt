package io.github.kgma74.relaix.ui.theme

import androidx.compose.material3.Typography
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.Font
import androidx.compose.ui.text.font.FontFamily
import androidx.compose.ui.text.ExperimentalTextApi
import androidx.compose.ui.text.font.FontVariation
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.unit.sp
import io.github.kgma74.relaix.R

/**
 * IBM Plex Sans, bundled — the typeface of the web dashboard, so the phone and
 * the console read as one product. Bundled rather than left to the system: on
 * a phone set to a decorative system font (Samsung ships a handwritten one) an
 * instrument panel stops looking like one. One variable file, set per weight.
 */
@OptIn(ExperimentalTextApi::class)
val PlexSans = FontFamily(
    listOf(FontWeight.Normal, FontWeight.Medium, FontWeight.SemiBold, FontWeight.Bold).map { w ->
        Font(R.font.ibm_plex_sans, w, variationSettings = FontVariation.Settings(FontVariation.weight(w.weight)))
    },
)

/** The same file at its condensed width: titles and figures, as on the dashboard. */
@OptIn(ExperimentalTextApi::class)
val PlexCondensed = FontFamily(
    listOf(FontWeight.Medium, FontWeight.SemiBold).map { w ->
        Font(
            R.font.ibm_plex_sans,
            w,
            variationSettings = FontVariation.Settings(FontVariation.weight(w.weight), FontVariation.width(75f)),
        )
    },
)

/** For what is copied or typed: identifiers, phone numbers, codes. */
val PlexMono = FontFamily(
    Font(R.font.ibm_plex_mono_regular, FontWeight.Normal),
    Font(R.font.ibm_plex_mono_medium, FontWeight.Medium),
)

/**
 * Typography for an instrument panel rather than a reading app, on the
 * dashboard's scale.
 *
 * Values are heavier than their labels, because the number is what someone is
 * looking for and the label only says which number it is.
 */
val Typography = Typography(
    headlineMedium = TextStyle(
        fontFamily = PlexCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 29.sp,
        lineHeight = 35.sp,
        letterSpacing = 0.sp,
    ),
    // Page titles and the connection headline.
    headlineSmall = TextStyle(
        fontFamily = PlexCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
    ),
    // Stat values: the number someone is looking for.
    titleLarge = TextStyle(
        fontFamily = PlexCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 25.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
    ),
    titleMedium = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 16.sp,
        lineHeight = 22.sp,
        letterSpacing = (-0.1).sp,
    ),
    titleSmall = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodyLarge = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Normal,
        fontSize = 15.sp,
        lineHeight = 22.sp,
        letterSpacing = 0.sp,
    ),
    bodyMedium = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Normal,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Normal,
        fontSize = 12.5.sp,
        lineHeight = 17.sp,
        letterSpacing = 0.sp,
    ),
    labelLarge = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Medium,
        fontSize = 14.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.1.sp,
    ),
    // Section captions.
    labelSmall = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Medium,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
)
