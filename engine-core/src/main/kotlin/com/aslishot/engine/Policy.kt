package com.aslishot.engine

object Policy {
    fun decide(source: Source, config: Thresholds, observations: List<Observation>, calibrationValidated: Boolean = false, integrityValid: Boolean = false): Pair<Outcome,List<String>> {
        val reasons = when {
            source != Source.LIVE_CAMERA -> "LIVE_EVIDENCE_REQUIRED"
            !calibrationValidated || config.calibrationRunId == null -> "DEVELOPMENT_OR_UNVALIDATED_CALIBRATION"
            !integrityValid -> "INTEGRITY_UNVERIFIED"
            else -> {
                val byId=observations.associateBy { it.id }
                if (listOf("anchor","quality-claim","light-claim","geometry-local","motion").any { byId[it]?.state!=State.SUPPORTED }) "REQUIRED_OBSERVATION_UNAVAILABLE"
                else "PRESENTATION_POLICY_NOT_VALIDATED"
            }
        }
        return Outcome.INCONCLUSIVE to listOf(reasons)
    }
    fun recovery(observations: List<Observation>, attempt: Int, config: Thresholds, userAllows: Boolean, elapsedSeconds: Double, budgetSeconds: Double, allowedActions: Set<String>? = null): String? {
        if (!userAllows || attempt<0 || !elapsedSeconds.isFinite() || !budgetSeconds.isFinite() || elapsedSeconds<0 || budgetSeconds<=0 || attempt>=minOf(config.maxExtraCaptures,1) || elapsedSeconds>=budgetSeconds) return null
        val reasons=observations.filter { it.state==State.INCONCLUSIVE }.flatMap { it.reasonCodes }.toSet()
        val actions=listOf(
            Triple(setOf("REGIONS_UNCONFIRMED","ORIGINAL_LINK_UNPROVEN","TRACK_LOST","FRAME_GAP","ANCHOR_INSUFFICIENT_POINTS"),"RETAKE_CLAIM_REGION",5),
            Triple(setOf("BLUR","LOW_VALID_COVERAGE"),"HOLD_STEADY",3),
            Triple(setOf("ROI_TOO_SMALL"),"MOVE_CLOSER",4),
            Triple(setOf("GLARE"),"CHANGE_ANGLE",4),
            Triple(setOf("NO_VALID_COMPARABLE_REFERENCE","REFERENCE_PROJECTION_UNSTABLE","UNRELIABLE_REFERENCE_PLANE","HELDOUT_REFERENCE_ERROR","INSUFFICIENT_SPREAD","TOO_FEW_HELDOUT_POINTS"),"SELECT_REFERENCE",4),
            Triple(setOf("ROTATION_EXCESSIVE","INSUFFICIENT_LATERAL_MOTION","INADEQUATE_GEOMETRY","MOTION_MISMATCH"),"MOVE_SIDEWAYS",4),
        )
        return actions.firstOrNull { (codes,action,cost) -> (allowedActions==null || action in allowedActions) && reasons.any { it in codes } && elapsedSeconds+cost<=budgetSeconds }?.second
    }
}
