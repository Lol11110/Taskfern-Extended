package com.riyadmondol2006.taskfern.university

import androidx.room.Entity
import androidx.room.Index
import androidx.room.PrimaryKey
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.ensureActive
import kotlinx.coroutines.withContext
import org.jsoup.Jsoup
import org.jsoup.nodes.Element
import java.net.URL
import java.time.DayOfWeek
import java.time.LocalDate
import java.time.LocalTime
import java.time.format.DateTimeFormatter
import java.time.format.ResolverStyle
import java.time.temporal.TemporalAdjusters
import javax.net.ssl.HttpsURLConnection

@Entity(tableName = "university_events", indices = [Index("groupName", "date")])
data class Lesson(
    @PrimaryKey val id: String,
    val source: String,
    val groupName: String,
    val subject: String,
    val lessonType: String?,
    val teacher: String?,
    val building: String?,
    val room: String?,
    val date: LocalDate,
    val start: LocalTime,
    val end: LocalTime,
    val subgroup: String?,
    val weekType: String?,
    val status: String,
    val updatedAt: Long,
)

interface ScheduleProvider {
    suspend fun load(group: String, faculty: Int, date: LocalDate): List<Lesson>
}

internal data class ScheduleWeek(val first: LocalDate, val last: LocalDate, val lessons: List<Lesson>)

internal object KnrtuHtml {
    private val datePattern = Regex("""\d{2}\.\d{2}\.\d{4}""")
    private val dayFormat = DateTimeFormatter.ofPattern("dd.MM.uuuu").withResolverStyle(ResolverStyle.STRICT)
    private val timePattern = Regex("""(\d{2}:\d{2})\s*-\s*(\d{2}:\d{2})""")
    private val titlePattern = Regex("""(.+?)\s*\(([^()]+)\)$""")
    private val groupPattern = Regex("""form2\.g\.value='(\d+)'""")

    fun groupId(html: String, group: String): Int {
        val matches = Jsoup.parse(html).select("div[onclick]").filter { element ->
            element.text() == group && "'www_Ggrid.jsp'" in element.attr("onclick")
        }.mapNotNull { groupPattern.find(it.attr("onclick"))?.groupValues?.get(1)?.toInt() }.distinct()
        return matches.single()
    }

    fun week(html: String, group: String, expected: LocalDate, timestamp: Long): ScheduleWeek {
        val doc = Jsoup.parse(html)
        require(doc.title().split(' ').contains(group))
        val form = requireNotNull(doc.selectFirst("form[action=www_Ggrid.jsp]"))
        require(form.selectFirst("input[name=d]")?.attr("value") == expected.toString())
        val header = form.select("small").text()
        val bounds = datePattern.findAll(header).map { LocalDate.parse(it.value, dayFormat) }.toList()
        require(bounds.size == 2 && bounds.last() >= bounds.first() && bounds.last() <= bounds.first().plusYears(1))
        val parity = Regex("""(неч[её]тная|ч[её]тная) неделя""", RegexOption.IGNORE_CASE).find(header)?.groupValues?.get(1)
        val rows = requireNotNull(doc.selectFirst("table.brstu-table")).select("tr").filter { it.childrenSize() > 0 }
        require(rows.size == 9)
        val dates = rows.first().children().drop(1).map { LocalDate.parse(requireNotNull(datePattern.find(it.text())).value, dayFormat) }
        val monday = expected.with(TemporalAdjusters.previousOrSame(DayOfWeek.MONDAY))
        require(dates.size in 6..7 && dates == dates.indices.map { monday.plusDays(it.toLong()) })
        val lessons = mutableListOf<Lesson>()
        for ((index, row) in rows.drop(1).withIndex()) {
            val cells = row.children()
            require(cells.size == dates.size + 1 && cells.first()!!.text().startsWith("${index + 1} пара"))
            val time = requireNotNull(timePattern.find(cells.first()!!.text()))
            val start = LocalTime.parse(time.groupValues[1])
            val end = LocalTime.parse(time.groupValues[2])
            require(end > start)
            for ((day, cell) in dates.zip(cells.drop(1))) {
                if (cell.text().isBlank()) continue
                require(cell.children().isNotEmpty())
                for (block in cell.children().filter { it.text().isNotBlank() }) {
                    val parts = mutableListOf<Element>()
                    for (node in block.childNodes()) {
                        if (node is Element && node.tagName() == "b") parts.add(Element("div"))
                        parts.lastOrNull()?.appendChild(node.clone())
                    }
                    require(parts.isNotEmpty())
                    parts.forEachIndexed { index, part ->
                        val lesson = parseLesson(part, group, day, start, end, parity, timestamp)
                        lessons.add(lesson.copy(id = "${lesson.id}/$index"))
                    }
                }
            }
        }
        require(lessons.map { it.id }.distinct().size == lessons.size)
        return ScheduleWeek(bounds.first(), bounds.last(), lessons)
    }

    private fun parseLesson(block: Element, group: String, day: LocalDate, start: LocalTime, end: LocalTime,
                            parity: String?, timestamp: Long): Lesson {
        val room = block.selectFirst("b")?.text()?.ifBlank { null }
        val subjectLine = block.textNodes().map { it.text().trim() }.first { it.isNotBlank() && it != "," }
        val match = titlePattern.matchEntire(subjectLine)
        val subject = match?.groupValues?.get(1)?.trim() ?: subjectLine
        val teacher = block.select("a").joinToString(", ") { it.text() }.ifBlank { null }
        var subgroup: String? = null
        var begins = start
        var ends = end
        for (span in block.select("span")) {
            val note = span.text().removePrefix("*").trim()
            val groupNote = Regex("""(\d+)\s*гр\.?""").matchEntire(note)
            if (groupNote != null) subgroup = groupNote.groupValues[1]
            else {
                val times = requireNotNull(Regex("""С (\d{1,2})-(\d{2}) ПО (\d{1,2})-(\d{2})""",
                    RegexOption.IGNORE_CASE).matchEntire(note)).groupValues
                begins = LocalTime.of(times[1].toInt(), times[2].toInt())
                ends = LocalTime.of(times[3].toInt(), times[4].toInt())
                require(ends > begins)
            }
        }
        val building = room?.substringBefore('-', "")?.takeIf { it.isNotEmpty() }
        val id = "knrtu/$group/$day/$start/${subgroup.orEmpty()}/$subject"
        return Lesson(id, "knrtu", group, subject, match?.groupValues?.get(2), teacher, building, room, day, begins, ends,
            subgroup, parity, "scheduled", timestamp)
    }
}

class KnrtuScheduleProvider : ScheduleProvider {
    override suspend fun load(group: String, faculty: Int, date: LocalDate): List<Lesson> = withContext(Dispatchers.IO) {
        require(group.isNotBlank() && faculty > 0)
        // A subset of mobile routes closes the platform TLS handshake before sending a certificate.
        // Retry this host with TLS 1.2 only on EOF and keep Android's normal trust and hostname checks.
        var compatibilitySocket: javax.net.ssl.SSLSocketFactory? = null
        fun page(path: String): String {
            try {
                return fetch(path, compatibilitySocket)
            } catch (e: javax.net.ssl.SSLHandshakeException) {
                if (compatibilitySocket != null || e.cause !is java.io.EOFException) throw e
                compatibilitySocket = javax.net.ssl.SSLContext.getInstance("TLSv1.2").apply { init(null, null, null) }.socketFactory
                return fetch(path, compatibilitySocket)
            }
        }
        val id = KnrtuHtml.groupId(page("www_GFgrid.jsp?dt=$date&f=$faculty"), group)
        val stamp = System.currentTimeMillis()
        fun week(d: LocalDate) = KnrtuHtml.week(page("www_Ggrid.jsp?f=$faculty&g=$id&d=$d"), group, d, stamp)
        val current = week(date)
        val result = mutableListOf<Lesson>()
        var day = current.first
        while (day <= current.last) {
            ensureActive()
            val w = if (day == date) current else week(day)
            require(w.first == current.first && w.last == current.last)
            result += w.lessons.filter { it.date in w.first..w.last }
            day = day.with(TemporalAdjusters.next(DayOfWeek.MONDAY))
        }
        require(result.isNotEmpty() && result.distinctBy { it.id }.size == result.size)
        result
    }

    private fun fetch(path: String, socket: javax.net.ssl.SSLSocketFactory?): String {
        val connection = URL("https://www.kstu.ru/$path").openConnection() as HttpsURLConnection
        try {
            if (socket != null) connection.sslSocketFactory = socket
            connection.connectTimeout = 12_000
            connection.readTimeout = 20_000
            connection.instanceFollowRedirects = false
            require(connection.responseCode == 200)
            return connection.inputStream.bufferedReader(Charsets.UTF_8).use { reader ->
                val result = StringBuilder()
                val buffer = CharArray(8192)
                while (true) {
                    val count = reader.read(buffer)
                    if (count < 0) break
                    require(result.length + count <= 2_000_000)
                    result.append(buffer, 0, count)
                }
                result.toString()
            }
        } finally { connection.disconnect() }
    }
}
