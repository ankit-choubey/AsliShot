package com.aslishot.app.capture

import java.security.SecureRandom

/**
 * V4 §6.3: six slots, exactly three ON and three OFF, with at least one rise and one fall
 * inside the pattern (18 of the 20 balanced permutations). Chosen with SecureRandom after the session starts.
 */
object TorchPattern {
    const val SLOTS = 6

    val allowed: List<List<Boolean>> by lazy {
        (0 until (1 shl SLOTS)).map { bits -> List(SLOTS) { (bits shr (SLOTS - 1 - it)) and 1 == 1 } }
            .filter { p -> p.count { it } == 3 }
            .filter { p -> p.zipWithNext().any { (a, b) -> !a && b } && p.zipWithNext().any { (a, b) -> a && !b } }
    }

    fun random(random: SecureRandom = SecureRandom()): List<Boolean> = allowed[random.nextInt(allowed.size)]
}

enum class MotionDirection { LEFT, RIGHT;
    companion object { fun random(random: SecureRandom = SecureRandom()) = if (random.nextBoolean()) LEFT else RIGHT }
}
