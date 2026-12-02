package com.example.classschedulereminder.scan

import java.util.Locale

data class ScannedClass(
    val localId: Int,
    val subject: String,
    val code: String,
    val instructor: String = "",
    val room: String,
    val dayOfWeek: Int,
    val startTime: String,
    val endTime: String,
    val needsCheck: Boolean
)

// ---------------------------------------------------------------------------
// UEP student portal schedule (the "Schedule" tab):
//   IT102 - Mobile Application Development
//   0012762
//   1:00PM-2:30PM TTh L1
//   1:00PM-2:00PM MW AVR
//   Resuello M.S.
// ---------------------------------------------------------------------------
object PortalParser {

    private val subjectRegex = Regex(
        """^([A-Z]{2,6}(?:\s?[A-Z]{2,5})?\s?\d{1,4}[A-Z]?)\s*[-–—]\s*(\S.*)$"""
    )
    private val scheduleRegex = Regex(
        """(\d{1,2})[:.](\d{2})\s*([AP]M)\s*[-–—]\s*(\d{1,2})[:.](\d{2})\s*([AP]M)\s*(.*)$""",
        RegexOption.IGNORE_CASE
    )
    private val sectionRegex = Regex("""^\d{6,8}$""")
    private val whitespace = Regex("""\s+""")
    private val codeSplit = Regex("""^([A-Z]+)\s(\d+[A-Z]?)$""")

    private val dayTokens = listOf(
        "thu" to 4, "tue" to 2, "wed" to 3, "mon" to 1, "fri" to 5, "sat" to 6, "sun" to 7,
        "th" to 4, "su" to 7, "m" to 1, "t" to 2, "w" to 3, "f" to 5, "s" to 6
    )
    private val day3 = mapOf(
        "mon" to 1, "tue" to 2, "wed" to 3, "thu" to 4, "fri" to 5, "sat" to 6, "sun" to 7
    )
    private val day3Regex = Regex("mon|tue|wed|thu|fri|sat|sun")

    private class Group(var code: String, var name: String) {
        var instructor = ""
        var sawSection = false
        val ids = mutableListOf<Int>()
    }

    /** True when the text looks like the portal list (subject lines + dashed time ranges). */
    fun looksLikePortal(rows: List<String>): Boolean {
        val low = rows.joinToString(" ").lowercase()
        if (low.contains("classid") || low.contains("subjectcode")) return false
        val clean = rows.map { it.trim().replace(whitespace, " ") }
        return clean.any { subjectRegex.containsMatchIn(it) } &&
                clean.any { scheduleRegex.containsMatchIn(it) }
    }

    fun parse(rows: List<String>): List<ScannedClass> {
        val out = mutableListOf<ScannedClass>()
        val seen = mutableSetOf<String>()
        var started = false
        var g: Group? = null
        var nextId = 1

        fun applyGroup(grp: Group) {
            for (i in grp.ids) out[i] = out[i].copy(subject = grp.name, instructor = grp.instructor)
        }

        for (raw in rows) {
            val row = raw.trim().replace(whitespace, " ")
            if (row.isEmpty()) continue
            val low = row.lowercase()

            // The weekly grid under the list ("Time Mon Tue ...") is not part of the subjects
            if (started && low.startsWith("time") && low.contains("mon") && low.contains("tue")) break

            val sm = subjectRegex.find(row)
            if (sm != null) {
                started = true
                g = Group(normCode(sm.groupValues[1]), cleanName(sm.groupValues[2].trim()))
                continue
            }
            if (!started) continue
            val cur = g ?: continue

            if (sectionRegex.matches(row.replace(" ", ""))) {
                cur.sawSection = true
                continue
            }

            val tm = scheduleRegex.find(row)
            if (tm != null) {
                val sh = tm.groupValues[1].toInt()
                val smin = tm.groupValues[2].toInt()
                val eh = tm.groupValues[4].toInt()
                val emin = tm.groupValues[5].toInt()
                if (sh !in 1..12 || eh !in 1..12 || smin > 59 || emin > 59) continue
                val st = hhmm(sh, smin, tm.groupValues[3])
                val en = hhmm(eh, emin, tm.groupValues[6])

                val rest = tm.groupValues[7].split(whitespace).filter { it.isNotEmpty() }
                val dayList = rest.firstOrNull()?.let { strictDays(it) ?: lenientDays(it) }
                val room = (if (dayList != null) rest.drop(1) else rest)
                    .joinToString(" ").trimEnd('.').trim()

                for (d in (dayList ?: listOf(1))) {
                    val key = "${cur.code}|$d|$st|$en"
                    if (!seen.add(key)) continue
                    out.add(
                        ScannedClass(
                            localId = nextId++,
                            subject = cur.name,
                            code = cur.code,
                            instructor = cur.instructor,
                            room = room,
                            dayOfWeek = d,
                            startTime = st,
                            endTime = en,
                            needsCheck = dayList == null || cur.name.isBlank() || en <= st
                        )
                    )
                    cur.ids.add(out.size - 1)
                }
                continue
            }

            // Any other line of text
            if (row.none { it.isLetter() }) continue
            if (!cur.sawSection && row.none { it.isDigit() }) {
                // description that wrapped onto a second line
                cur.name = cleanName(cur.name + " " + row)
                applyGroup(cur)
            } else if (cur.instructor.isEmpty() && row.length <= 40) {
                cur.instructor = row
                applyGroup(cur)
            }
        }
        return out
    }

    private val smallWords = setOf("and", "of", "to", "in", "for", "the", "with", "on", "a", "an", "or", "at", "by")

    // Fixes OCR slips in subject names:
    //   "|T Service Management"             -> "IT Service Management"
    //   "Mobile Appl ication Deve lopment"  -> "Mobile Application Development"
    // A lowercase fragment is glued to the word before it, except real small words like "and" / "of".

    private fun cleanName(raw: String): String {
        val toks = raw.replace('|', 'I').split(whitespace).filter { it.isNotEmpty() }
        val out = mutableListOf<String>()
        for (t in toks) {
            val prev = out.lastOrNull()
            if (prev != null && prev.last().isLetter() &&
                t[0].isLowerCase() && t.lowercase() !in smallWords
            ) {
                out[out.size - 1] = prev + t
            } else {
                out.add(t)
            }
        }
        return out.joinToString(" ")
    }

    // "IPT 101" -> "IPT101"; "GE ELEC 1" stays as it is
    private fun normCode(c: String): String {
        val t = c.trim()
        val m = codeSplit.matchEntire(t)
        return if (m != null) m.groupValues[1] + m.groupValues[2] else t
    }

    private fun hhmm(h: Int, m: Int, ap: String): String {
        val h24 = h % 12 + (if (ap.lowercase() == "pm") 12 else 0)
        return String.format(Locale.US, "%02d:%02d", h24, m)
    }

    // "TTh" -> [2,4], "MW" -> [1,3], "Mon" -> [1]
    private fun strictDays(tok: String): List<Int>? {
        if (tok.any { it.isDigit() }) return null
        val s = tok.filter { it.isLetter() }.lowercase()
        if (s.isEmpty()) return null
        val days = mutableListOf<Int>()
        var pos = 0
        while (pos < s.length) {
            val hit = dayTokens.firstOrNull { s.startsWith(it.first, pos) } ?: return null
            days.add(hit.second)
            pos += hit.first.length
        }
        return days
    }

    private fun lenientDays(tok: String): List<Int>? {
        val s = tok.filter { it.isLetter() }.lowercase()
        val found = day3Regex.findAll(s).map { day3.getValue(it.value) }.toList()
        return found.ifEmpty { null }
    }
}

// ---------------------------------------------------------------------------
// Tuned to the UEP Certificate of Registration (UEP Form No. 6):
// ClassID | SubjectCode | Description | Unit | From | To | Day | Room | Inst/Prof
// ---------------------------------------------------------------------------
object UepCorParser {

    private class Group(var code: String, var name: String) {
        var instructor: String = ""
        val ids = mutableListOf<Int>()
    }

    private val dayTokens = listOf(
        "thu" to 4, "tue" to 2, "wed" to 3, "mon" to 1, "fri" to 5, "sat" to 6, "sun" to 7,
        "th" to 4, "su" to 7, "m" to 1, "t" to 2, "w" to 3, "f" to 5, "s" to 6
    )
    private val day3 = mapOf(
        "mon" to 1, "tue" to 2, "wed" to 3, "thu" to 4, "fri" to 5, "sat" to 6, "sun" to 7
    )
    private val day3Regex = Regex("mon|tue|wed|thu|fri|sat|sun")

    // "09:00 AM  12:00 PM" (From and To columns); also tolerates "09.00" and a stray "("
    private val pairRegex = Regex(
        """\(?(\d{1,2})[:.](\d{2})\s*([AP]M)\s+\(?(\d{1,2})[:.](\d{2})\s*([AP]M)""",
        RegexOption.IGNORE_CASE
    )
    private val instructorRegex = Regex("""^[A-Za-z]\.[A-Za-z0-9]+$""")      // E.g. D.ENTICO
    private val priceRegex = Regex("""^\d[\d,]*\.\d{2}$|\d,\d{3}\.\d{2}""")
    private val roomTokenRegex = Regex("""^[A-Za-z0-9().?\-]{1,12}$""")
    private val capWordRegex = Regex("""^[A-Z][a-z]{2,}$""")
    private val wrapWordRegex = Regex("""[A-Za-z]+|\d""")
    private val singleCap = Regex("[A-Z]")
    private val whitespace = Regex("""\s+""")
    private val feeWords = setOf("fee", "sub", "total")

    fun parse(rows: List<String>): List<ScannedClass> {
        // Student-portal schedule page instead of a COR? Use the portal reader.
        if (PortalParser.looksLikePortal(rows)) return PortalParser.parse(rows)

        val out = mutableListOf<ScannedClass>()
        val seen = mutableSetOf<String>()
        val hasHeader = rows.any { isHeader(it.lowercase()) }
        var inTable = !hasHeader
        var group: Group? = null
        var nextId = 1

        fun applyGroup(g: Group) {
            for (i in g.ids) out[i] = out[i].copy(subject = g.name, instructor = g.instructor)
        }

        fun add(
            g: Group, dayList: List<Int>?, st: String, en: String, room: String, forceCheck: Boolean
        ) {
            for (d in (dayList ?: listOf(1))) {
                val key = "${g.code}|${g.name}|$d|$st|$en"
                if (!seen.add(key) && !forceCheck) continue
                out.add(
                    ScannedClass(
                        localId = nextId++,
                        subject = g.name,
                        code = g.code,
                        instructor = g.instructor,
                        room = room,
                        dayOfWeek = d,
                        startTime = st,
                        endTime = en,
                        needsCheck = dayList == null || g.name.isEmpty() || forceCheck || en <= st
                    )
                )
                g.ids.add(out.size - 1)
            }
        }

        for (row in rows) {
            val low = row.lowercase()
            if (isHeader(low)) { inTable = true; continue }
            if (!inTable) continue
            if (low.contains("total units") || low.contains("tuition") || low.contains("scholar")) break

            val tokens = row.split(whitespace).filter { it.isNotEmpty() }
            val m = pairRegex.find(row)
            val times = if (m != null) toTimes(m) else null

            // A row with no readable times
            if (m == null || times == null) {
                val first = tokens.firstOrNull()
                val current = group
                if (first != null && classIdLike(first)) {
                    // A class row whose times were unreadable: keep it, flagged, so it isn't lost
                    val (code, desc) = splitCode(tokens.drop(1))
                    val words = mutableListOf<String>()
                    for (t in desc) {
                        if (t.uppercase() == "AM" || t.uppercase() == "PM") break
                        if (t.any { it.isDigit() } || t.length < 2) continue
                        words.add(t)
                    }
                    val g = Group(code, words.joinToString(" "))
                    group = g
                    add(g, null, "08:00", "09:00", "", true)
                } else if (current != null && tokens.isNotEmpty() && tokens.size <= 4 &&
                    tokens.all { wrapWordRegex.matches(it) }
                ) {
                    // Wrapped description on its own line
                    current.name = (current.name + " " + tokens.joinToString(" ")).trim()
                    applyGroup(current)
                }
                continue
            }

            var pre = row.substring(0, m.range.first).split(whitespace).filter { it.isNotEmpty() }
            var post = row.substring(m.range.last + 1).split(whitespace).filter { it.isNotEmpty() }
            val st = times.first
            val en = times.second

            // New subject (starts with a ClassID) or continuation of the previous one
            val g: Group
            if (pre.isNotEmpty() && classIdLike(pre[0])) {
                pre = pre.drop(1)
                val (code, descAll) = splitCode(pre)
                var desc = descAll
                // drop the Unit column (a lone digit at the end)
                if (desc.size >= 2 && desc.last().length == 1 && desc.last()[0].isDigit()) {
                    desc = desc.dropLast(1)
                }
                g = Group(code, desc.joinToString(" "))
                group = g
            } else {
                val cur = group ?: continue
                val ext = pre.joinToString(" ")
                if (ext.isNotEmpty() && ext.any { it.isLetterOrDigit() }) {
                    cur.name = (cur.name + " " + ext).trim()   // wrapped description
                    applyGroup(cur)
                }
                g = cur
            }

            // Day(s): "Wed", "MonWed", "TueThu"
            val days = mutableListOf<Int>()
            if (post.isNotEmpty()) {
                val d = strictDays(post[0]) ?: lenientDays(post[0])
                if (d != null) {
                    days.addAll(d)
                    post = post.drop(1)
                    while (post.isNotEmpty()) {
                        val d2 = strictDays(post[0])
                        if (d2 != null && post[0].length <= 4 && post[0].all { it.isLetter() }) {
                            days.addAll(d2)
                            post = post.drop(1)
                        } else break
                    }
                }
            }
            val dayList: List<Int>? = if (days.isEmpty()) null else days

            // Room: a few room-looking tokens, stopping at the instructor or fee-table text
            val roomToks = mutableListOf<String>()
            var i = 0
            while (i < post.size && roomToks.size < 4) {
                val t = post[i]
                if (instructorRegex.matches(t) || priceRegex.containsMatchIn(t) ||
                    t.lowercase() in feeWords || capWordRegex.matches(t)
                ) break
                if (!roomTokenRegex.matches(t)) break
                roomToks.add(t)
                i++
            }
            var instructor = ""
            for (j in i until post.size) {
                if (instructorRegex.matches(post[j])) {
                    instructor = post[j]
                    if (j + 1 < post.size && singleCap.matches(post[j + 1])) {
                        instructor += " " + post[j + 1]
                    }
                    break
                }
            }
            val room = roomToks.joinToString(" ").trimEnd('.').trim()
            if (instructor.isNotEmpty() && g.instructor.isEmpty()) {
                g.instructor = instructor
                applyGroup(g)
            }

            add(g, dayList, st, en, room, false)
        }
        return out
    }

    private fun isHeader(low: String): Boolean =
        low.contains("classid") || low.contains("subjectcode") || low.contains("ectcode")

    private fun classIdLike(t: String): Boolean =
        t.length >= 6 && !t.contains(':') && t.count { it.isDigit() } >= 3

    // Code runs up to and including the first token with a digit: "GE ELEC 1", "IM101"
    private fun splitCode(tokens: List<String>): Pair<String, List<String>> {
        for (i in 0 until minOf(4, tokens.size)) {
            if (tokens[i].any { it.isDigit() }) {
                return tokens.take(i + 1).joinToString(" ") to tokens.drop(i + 1)
            }
        }
        return "" to tokens
    }

    private fun toTimes(m: MatchResult): Pair<String, String>? {
        val sh = m.groupValues[1].toInt()
        val sm = m.groupValues[2].toInt()
        val eh = m.groupValues[4].toInt()
        val em = m.groupValues[5].toInt()
        if (sh !in 1..12 || eh !in 1..12 || sm > 59 || em > 59) return null
        return hhmm(sh, sm, m.groupValues[3]) to hhmm(eh, em, m.groupValues[6])
    }

    private fun hhmm(h: Int, m: Int, ap: String): String {
        val h24 = h % 12 + (if (ap.lowercase() == "pm") 12 else 0)
        return String.format(Locale.US, "%02d:%02d", h24, m)
    }

    // "MonWed" -> [1,3], "TueThu" -> [2,4]
    private fun strictDays(tok: String): List<Int>? {
        if (tok.any { it.isDigit() }) return null
        val s = tok.filter { it.isLetter() }.lowercase()
        if (s.isEmpty()) return null
        val days = mutableListOf<Int>()
        var pos = 0
        while (pos < s.length) {
            val hit = dayTokens.firstOrNull { s.startsWith(it.first, pos) } ?: return null
            days.add(hit.second)
            pos += hit.first.length
        }
        return days
    }

    // Forgiving version for OCR slips like "MoniWed"
    private fun lenientDays(tok: String): List<Int>? {
        val s = tok.filter { it.isLetter() }.lowercase()
        val found = day3Regex.findAll(s).map { day3.getValue(it.value) }.toList()
        return found.ifEmpty { null }
    }
}

// ---------------------------------------------------------------------------
// Generic fallback: turns rows of OCR text into class entries. Heuristic: every row
// that contains a time range becomes a class; days, code, room and name are picked
// out of that row.
// ---------------------------------------------------------------------------
object CorParser {

    private val dayTokens = listOf(
        "thu" to 4, "tue" to 2, "wed" to 3, "mon" to 1, "fri" to 5, "sat" to 6, "sun" to 7,
        "th" to 4, "su" to 7, "m" to 1, "t" to 2, "w" to 3, "f" to 5, "s" to 6
    )

    private val timeRegex = Regex(
        """(?<![\d:])(\d{1,2})(?::(\d{2}))?\s*([ap]\.?m\.?)?\s*(?:-|–|—|to)\s*(\d{1,2})(?::(\d{2}))?\s*([ap]\.?m\.?)?(?!\d)""",
        RegexOption.IGNORE_CASE
    )
    private val roomRegex = Regex(
        """\b(?:rm\.?|room|lab(?:oratory)?)\s*[a-z0-9][a-z0-9\-]*""",
        RegexOption.IGNORE_CASE
    )
    private val codeRegex = Regex("""\b([A-Z]{2,6})[ \-]?(\d{1,4}[A-Z]?)\b(?![:.]\d)""")
    private val badPrefixes = setOf("RM", "ROOM", "LAB", "AM", "PM", "SEC", "UNITS", "NO")

    private val numberOnly = Regex("""[\d.,]+""")
    private val punctOnly = Regex("""[|/\-–—,;:()]+""")
    private val skipWords = setOf("AM", "PM", "NN", "NOON")
    private val whitespace = Regex("""\s+""")

    fun parse(rows: List<String>): List<ScannedClass> {
        // Student-portal schedule page? Use the portal reader.
        if (PortalParser.looksLikePortal(rows)) return PortalParser.parse(rows)

        val out = mutableListOf<ScannedClass>()
        val seen = mutableSetOf<String>()
        var pending = listOf<String>()   // earlier rows without a time (wrapped code/name)
        var nextId = 1

        for (row in rows) {
            val low = row.lowercase()

            // 1) every time range in this row
            val matches = mutableListOf<Pair<MatchResult, Pair<String, String>>>()
            for (m in timeRegex.findAll(row)) {
                val sh = m.groups[1]!!.value.toInt()
                val sm = m.groups[2]?.value?.toInt() ?: 0
                val eh = m.groups[4]!!.value.toInt()
                val em = m.groups[5]?.value?.toInt() ?: 0
                val hasHint = m.value.contains(':') || m.groups[3] != null || m.groups[6] != null
                if (!hasHint) continue
                val times = resolve(
                    sh, sm, marker(m.groups[3]?.value), eh, em, marker(m.groups[6]?.value)
                ) ?: continue
                matches.add(m to times)
            }

            if (matches.isEmpty()) {
                if (!(low.contains("description") || low.contains("units"))) {
                    pending = (pending + row).takeLast(2)
                }
                continue
            }

            // 2) day letters next to each time range
            val work = row.toCharArray()
            val tokens = Regex("""\S+""").findAll(row)
                .map { Triple(it.range.first, it.range.last + 1, it.value) }.toList()
            val entries = mutableListOf<Triple<List<Int>?, String, String>>()

            for ((m, times) in matches) {
                for (i in m.range) work[i] = ' '
                var dayList: List<Int>? = null
                val before = tokens.lastOrNull { it.second <= m.range.first }
                val after = tokens.firstOrNull { it.first >= m.range.last + 1 }
                if (before != null) {
                    val d = parseDays(cleanToken(before.third))
                    if (d != null) {
                        dayList = d
                        for (i in before.first until before.second) work[i] = ' '
                    }
                }
                if (dayList == null && after != null) {
                    val d = parseDays(cleanToken(after.third))
                    if (d != null) {
                        dayList = d
                        for (i in after.first until after.second) work[i] = ' '
                    }
                }
                entries.add(Triple(dayList, times.first, times.second))
            }

            var text = squash(work.concatToString())

            // 3) room
            var room = ""
            val rm = roomRegex.find(text)
            if (rm != null) {
                room = rm.value.trim()
                text = text.substring(0, rm.range.first) + " " + text.substring(rm.range.last + 1)
            }

            // 4) subject code (this row, or a wrapped row just above)
            var code = ""
            val pendTexts = pending.toMutableList()
            val cm = findCode(text)
            if (cm != null) {
                code = cm.groupValues[1] + cm.groupValues[2]
                text = text.substring(0, cm.range.first) + " " + text.substring(cm.range.last + 1)
            } else {
                for (idx in pending.indices.reversed()) {
                    val cm2 = findCode(pending[idx])
                    if (cm2 != null) {
                        code = cm2.groupValues[1] + cm2.groupValues[2]
                        val p = pending[idx]
                        pendTexts[idx] = p.substring(0, cm2.range.first) + " " +
                                p.substring(cm2.range.last + 1)
                        break
                    }
                }
            }

            // 5) subject name = whatever text is left
            var name = nameOf(text)
            if (name.isEmpty() && pending.isNotEmpty()) {
                name = nameOf(pendTexts.joinToString(" "))
            }

            for ((dayList, st, en) in entries) {
                for (d in (dayList ?: listOf(1))) {
                    val key = "$code|$name|$d|$st|$en"
                    if (!seen.add(key)) continue
                    out.add(
                        ScannedClass(
                            localId = nextId++,
                            subject = name,
                            code = code,
                            room = room,
                            dayOfWeek = d,
                            startTime = st,
                            endTime = en,
                            needsCheck = dayList == null || name.isEmpty()
                        )
                    )
                }
            }
            pending = emptyList()
        }
        return out
    }

    private fun findCode(s: String): MatchResult? =
        codeRegex.findAll(s).firstOrNull { cm ->
            val prefix = cm.groupValues[1]
            prefix !in badPrefixes && parseDays(prefix) == null
        }

    private fun nameOf(s: String): String =
        s.split(whitespace).filter { t ->
            t.isNotEmpty() &&
                    !numberOnly.matches(t) &&
                    !punctOnly.matches(t) &&
                    t.uppercase().trim('.') !in skipWords
        }.joinToString(" ")

    private fun squash(s: String): String =
        s.split(whitespace).filter { it.isNotEmpty() }.joinToString(" ")

    private fun cleanToken(t: String): String = t.filter { it.isLetter() }

    // "MWF" -> [1,3,5], "TTh" -> [2,4]; null if the token isn't made of day letters
    private fun parseDays(token: String): List<Int>? {
        val s = token.lowercase()
        if (s.isEmpty() || !s.all { it.isLetter() }) return null
        val days = mutableListOf<Int>()
        var pos = 0
        while (pos < s.length) {
            val hit = dayTokens.firstOrNull { s.startsWith(it.first, pos) } ?: return null
            days.add(hit.second)
            pos += hit.first.length
        }
        return days
    }

    private fun marker(s: String?): Boolean? =
        if (s.isNullOrEmpty()) null else s.lowercase().startsWith("p")   // true = PM

    private fun hhmm(h: Int, m: Int): String = String.format(Locale.US, "%02d:%02d", h, m)

    // Works out 24-hour times when AM/PM is missing (assumes school hours)
    private fun resolve(
        sh: Int, sm: Int, sap: Boolean?, eh: Int, em: Int, eap: Boolean?
    ): Pair<String, String>? {
        if (sm > 59 || em > 59 || sh > 24 || eh > 24) return null
        val s24: Int
        val e24: Int
        if (sh > 12 || eh > 12) {
            s24 = sh
            e24 = eh
        } else {
            e24 = when {
                eap != null -> eh % 12 + (if (eap) 12 else 0)
                eh in 1..6 -> eh + 12
                else -> eh
            }
            s24 = if (sap != null) {
                sh % 12 + (if (sap) 12 else 0)
            } else {
                val valid = listOf(sh % 12, sh % 12 + 12).filter { it * 60 + sm < e24 * 60 + em }
                valid.maxOrNull() ?: return null
            }
        }
        if (s24 * 60 + sm >= e24 * 60 + em) return null
        return hhmm(s24, sm) to hhmm(e24, em)
    }
}