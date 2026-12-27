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
 * Three voices, as on the console: condensed for what is read first, the
 * regular width for everything else, mono only for numbers and codes.
 */
val Typography = Typography(
    // What the screen says.
    displaySmall = TextStyle(
        fontFamily = PlexCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 38.sp,
        lineHeight = 41.sp,
        letterSpacing = 0.sp,
    ),
    // A page's title.
    headlineMedium = TextStyle(
        fontFamily = PlexCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 27.sp,
        lineHeight = 31.sp,
        letterSpacing = 0.sp,
    ),
    // A figure to change: an hour.
    headlineSmall = TextStyle(
        fontFamily = PlexCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 24.sp,
        lineHeight = 28.sp,
        letterSpacing = 0.sp,
    ),
    // A sheet's title.
    titleLarge = TextStyle(
        fontFamily = PlexCondensed,
        fontWeight = FontWeight.SemiBold,
        fontSize = 22.sp,
        lineHeight = 27.sp,
        letterSpacing = 0.sp,
    ),
    // A row.
    titleMedium = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Medium,
        fontSize = 15.sp,
        lineHeight = 21.sp,
        letterSpacing = 0.sp,
    ),
    // The name of a group of rows.
    titleSmall = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.SemiBold,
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
    // What a row adds.
    bodyMedium = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.5.sp,
        lineHeight = 19.sp,
        letterSpacing = 0.sp,
    ),
    bodySmall = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Normal,
        fontSize = 13.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
    // Buttons.
    labelLarge = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.SemiBold,
        fontSize = 15.sp,
        lineHeight = 20.sp,
        letterSpacing = 0.sp,
    ),
    labelMedium = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Medium,
        fontSize = 13.5.sp,
        lineHeight = 18.sp,
        letterSpacing = 0.sp,
    ),
    labelSmall = TextStyle(
        fontFamily = PlexSans,
        fontWeight = FontWeight.Medium,
        fontSize = 12.sp,
        lineHeight = 16.sp,
        letterSpacing = 0.sp,
    ),
)
