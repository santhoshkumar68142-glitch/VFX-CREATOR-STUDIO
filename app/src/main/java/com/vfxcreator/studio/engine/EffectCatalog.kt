package com.vfxcreator.studio.engine

data class EffectDefinition(
    val id: String,
    val name: String,
    val category: Category,
    val description: String,
    val requiresGpu: Boolean = false
) {
    enum class Category { FILTER, BLUR, DISTORTION, LIGHT, KEYING, MASK, PARTICLE, COLOR }
}

/**
 * Stable effect identifiers shared by saved projects, preview implementations and exporters.
 * A catalog entry describes an effect; it does not claim that its renderer is already available.
 */
object EffectCatalog {
    val definitions = listOf(
        EffectDefinition("brightness", "Brightness", EffectDefinition.Category.COLOR, "Adjust image brightness."),
        EffectDefinition("contrast", "Contrast", EffectDefinition.Category.COLOR, "Adjust tonal contrast."),
        EffectDefinition("saturation", "Saturation", EffectDefinition.Category.COLOR, "Adjust color intensity."),
        EffectDefinition("temperature", "Temperature", EffectDefinition.Category.COLOR, "Shift warm and cool balance."),
        EffectDefinition("gaussian_blur", "Gaussian Blur", EffectDefinition.Category.BLUR, "Soften image detail.", true),
        EffectDefinition("vignette", "Vignette", EffectDefinition.Category.FILTER, "Darken or lighten frame edges.", true),
        EffectDefinition("film_grain", "Film Grain", EffectDefinition.Category.FILTER, "Add controlled grain texture.", true),
        EffectDefinition("chroma_key", "Chroma Key", EffectDefinition.Category.KEYING, "Remove a selected key color.", true),
        EffectDefinition("mask", "Mask", EffectDefinition.Category.MASK, "Limit an effect to a mask region.", true),
        EffectDefinition("particle", "Particles", EffectDefinition.Category.PARTICLE, "Render a configurable particle layer.", true)
    )

    fun find(id: String): EffectDefinition? = definitions.firstOrNull { it.id == id }
}
