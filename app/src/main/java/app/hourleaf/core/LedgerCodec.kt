// SPDX-License-Identifier: GPL-3.0-only
package app.hourleaf.core

import java.io.ByteArrayInputStream
import java.io.ByteArrayOutputStream
import java.io.DataInputStream
import java.io.DataOutputStream
import java.io.IOException
import java.util.Base64

private const val VERSION = 2

/** Snapshot for private app storage. Never serialize the currently visible app or tab. */
fun Ledger.encode(): String {
    val bytes = ByteArrayOutputStream()
    DataOutputStream(bytes).use { out ->
        out.writeInt(VERSION)
        out.writeLong(nextHour)
        out.writeInt(offsetSeconds)
        out.writeLong(pauseUntil)
        out.writeLong(deadline)
        out.writeLong(localDay)
        out.writeLong(nextDay)
        out.writeInt(rules.size)
        rules.forEach { rule ->
            out.writeUTF(rule.kind.name)
            out.writeUTF(rule.target)
            out.writeUTF(rule.label.take(512))
            out.writeInt(rule.minutes)
            out.writeLong(used[rule.id] ?: 0L)
            out.writeBoolean(rule.hourlyEnabled)
            out.writeInt(rule.dailyMinutes ?: 0)
            out.writeLong(dailyUsed[rule.id] ?: 0L)
        }
    }
    return Base64.getEncoder().encodeToString(bytes.toByteArray())
}

fun decodeLedger(s: String): Ledger {
    if (s.isEmpty()) return Ledger()
    return try {
        DataInputStream(ByteArrayInputStream(Base64.getDecoder().decode(s))).use { input ->
            val version = input.readInt()
            require(version in 1..VERSION)
            val nextHour = input.readLong()
            val offset = input.readInt()
            val pauseUntil = input.readLong()
            val deadline = input.readLong()
            val localDay = if (version >= 2) input.readLong() else Long.MIN_VALUE
            val nextDay = if (version >= 2) input.readLong() else 0L
            val count = input.readInt()
            require(count in 0..input.available() / 18)
            val rules = mutableListOf<Rule>()
            val used = mutableMapOf<String, Long>()
            val dailyUsed = mutableMapOf<String, Long>()
            val seen = mutableSetOf<String>()
            repeat(count) {
                val rule = Rule(
                    Kind.valueOf(input.readUTF()), input.readUTF(),
                    input.readUTF(), input.readInt(),
                )
                require(seen.add(rule.id))
                val spent = input.readLong()
                require(spent in 0L..3_600_000L)
                if (spent > 0) used[rule.id] = spent
                // V1 stores only the hourly counter. It has no daily history.
                if (version == 1) rules += rule else {
                    val hourly = input.readBoolean()
                    val daily = input.readInt().takeIf { it != 0 }
                    val daySpent = input.readLong()
                    require(daySpent in 0L..86_400_000L)
                    require(hourly || daily != null || rule.kind == Kind.SHORTS_BAN)
                    rules += rule.copy(hourlyEnabled = hourly, dailyMinutes = daily)
                    if (daySpent > 0) dailyUsed[rule.id] = daySpent
                }
            }
            require(input.available() == 0)
            Ledger(rules, used, pauseUntil, nextHour, deadline, offsetSeconds = offset,
                dailyUsed = dailyUsed, localDay = localDay, nextDay = nextDay)
        }
    } catch (_: IOException) {
        Ledger()
    } catch (_: IllegalArgumentException) {
        Ledger()
    }
}
