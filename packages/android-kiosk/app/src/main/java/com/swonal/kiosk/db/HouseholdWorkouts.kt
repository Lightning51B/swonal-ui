package com.swonal.kiosk.db

import androidx.sqlite.SQLiteConnection
import com.swonal.kiosk.model.SwonalJson
import com.swonal.kiosk.model.WorkoutTemplate
import com.swonal.kiosk.util.IsoTime
import java.util.UUID
import kotlinx.serialization.encodeToString

// Match householdWorkouts.ts. Keep personal program references and prior readers intact.
private const val LINK_PREFIX = "daba51ed"
private val linkPattern = Regex("^$LINK_PREFIX-[0-9a-f]{4}-3[0-9a-f]{3}-[89ab][0-9a-f]{3}-[0-9a-f]{12}$")
internal fun isWorkoutLink(id: String) = id.startsWith(LINK_PREFIX) && linkPattern.matches(id)
internal fun workoutLinkId(user: String, source: String): String {
    val key = SwonalJson.encodeToString(listOf(user, source))
    return LINK_PREFIX + UUID.nameUUIDFromBytes(key.toByteArray()).toString().drop(LINK_PREFIX.length)
}

internal fun matchesProgramWorkout(user: String, expected: String?, actual: String?): Boolean =
    expected != null && actual != null && (expected == actual ||
        (isWorkoutLink(expected) && !isWorkoutLink(actual) && workoutLinkId(user, actual) == expected))

internal fun sourceIds(c: SQLiteConnection, rows: List<WorkoutTemplate>): Map<String, String> =
    sourceIds(c, rows.filter { isWorkoutLink(it.id) }.associate { it.id to it.userId })

internal fun sourceIds(c: SQLiteConnection, linkOwners: Map<String, String>): Map<String, String> {
    if (linkOwners.isEmpty()) return emptyMap()
    val owners = linkOwners.values.distinct()
    val sources = mutableMapOf<String, String>()
    c.prepare("SELECT id FROM workout_templates WHERE deleted_at_ms IS NULL").useStmt { s ->
        while (s.step()) {
            val source = s.getText(0)
            if (isWorkoutLink(source)) continue
            for (owner in owners) {
                val key = workoutLinkId(owner, source)
                if (linkOwners[key] == owner) sources[key] = source
            }
        }
    }
    return sources
}

internal fun SwonalDatabase.resolveWorkouts(c: SQLiteConnection, rows: List<WorkoutTemplate>): List<WorkoutTemplate> {
    if (rows.none { isWorkoutLink(it.id) }) return rows
    val sources = sourceIds(c, rows)
    if (sources.isEmpty()) return rows.filterNot { isWorkoutLink(it.id) }
    val byId = rows.associateBy { it.id }
    return rows.mapNotNull { row ->
        if (!isWorkoutLink(row.id)) return@mapNotNull row
        val id = sources[row.id] ?: return@mapNotNull null
        val source = byId[id] ?: liveTemplateUnlocked(c, id) ?: return@mapNotNull null
        row.copy(name = source.name, description = source.description, blocks = source.blocks,
            blocksJson = source.blocksJson, updatedAt = source.updatedAt)
    }
}

internal fun SwonalDatabase.linkWorkouts(
    c: SQLiteConnection, user: String, weeks: List<List<String>>
): List<List<String>> {
    val now = System.currentTimeMillis()
    val templates = listTemplatesUnlocked(c).associateBy { it.id }
    val sources = sourceIds(c, templates.values.toList())
    val mapped = weeks.flatten().distinct().associateWith { requested ->
        val id = sources[requested] ?: requested
        val source = requireNotNull(templates[id]) { "Workout unavailable" }
        if (source.userId == user) return@associateWith id
        requireKnownExercisesUnlocked(c, source.blocks)
        val key = workoutLinkId(user, id)
        if (!templateExistsUnlocked(c, key)) {
            insertTemplateUnlocked(c, key, user, source.name, source.description, source.blocksJson,
                "[]", now, IsoTime.formatUtc(now), archived = true)
        } else require(liveTemplateUnlocked(c, key)?.userId == user)
        key
    }
    return weeks.map { week -> week.map { mapped.getValue(it) } }
}
