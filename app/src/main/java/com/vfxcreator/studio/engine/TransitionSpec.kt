package com.vfxcreator.studio.engine

data class TransitionSpec(
    val id: String,
    val type: Type,
    val durationMs: Long,
    val easing: Easing = Easing.LINEAR
) {
    enum class Type { CUT, CROSS_DISSOLVE, FADE_BLACK, WIPE_LEFT, WIPE_RIGHT, SLIDE, ZOOM }
    enum class Easing { LINEAR, EASE_IN, EASE_OUT, EASE_IN_OUT }

    init {
        require(durationMs in 0L..10_000L) { "Transition duration must be between 0 and 10 seconds." }
    }
}
