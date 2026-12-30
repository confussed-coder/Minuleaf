// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.stats

import app.hourleaf.core.Kind
import app.hourleaf.core.Rule
import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.security.MessageDigest
import java.util.Base64

internal const val MINUTE_MS = 60_000
internal const val DAY_MINUTES = 1_440
internal const val DAY_MS = DAY_MINUTES * MINUTE_MS

/** Match sets, never individual visits. No names, package IDs or domains go to disk. */
internal fun targetSet(rules: List<Rule>): String? {
    if (rules.isEmpty()) return null
    val targets = rules.map { rule ->
        val kind = when (rule.kind) {
            Kind.APP -> "app"
            Kind.SITE -> "site"
            Kind.SHORTS, Kind.SHORTS_BAN -> "shorts"
        }
        kind + ":" + rule.target
    }.toSortedSet()
    val digest = MessageDigest.getInstance("SHA-256")
    for (target in targets) {
        digest.update(target.toByteArray(Charsets.UTF_8))
        digest.update(0.toByte())
    }
    return Base64.getEncoder().encodeToString(digest.digest())
}

/**
 * Store a single total for the union of the targets. Only uninterrupted days
 * need minute buckets, so a tracking gap permanently discards that detail.
 * [through] is a local offset, not a persisted foreground session.
 */
internal class DayUsage(
    var targets: String,
    var through: Int = 0,
    var measured: Long = 0,
    var reliable: Boolean = true,
    private var buckets: IntArray? = null,
) {
    val complete: Boolean get() = reliable && through == DAY_MS

    fun snapshot() = DayUsage(targets, through, measured, reliable, buckets?.copyOf())

    fun invalidate() {
        reliable = false
        buckets = null
    }

    fun append(set: String, start: Int, end: Int, activeMs: Long, normalClock: Boolean) {
        if (!normalClock || start != through || set != targets) invalidate()
        targets = set
        through = end
        measured += activeMs
        if (!reliable || activeMs == 0L) return
        val minutes = buckets ?: IntArray(DAY_MINUTES).also { buckets = it }
        var left = activeMs
        var cursor = start
        while (cursor < end) {
            val index = cursor / MINUTE_MS
            val stop = minOf(end, (index + 1) * MINUTE_MS)
            // Preserve monotonic duration even if the sampled clocks differ
            // by a few milliseconds. Assign that residual to the last bucket.
            val part = if (stop == end) left else minOf(left, (stop - cursor).toLong())
            minutes[index] += part.toInt()
            left -= part
            cursor = stop
        }
    }

    fun until(exclusiveMinute: Int): Long {
        if (exclusiveMinute == DAY_MINUTES) return measured
        val minutes = buckets ?: return 0
        var sum = 0L
        for (i in 0 until exclusiveMinute) sum += minutes[i]
        return sum
    }

    /** Run-length encoding makes idle days and uninterrupted sessions small. */
    fun encode(): String {
        val bytes = ByteArrayOutputStream()
        DataOutputStream(bytes).use { out ->
            out.writeByte(1)
            out.writeUTF(targets)
            out.writeInt(through)
            out.writeLong(measured)
            out.writeBoolean(reliable)
            val values = buckets
            if (values != null) {
                var start = 0
                while (start < values.size) {
                    var end = start + 1
                    while (end < values.size && values[end] == values[start]) end++
                    out.writeShort(end - start)
                    out.writeInt(values[start])
                    start = end
                }
            }
        }
        return Base64.getEncoder().encodeToString(bytes.toByteArray())
    }

    companion object {
        fun decode(raw: String): DayUsage {
            val data = Base64.getDecoder().decode(raw)
            return DataInputStream(ByteArrayInputStream(data)).use { input ->
                require(input.readUnsignedByte() == 1)
                val set = input.readUTF()
                require(Base64.getDecoder().decode(set).size == 32)
                val through = input.readInt()
                val total = input.readLong()
                val reliable = input.readBoolean()
                require(through in 1..DAY_MS && total >= 0)
                val values = if (reliable && total > 0) {
                    val array = IntArray(DAY_MINUTES)
                    var start = 0
                    var sum = 0L
                    while (start < DAY_MINUTES) {
                        val count = input.readUnsignedShort()
                        val ms = input.readInt()
                        require(count in 1..(DAY_MINUTES - start) && ms >= 0)
                        array.fill(ms, start, start + count)
                        sum += count.toLong() * ms
                        start += count
                    }
                    require(sum == total)
                    array
                } else null
                require(input.available() == 0)
                DayUsage(set, through, total, reliable, values)
            }
        }
    }
}
