package com.swonal.kiosk.db

import com.swonal.kiosk.model.WorkoutBlock
import com.swonal.kiosk.model.WorkoutBlockItem
import kotlinx.coroutines.runBlocking
import org.junit.jupiter.api.Assertions.*
import org.junit.jupiter.api.Test

class HouseholdProgramsTest {
    @Test fun anotherHouseholdMemberCanEnrollFromAnAlreadyLinkedWorkout() = runBlocking {
        SwonalDatabase(":memory:").use { db ->
            val a = db.createUser("Alex").id
            val b = db.createUser("Sam").id
            val c = db.createUser("Dana").id
            val workout = db.createTemplate(a, "Press", null, emptyList())
            val plan = db.createProgram(TrainingProgram(b, "Push", listOf(listOf(workout.id))), household = true)
            val third = db.enrollHouseholdProgram(c, plan.id)
            assertEquals(workout.id, db.enrollHouseholdProgram(a, plan.id).weeks.single().single())
            val link = third.weeks.single().single()
            assertEquals(null, db.updateTemplate(link, name = "Hidden edit"))
            assertEquals(null, db.setTemplateArchived(link, false))
            assertFalse(db.deleteTemplate(link))
            db.updateTemplate(workout.id, name = "Chest press")
            assertTrue(db.deleteUser(a))
            val deleted = db.collectSyncPushRequest().templates.single { it.id == workout.id }.copy(
                updatedAtMs = System.currentTimeMillis() + 1000, deletedAtMs = System.currentTimeMillis()
            )
            repeat(2) {
                db.applyPulledSync(SyncPullResponse(serverTimeMs = deleted.updatedAtMs, templates = listOf(deleted)))
            }
            assertEquals("Chest press", db.getTemplateById(third.weeks.single().single())?.name)
            db.applyPulledSync(SyncPullResponse(serverTimeMs = deleted.updatedAtMs,
                templates = listOf(deleted.copy(householdDeletion = true))))
            assertEquals(null, db.getTemplateById(third.weeks.single().single()))
        }
    }

    @Test fun existingProgressSurvivesEnrollmentEditsAndRestore() = runBlocking {
        SwonalDatabase(":memory:").use { db ->
            val a = db.createUser("Sam").id
            val b = db.createUser("Lee").id
            val exercise = db.createExercise("Household row", "Back")
            fun blocks(reps: Int) = listOf(WorkoutBlock(items = listOf(WorkoutBlockItem(exercise.id, targetReps = reps))))
            val workout = db.createTemplate(a, "Row", null, blocks(8))
            val plan = db.createProgram(TrainingProgram(a, "Build", listOf(listOf(workout.id, workout.id))))
            val session = db.createSession(a, workout.id)
            db.insertSetAndEvaluatePr(session.id, a, exercise.id, 1, "standard", 0, 20.0, 8, 160.0, null, 25.0)
            db.markSessionCompleted(session.id)
            val prior = db.listPrograms(a).single()
            assertEquals(1, prior.completed)
            assertFalse(db.householdPrograms(b).single().enrolled)
            assertTrue(db.listPrograms(b).isEmpty())
            var checks = 0
            val denied = runCatching { db.enrollHouseholdProgram(b, plan.id) { ++checks == 1 } }
            assertTrue(denied.exceptionOrNull() is ProgramWriteDenied)
            assertTrue(db.listTemplates(b).isEmpty())
            val run = db.enrollHouseholdProgram(b, plan.id)
            assertEquals(run.id, db.enrollHouseholdProgram(b, plan.id).id)
            assertEquals(0, run.completed)
            assertEquals(prior, db.listPrograms(a).single())
            val id = run.weeks.flatten().distinct().single()
            val before = db.currentProgramTemplate(b, run.id, id)
            assertEquals(blocks(8), before?.blocks)
            db.updateTemplate(workout.id, blocks = blocks(12))
            assertEquals(blocks(8), before?.blocks)
            assertEquals(blocks(12), db.currentProgramTemplate(b, run.id, id)?.blocks)
            val standalone = db.createSession(b, workout.id)
            db.insertSetAndEvaluatePr(standalone.id, b, exercise.id, 1, "standard", 0, 10.0, 12, 120.0, null, 14.0)
            db.markSessionCompleted(standalone.id)
            assertEquals(1, db.listPrograms(b).single().completed)
            assertEquals(prior, db.listPrograms(a).single())
            val backup = db.exportRestoreBundle()
            SwonalDatabase(":memory:").use { replica ->
                val pull = SyncPullResponse(users = backup.users, exercises = backup.exercises,
                    templates = backup.templates, programs = backup.programs, sessions = backup.sessions, setLogs = backup.setLogs)
                repeat(2) { replica.applyPulledSync(pull) }
                assertEquals(prior, replica.listPrograms(a).single())
                assertEquals(1, replica.listPrograms(b).single().completed)
                assertEquals(8, replica.getSessionWithLogs(session.id)?.setLogs?.single()?.repsCompleted)
                assertTrue(replica.deleteUser(a))
                assertEquals(blocks(12), replica.currentProgramTemplate(b, run.id, id)?.blocks)
            }
        }
    }
}
