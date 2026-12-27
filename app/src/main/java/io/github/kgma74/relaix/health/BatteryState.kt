package io.github.kgma74.relaix.health

/**
 * What the battery lets this phone do, as the gateway judges it
 * (hub.Options.LowBattery and StopBattery). Decided there, repeated here so
 * the phone can say why it is given no work.
 */
enum class BatteryState {
    /** Charged enough, or charging. */
    OK,

    /** It still sends, but only when no other phone can. */
    LOW,

    /** It takes no work until it is plugged in: it could die mid-message. */
    STOPPED,
    ;

    companion object {
        const val LOW_BELOW = 15
        const val STOP_AT = 5

        fun of(level: Int, charging: Boolean): BatteryState = when {
            charging -> OK
            level <= STOP_AT -> STOPPED
            level < LOW_BELOW -> LOW
            else -> OK
        }
    }
}
