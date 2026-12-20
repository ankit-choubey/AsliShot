package com.aslishot.engine.v5

enum class ClaimCategory { DAMAGE, WRONG_ITEM, OTHER }
enum class EvidenceGap { NONE, OVERVIEW, DETAIL, ATTACHMENT, BOUNDARY, LABEL, ANGLE, MOTION, BLUR, SCALE, REFERENCE, EXPECTED_PART }
enum class NextAction {
    OVERVIEW, DAMAGE_CLOSEUP, ATTACHMENT_POINT, SEAL_OR_BOUNDARY, LABEL, ALTERNATE_ANGLE,
    MOVE_SIDEWAYS, HOLD_STEADY, MOVE_CLOSER, SELECT_REFERENCE, COMPARE_EXPECTED_PART, MANUAL_REVIEW, FINISH,
}

data class RecoveryContext(
    val category: ClaimCategory,
    val gap: EvidenceGap,
    val integrityInvalid: Boolean,
    val productMismatch: Boolean,
    val captureConsented: Boolean,
    val safeToCapture: Boolean,
    val remainingAttempts: Int,
    val remainingMillis: Long,
    val availableActions: Set<NextAction>,
    val completedActions: Set<NextAction>,
)

object Recovery {
    /** Suggests one action. The caller records it, debits the budget and asks for consent before capture. */
    fun next(context: RecoveryContext): NextAction {
        if (context.integrityInvalid || context.productMismatch) return NextAction.MANUAL_REVIEW
        if (context.gap == EvidenceGap.NONE) return NextAction.FINISH
        if (!context.captureConsented || !context.safeToCapture ||
            context.remainingAttempts <= 0 || context.remainingMillis <= 0
        ) return NextAction.MANUAL_REVIEW

        val action = when (context.gap) {
            EvidenceGap.NONE -> return NextAction.FINISH
            EvidenceGap.OVERVIEW -> NextAction.OVERVIEW
            EvidenceGap.DETAIL -> NextAction.DAMAGE_CLOSEUP
            EvidenceGap.ATTACHMENT -> NextAction.ATTACHMENT_POINT
            EvidenceGap.BOUNDARY -> NextAction.SEAL_OR_BOUNDARY
            EvidenceGap.LABEL -> NextAction.LABEL
            EvidenceGap.ANGLE -> NextAction.ALTERNATE_ANGLE
            EvidenceGap.MOTION -> NextAction.MOVE_SIDEWAYS
            EvidenceGap.BLUR -> NextAction.HOLD_STEADY
            EvidenceGap.SCALE -> NextAction.MOVE_CLOSER
            EvidenceGap.REFERENCE -> NextAction.SELECT_REFERENCE
            EvidenceGap.EXPECTED_PART -> NextAction.COMPARE_EXPECTED_PART
        }
        if (action !in context.availableActions || action in context.completedActions) return NextAction.MANUAL_REVIEW
        if (context.category != ClaimCategory.DAMAGE &&
            action in setOf(NextAction.DAMAGE_CLOSEUP, NextAction.ATTACHMENT_POINT, NextAction.SEAL_OR_BOUNDARY, NextAction.COMPARE_EXPECTED_PART)
        ) return NextAction.MANUAL_REVIEW
        return action
    }
}
