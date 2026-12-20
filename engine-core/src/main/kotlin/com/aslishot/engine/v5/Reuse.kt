package com.aslishot.engine.v5

/** Candidates from an authorized caller-provided history. */
data class HistoricalImage(val tenantId: String, val evidenceId: String, val sha256: String, val differenceHash: Long)
data class ReuseCandidate(val evidenceId: String, val exact: Boolean, val distance: Int)

object Reuse {
    private val digest = Regex("[0-9a-f]{64}")

    fun candidates(
        tenantId: String, sha256: String, differenceHash: Long,
        history: List<HistoricalImage>, maxDistance: Int, limit: Int = 5,
    ): List<ReuseCandidate> {
        require(tenantId.isNotBlank() && digest.matches(sha256))
        require(maxDistance in 0..64 && limit in 1..100)
        return history.asSequence()
            .filter { it.tenantId == tenantId && it.evidenceId.isNotBlank() && digest.matches(it.sha256) }
            .map {
                ReuseCandidate(it.evidenceId, it.sha256 == sha256, java.lang.Long.bitCount(it.differenceHash xor differenceHash))
            }
            .filter { it.exact || it.distance <= maxDistance }
            .sortedWith(compareByDescending<ReuseCandidate> { it.exact }.thenBy { it.distance }.thenBy { it.evidenceId })
            .distinctBy { it.evidenceId }
            .take(limit)
            .toList()
    }
}
