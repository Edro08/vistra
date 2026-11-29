package com.edro08.vistra.domain.sort

/**
 * Compares strings using natural numeric ordering (e.g., "1.jpg" < "2.jpg" < "10.jpg").
 * Digit runs are compared by numeric magnitude without Long overflow; non-digit runs
 * are compared case-insensitively with a deterministic case-sensitive tiebreaker.
 */
object NaturalSortComparator : Comparator<String> {

    override fun compare(a: String?, b: String?): Int {
        if (a === b) return 0
        if (a == null) return -1
        if (b == null) return 1

        var ia = 0
        var ib = 0
        val la = a.length
        val lb = b.length

        while (ia < la && ib < lb) {
            val ca = a[ia]
            val cb = b[ib]

            val isDigitA = ca in '0'..'9'
            val isDigitB = cb in '0'..'9'

            if (isDigitA && isDigitB) {
                val endA = findDigitRunEnd(a, ia)
                val endB = findDigitRunEnd(b, ib)
                val cmp = compareDigitRuns(a, ia, endA, b, ib, endB)
                if (cmp != 0) return cmp
                ia = endA
                ib = endB
            } else if (isDigitA != isDigitB) {
                return if (isDigitA) -1 else 1
            } else {
                val lowerA = ca.lowercaseChar()
                val lowerB = cb.lowercaseChar()
                if (lowerA != lowerB) return lowerA.compareTo(lowerB)
                ia++
                ib++
            }
        }

        if (ia < la || ib < lb) {
            return (la - ia).compareTo(lb - ib)
        }
        return a.compareTo(b)
    }

    private fun findDigitRunEnd(s: String, start: Int): Int {
        var idx = start
        while (idx < s.length && s[idx] in '0'..'9') {
            idx++
        }
        return idx
    }

    private fun compareDigitRuns(
        a: String,
        startA: Int,
        endA: Int,
        b: String,
        startB: Int,
        endB: Int,
    ): Int {
        val nzA = skipLeadingZeros(a, startA, endA)
        val nzB = skipLeadingZeros(b, startB, endB)

        val lenA = endA - nzA
        val lenB = endB - nzB
        if (lenA != lenB) return lenA.compareTo(lenB)

        for (offset in 0 until lenA) {
            val diff = a[nzA + offset].compareTo(b[nzB + offset])
            if (diff != 0) return diff
        }

        // Equal numeric values (e.g. "01" vs "1"): fewer leading zeros comes first.
        return (endA - startA).compareTo(endB - startB)
    }

    private fun skipLeadingZeros(s: String, start: Int, end: Int): Int {
        var idx = start
        while (idx < end && s[idx] == '0') {
            idx++
        }
        return idx
    }
}
