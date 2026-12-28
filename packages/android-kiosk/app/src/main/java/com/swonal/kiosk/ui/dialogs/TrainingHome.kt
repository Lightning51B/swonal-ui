package com.swonal.kiosk.ui.dialogs

import com.swonal.kiosk.db.TrainingProgram
import com.swonal.kiosk.db.calendarDays
import com.swonal.kiosk.net.KioskUiState

internal enum class HomeLibrary { PROGRAMS, WORKOUTS, ROUTINES, EXERCISES }

internal enum class CatalogParent(val label: String) {
    HOME("Home"), MY_PROGRAMS("My programs");

    companion object {
        fun forEntry(entry: String?, planId: String?) =
            if (entry == HomeLibrary.PROGRAMS.name && planId == null) HOME else MY_PROGRAMS
    }
}

/** Home never replaces a session or takes over a partner rotation. */
internal enum class TrainingHome {
    CLOSED, RESUME, CHOOSE_EXERCISE, FREE_LIFT;

    val canBrowse get() = this == FREE_LIFT || this == CHOOSE_EXERCISE

    companion object {
        fun forLifter(ui: KioskUiState, owner: String?, engaged: Boolean): TrainingHome = when {
            owner == null || ui.activeUser?.id != owner || ui.authRequired || ui.authChecking ||
                engaged || ui.safetyEvent != null -> CLOSED
            ui.sessionState.activeSessionId != null || ui.routineSteps.isNotEmpty() ||
                ui.sessionState.partnerModeEnabled || ui.sessionState.queuedWorkout != null -> RESUME
            ui.activeExercise == null -> CHOOSE_EXERCISE
            else -> FREE_LIFT
        }
    }
}

internal data class HomeProgram(val plan: TrainingProgram, val dates: List<Long>, val nextDay: Long) {
    companion object {
        fun next(plans: List<TrainingProgram>, owner: String, today: Long): HomeProgram? {
            val plan = plans.firstOrNull { it.userId == owner && it.nextActiveTemplateId() != null } ?: return null
            val dates = plan.calendarDays(today)
            return dates.getOrNull(plan.completed)?.let { HomeProgram(plan, dates, it) }
        }
    }
}
