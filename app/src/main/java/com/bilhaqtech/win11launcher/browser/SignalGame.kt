package com.bilhaqtech.win11launcher.browser

import kotlin.math.abs
import kotlin.random.Random

/**
 * "Signal Catch", Portal's own offline game. A router slides along the bottom: catch the falling
 * Wi-Fi signals, dodge the static, grab a boost to win a life back. It speeds up every 10 signals.
 * Units are dp; the screen draws it at any size.
 */
class SignalGame(val width: Float, val height: Float, private val random: Random = Random.Default) {
    enum class State { READY, PLAYING, OVER }
    enum class Kind { SIGNAL, STATIC, BOOST }

    class Drop(val kind: Kind, val x: Float, var y: Float, val speed: Float)

    var state = State.READY
        private set
    var score = 0
        private set
    var lives = MAX_LIVES
        private set
    var playerX = width / 2
        private set
    /** Where a finger or mouse asked the router to go; null when steering with keys. */
    var target: Float? = null
    /** -1 left, 0 still, 1 right (arrow keys held). */
    var direction = 0
    val drops = mutableListOf<Drop>()
    val playerY get() = height - PLAYER_BOTTOM
    val level get() = 1 + score / 10
    private var spawnIn = 0f

    fun start() {
        state = State.PLAYING
        score = 0
        lives = MAX_LIVES
        playerX = width / 2
        target = null
        direction = 0
        drops.clear()
        spawnIn = 0.4f
    }

    /** Advances the game by [dt] seconds. */
    fun step(dt: Float) {
        if (state != State.PLAYING) return
        movePlayer(dt)
        spawnIn -= dt
        if (spawnIn <= 0f) {
            spawn()
            spawnIn = (1.0f - level * 0.07f).coerceAtLeast(0.32f) * (0.7f + random.nextFloat() * 0.6f)
        }
        val it = drops.iterator()
        while (it.hasNext()) {
            val d = it.next()
            d.y += d.speed * dt
            if (catches(d)) {
                it.remove()
                when (d.kind) {
                    Kind.SIGNAL -> score++
                    Kind.BOOST -> lives = (lives + 1).coerceAtMost(MAX_LIVES)
                    Kind.STATIC -> if (--lives <= 0) state = State.OVER
                }
            } else if (d.y - DROP_RADIUS > height) it.remove()
        }
    }

    private fun movePlayer(dt: Float) {
        val half = PLAYER_WIDTH / 2
        if (direction != 0) {
            target = null
            playerX += direction * PLAYER_SPEED * dt
        } else target?.let { t ->
            val step = PLAYER_SPEED * 1.4f * dt
            playerX = if (abs(t - playerX) <= step) t else playerX + step * Math.signum(t - playerX)
        }
        playerX = playerX.coerceIn(half, width - half)
    }

    private fun spawn() {
        val roll = random.nextFloat()
        val kind = when {
            roll < 0.04f && lives < MAX_LIVES -> Kind.BOOST
            roll < 0.34f + level * 0.02f -> Kind.STATIC
            else -> Kind.SIGNAL
        }
        val x = DROP_RADIUS + random.nextFloat() * (width - 2 * DROP_RADIUS)
        val speed = (110f + level * 18f) * (0.85f + random.nextFloat() * 0.3f)
        drops += Drop(kind, x, -DROP_RADIUS, speed)
    }

    private fun catches(d: Drop): Boolean =
        d.y + DROP_RADIUS >= playerY - PLAYER_HEIGHT / 2 && d.y - DROP_RADIUS <= playerY + PLAYER_HEIGHT / 2 &&
            abs(d.x - playerX) <= PLAYER_WIDTH / 2 + DROP_RADIUS * 0.6f

    companion object {
        const val MAX_LIVES = 3
        const val PLAYER_WIDTH = 56f
        const val PLAYER_HEIGHT = 14f
        const val PLAYER_BOTTOM = 22f
        const val PLAYER_SPEED = 260f
        const val DROP_RADIUS = 11f
    }
}
