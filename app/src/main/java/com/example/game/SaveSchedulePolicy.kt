package com.example.game

/**
 * Extension point describing save scheduling triggers without finalizing automatic-save
 * frequencies, periodic intervals, exit hooks, or checkpoint policies.
 *
 * Existing save flows continue to operate through [PreserveExistingSavePolicy] until
 * dedicated scheduling rules are finalized separately.
 */
enum class SaveTrigger {
    MANUAL_EXPLICIT,
    LEGACY_FLOW_PASSTHROUGH,
    STAGE_CHECKPOINT_HOOK,
    SESSION_PAUSE_HOOK,
    PROCESS_EXIT_HOOK
}

sealed interface SaveScheduleDecision {
    data object Defer : SaveScheduleDecision
    data class Proceed(val reason: String) : SaveScheduleDecision
}

interface SaveSchedulePolicy {
    fun evaluate(trigger: SaveTrigger, isDirty: Boolean): SaveScheduleDecision
}

/**
 * Default pass-through policy preserving existing save timing exactly:
 * only explicit manual requests and legacy flow passthroughs proceed;
 * new automatic hooks are intentionally deferred.
 */
object PreserveExistingSavePolicy : SaveSchedulePolicy {
    override fun evaluate(trigger: SaveTrigger, isDirty: Boolean): SaveScheduleDecision {
        return when (trigger) {
            SaveTrigger.MANUAL_EXPLICIT -> SaveScheduleDecision.Proceed("manual_explicit")
            SaveTrigger.LEGACY_FLOW_PASSTHROUGH -> {
                if (isDirty) SaveScheduleDecision.Proceed("legacy_passthrough")
                else SaveScheduleDecision.Defer
            }
            SaveTrigger.STAGE_CHECKPOINT_HOOK,
            SaveTrigger.SESSION_PAUSE_HOOK,
            SaveTrigger.PROCESS_EXIT_HOOK -> SaveScheduleDecision.Defer
        }
    }
}
