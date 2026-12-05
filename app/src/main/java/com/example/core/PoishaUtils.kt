package com.example.core

import com.google.firebase.Timestamp
import java.text.SimpleDateFormat
import java.util.Locale
import kotlin.math.abs
import kotlin.math.roundToLong

object PoishaUtils {

    private val bengaliDigits = charArrayOf('০', '১', '২', '৩', '৪', '৫', '৬', '৭', '৮', '৯')

    fun toBengaliDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            if (ch in '0'..'9') {
                sb.append(bengaliDigits[ch - '0'])
            } else {
                sb.append(ch)
            }
        }
        return sb.toString()
    }

    fun toEnglishDigits(input: String): String {
        val sb = StringBuilder(input.length)
        for (ch in input) {
            val idx = bengaliDigits.indexOf(ch)
            if (idx >= 0) sb.append(('0' + idx)) else sb.append(ch)
        }
        return sb.toString()
    }

    /**
     * Format integer Poisha (100 Poisha = 1 Taka) into Bengali Taka string (৳১,২৫০.০০)
     */
    fun formatTaka(poisha: Long, showDecimal: Boolean = true): String {
        val negative = poisha < 0
        val absPoisha = abs(poisha)
        val takaPart = absPoisha / 100
        val poishaPart = absPoisha % 100

        val formattedInt = formatIndianGrouping(takaPart)
        val raw = if (showDecimal) {
            "$formattedInt.${poishaPart.toString().padStart(2, '0')}"
        } else {
            formattedInt
        }
        val bn = toBengaliDigits(raw)
        return if (negative) "-৳$bn" else "৳$bn"
    }

    private fun formatIndianGrouping(number: Long): String {
        val str = number.toString()
        if (str.length <= 3) return str
        val lastThree = str.takeLast(3)
        val rest = str.dropLast(3)
        val groupedRest = rest.reversed().chunked(2).joinToString(",").reversed()
        return "$groupedRest,$lastThree"
    }

    /**
     * Parse user Taka string (supports Bengali or English digits) to exact integer Poisha.
     */
    fun parseTakaToPoisha(input: String): Long? {
        val clean = toEnglishDigits(input.trim())
            .replace("৳", "")
            .replace(",", "")
            .trim()
        if (clean.isEmpty()) return null
        val doubleVal = clean.toDoubleOrNull() ?: return null
        if (doubleVal < 0.0) return null
        return (doubleVal * 100.0).roundToLong()
    }

    fun maskNid(nid: String): String {
        val trimmed = nid.trim()
        if (trimmed.isEmpty()) return "প্রদান করা হয়নি"
        if (trimmed.length <= 4) return "****"
        val visibleStart = trimmed.take(2)
        val visibleEnd = trimmed.takeLast(3)
        return toBengaliDigits("$visibleStart******$visibleEnd")
    }

    fun formatDateBn(timestamp: Timestamp?): String {
        if (timestamp == null) return "—"
        val sdf = SimpleDateFormat("dd MMM yyyy, hh:mm a", Locale.ENGLISH)
        return toBengaliDigits(sdf.format(timestamp.toDate()))
    }

    fun formatShortDateBn(timestamp: Timestamp?): String {
        if (timestamp == null) return "—"
        val sdf = SimpleDateFormat("dd/MM/yyyy", Locale.ENGLISH)
        return toBengaliDigits(sdf.format(timestamp.toDate()))
    }
}
