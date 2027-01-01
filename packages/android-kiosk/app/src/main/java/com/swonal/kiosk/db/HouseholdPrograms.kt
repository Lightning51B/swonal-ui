package com.swonal.kiosk.db

import com.swonal.kiosk.model.SwonalJson
import java.util.UUID
import kotlinx.serialization.Serializable
import kotlinx.serialization.encodeToString

@Serializable
internal data class HouseholdProgram(
    val id: String, val name: String, val level: String, val description: String,
    val weeks: Int, val workouts: Int, val enrolled: Boolean
)

// Read base weeks, never the lifter's overrides, extra days or completion history.
private fun List<TrainingProgram>.definitions() = filter { it.state.libraryId == null }
    .groupBy { it.state.root }.mapValues { (root, runs) -> runs.find { it.id == root } ?: runs.last() }

internal suspend fun SwonalDatabase.householdPrograms(userId: String) = withDb { c ->
    val plans = readPrograms(c)
    val enrolled = plans.filter { it.userId == userId }.map { it.state.root }.toSet()
    plans.definitions().map { (root, plan) ->
        HouseholdProgram(root, plan.name, plan.level, plan.description, plan.weeks.size,
            plan.weeks.sumOf { it.size }, root in enrolled)
    }
}

internal suspend fun SwonalDatabase.enrollHouseholdProgram(
    userId: String, root: String, authorized: () -> Boolean = { true }
): TrainingProgram = withTx { c ->
    requireProgramWrite(authorized)
    require(liveUserExistsUnlocked(c, userId))
    val source = requireNotNull(readPrograms(c).definitions()[root])
    val existing = listProgramsUnlocked(c, userId).firstOrNull { it.state.root == root }
    val result = existing ?: run {
        val key = SwonalJson.encodeToString(listOf("enrollment", userId, root))
        val first = UUID.nameUUIDFromBytes(key.toByteArray()).toString()
        val id = if (programDeletedUnlocked(c, first, userId)) UUID.randomUUID().toString() else first
        val now = System.currentTimeMillis()
        val plan = source.copy(id = id, userId = userId, createdAtMs = now, run = ProgramRun(root, now),
            weeks = linkWorkouts(c, userId, source.weeks))
        insertProgram(c, plan, true)
        listProgramsUnlocked(c, userId).single { it.id == id }
    }
    requireProgramWrite(authorized)
    result
}
