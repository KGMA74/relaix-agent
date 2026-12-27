package io.github.kgma74.relaix.ui.theme

import androidx.compose.ui.graphics.Color

// Relaix palette, shared with the web console (server/ui/src/index.css) so the
// phone and the console read as one product: neutral greys with a trace of
// green, and one thing with a colour of its own, the lit screen of an old
// phone, which says whether this one can send. Status colours are kept for
// states.

// Light.
val BackgroundLight = Color(0xFFF8F9F6)
val CardLight = Color(0xFFFFFFFF)
val InkLight = Color(0xFF1F221C)
val MutedInkLight = Color(0xFF5D6255)
val BorderLight = Color(0xFFE0E3DA)
val InputLight = Color(0xFFBCC1B2)
val SubtleLight = Color(0xFFEEF0EA)
val ActionLight = Color(0xFF2B2E27)
val OnActionLight = Color(0xFFFFFFFF)

// Dark.
val BackgroundDark = Color(0xFF262724)
val CardDark = Color(0xFF2E2F2C)
val InkDark = Color(0xFFECEEE6)
val MutedInkDark = Color(0xFFADB0A5)
val BorderDark = Color(0xFF3F403B)
val InputDark = Color(0xFF5A5C54)
val SubtleDark = Color(0xFF3A3B37)
val ActionDark = Color(0xFFC2CAB2)
val OnActionDark = Color(0xFF20231B)

// Status colours named for meaning, not appearance, so no screen ever
// hard-codes "green" and every state stays legible in both themes.
val StatusOkLight = Color(0xFF1F6B45)
val StatusOkDark = Color(0xFF74BD93)
val StatusWaitingLight = Color(0xFF845300)
val StatusWaitingDark = Color(0xFFDFAE57)
val StatusBadLight = Color(0xFFB02A20)
val StatusBadDark = Color(0xFFEC8577)
