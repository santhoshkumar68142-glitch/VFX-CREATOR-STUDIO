package com.vfxcreator.studio.vfx

import kotlin.random.Random

data class Particle(
    val x: Float,
    val y: Float,
    val velocityX: Float,
    val velocityY: Float,
    val ageSeconds: Float,
    val lifetimeSeconds: Float
) {
    val isAlive: Boolean get() = ageSeconds < lifetimeSeconds
}

class ParticleSimulator(
    private val settings: ParticleSettings,
    seed: Int = 7
) {
    private val random = Random(seed)
    private val particles = mutableListOf<Particle>()
    private var emissionRemainder = 0f

    fun update(deltaSeconds: Float): List<Particle> {
        val delta = deltaSeconds.coerceIn(0f, 0.1f)
        val config = settings.normalized()
        val emission = config.emissionRate * delta + emissionRemainder
        val spawnCount = emission.toInt()
        emissionRemainder = emission - spawnCount
        repeat(spawnCount) {
            if (particles.size < config.particleLimit) {
                val angle = random.nextFloat() * (Math.PI * 2.0).toFloat()
                val speed = random.nextFloat() * config.velocity
                particles += Particle(
                    x = 0.5f, y = 0.5f,
                    velocityX = kotlin.math.cos(angle) * speed,
                    velocityY = kotlin.math.sin(angle) * speed,
                    ageSeconds = 0f,
                    lifetimeSeconds = config.lifetimeSeconds
                )
            }
        }
        val updated = particles.map { particle ->
            particle.copy(
                x = particle.x + particle.velocityX * delta,
                y = particle.y + particle.velocityY * delta,
                velocityY = particle.velocityY + config.gravityY * delta,
                ageSeconds = particle.ageSeconds + delta
            )
        }
        particles.clear()
        particles.addAll(updated.filter { it.isAlive })
        return particles.toList()
    }

    fun reset() {
        particles.clear()
        emissionRemainder = 0f
    }
}
