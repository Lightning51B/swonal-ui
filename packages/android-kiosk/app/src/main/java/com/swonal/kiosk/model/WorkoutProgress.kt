package com.swonal.kiosk.model

data class ProgressMove(
    val exerciseId: String,
    val active: Boolean,
    val sets: List<Boolean>,
    val current: Int,
    val target: String
)

data class ProgressSegment(val size: Int, val filled: Int)

data class WorkoutProgress(
    val block: Int,
    val type: String,
    val round: Int,
    val rounds: Int,
    val step: Int,
    val segments: List<ProgressSegment>,
    val moves: List<ProgressMove>
) {
    val total = segments.sumOf { it.size }

    companion object {
        // Enrollment can split a source block around rest intervals and emit one item per round.
        private val sourceBlock = Regex("^Block (\\d+)\\b")
        private val sourceRound = Regex("""(?:^| · )Round (\d+)\b""")

        fun build(steps: List<RoutineStep>, index: Int, logs: List<SetLog>): WorkoutProgress? {
            val active = steps.getOrNull(index) ?: return null
            val done = logs.mapNotNull { log ->
                log.stepIndex?.takeIf { steps.getOrNull(it)?.exerciseId == log.exerciseId }
            }.toSet()
            val blocks = steps.indices.groupBy { i ->
                val step = steps[i]
                val source = sourceBlock.find(step.sourceSet.orEmpty())?.value
                source ?: "local:${step.blockIndex}"
            }.values.toList()
            val block = blocks.indexOfFirst { index in it }
            val indices = blocks[block]
            val imported = sourceBlock.containsMatchIn(active.sourceSet.orEmpty())
            val groups = indices.groupBy { i ->
                val step = steps[i]
                if (imported) "${step.exerciseId}:${step.accessory}" else step.itemIndex.toString()
            }.values.toList()
            val position = groups.indexOfFirst { index in it }
            val visible = groups.drop((position - 1).coerceIn(0, (groups.size - 3).coerceAtLeast(0))).take(3)
            val rounds = indices.mapNotNull { sourceRound.find(steps[it].sourceSet.orEmpty())?.groupValues?.get(1) }.distinct()
            val round = sourceRound.find(active.sourceSet.orEmpty())?.groupValues?.get(1)
            val type = when {
                active.blockType == "WARMUP" -> "WARMUP"
                active.blockType == "STRAIGHT_SET" && rounds.size > 1 && groups.size > 1 -> "SUPERSET"
                else -> active.blockType.replace('_', ' ')
            }
            val cycling = type == "CIRCUIT" || type == "SUPERSET"
            return WorkoutProgress(
                block, type,
                if (round != null) rounds.indexOf(round) + 1 else groups[position].indexOf(index) + 1,
                if (round != null) rounds.size else if (cycling) groups.maxOf { it.size } else groups[position].size,
                index + 1,
                blocks.mapIndexed { i, positions ->
                    // The active segment is a cursor. Other blocks only show logged work.
                    val filled = if (i == block) positions.indexOf(index) + 1 else positions.count(done::contains)
                    ProgressSegment(positions.size, filled)
                },
                visible.map { sets ->
                    val current = sets.indexOf(index)
                    val step = steps[sets.firstOrNull { it >= index } ?: sets.last()]
                    val target = when {
                        step.targetSeconds == null -> step.targetReps.toString()
                        step.targetReps == 1 -> "${step.targetSeconds}s"
                        else -> "${step.targetReps}+${step.targetSeconds}s"
                    }
                    ProgressMove(step.exerciseId, current >= 0, sets.map(done::contains), current, target)
                }
            )
        }
    }
}
