/* Personal patch, 2026-12-03: a tiny deterministic property harness (JUnit only, no new dependency).
 * GPL-3.0; see LICENSE and NOTICE.md. */
package app.aemu.core

import kotlin.random.Random

/**
 * Deterministic property checks. A failure prints the seed and the failing value, so a counterexample can be replayed
 * exactly with [forAll]'s seed argument. Finite domains use [exhaustive], which is a proof by enumeration.
 */
object Prop {
    fun <T> forAll(
        name: String,
        iterations: Int = 1_000,
        seed: Long = 0x5EED_2026,
        gen: (Random) -> T,
        check: (T) -> Unit,
    ) {
        val r = Random(seed)
        repeat(iterations) { i ->
            val value = gen(r)
            try {
                check(value)
            } catch (t: Throwable) {
                throw AssertionError("$name: counterexample at iteration $i, seed=$seed: ${safe(value)}", t)
            }
        }
    }

    fun <T> exhaustive(name: String, values: Iterable<T>, check: (T) -> Unit) {
        for (value in values) {
            try {
                check(value)
            } catch (t: Throwable) {
                throw AssertionError("$name: counterexample: ${safe(value)}", t)
            }
        }
    }

    private fun safe(value: Any?): String = runCatching { value.toString() }.getOrDefault("<unprintable>").take(300)

    /** Random text with ASCII, controls/NUL (must be stripped) and non-BMP code points (must not be cut in half). */
    fun text(r: Random, maxCodePoints: Int = 80): String {
        val n = r.nextInt(maxCodePoints + 1)
        val sb = StringBuilder()
        repeat(n) {
            when (r.nextInt(10)) {
                0 -> sb.append('\u0000')
                1 -> sb.append('\n')
                2 -> sb.append((0x7f).toChar())
                3 -> sb.appendCodePoint(0x1F600 + r.nextInt(80))
                4 -> sb.appendCodePoint(0x00A0 + r.nextInt(0x2000))
                else -> sb.append((0x20 + r.nextInt(0x5f)).toChar())
            }
        }
        return sb.toString()
    }

    fun ascii(r: Random, max: Int = 100): String =
        (0 until r.nextInt(max + 1)).map { (0x20 + r.nextInt(0x5f)).toChar() }.joinToString("")
}
