package io.github.kgma74.relaix.ui.theme

import androidx.compose.ui.graphics.Color

// Relaix palette, shared with the web dashboard (server/ui/src/index.css) so
// the phone and the console read as one product: the colour of the network,
// deep petrol for what you press, a cool ground, white sheets. Whether this
// node is working is said by the status colours below, and nothing else on a
// screen competes with them.

// Light.
val BackgroundLight = Color(0xFFEEF2F3)
val CardLight = Color(0xFFFFFFFF)
val InkLight = Color(0xFF10262D)
val MutedInkLight = Color(0xFF50656D)
val BorderLight = Color(0xFFD3DDE0)
// A control's edge (a text field, the segmented switch): a step darker than a
// card's border, as --input is on the dashboard, so a field reads as a field.
val InputLight = Color(0xFFB4C3C8)
val SubtleLight = Color(0xFFE3EAEC)
val PetrolLight = Color(0xFF12444F)
val OnPetrolLight = Color(0xFFFFFFFF)

// Dark.
val BackgroundDark = Color(0xFF0C191E)
val CardDark = Color(0xFF13252C)
val InkDark = Color(0xFFE3EDEF)
val MutedInkDark = Color(0xFF94ABB2)
val BorderDark = Color(0xFF23393F)
val InputDark = Color(0xFF37525A)
val SubtleDark = Color(0xFF1C323A)
val PetrolDark = Color(0xFFA5DBE0)
val OnPetrolDark = Color(0xFF0C2A31)

// Status colours named for meaning, not appearance, so no screen ever
// hard-codes "green" and every state stays legible in both themes.
val StatusOkLight = Color(0xFF1D6B45)
val StatusOkDark = Color(0xFF62C08D)
val StatusWaitingLight = Color(0xFF8F5A00)
val StatusWaitingDark = Color(0xFFE0A840)
val StatusBadLight = Color(0xFFB3261E)
val StatusBadDark = Color(0xFFF2786C)
