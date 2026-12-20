package com.aslishot.app

import com.aslishot.app.ai.AiReview
import com.aslishot.app.ai.ComplaintMatch
import com.aslishot.app.verdict.Headline
import com.aslishot.app.verdict.HeadlineTone
import com.aslishot.app.verdict.Headlines
import com.aslishot.app.verdict.VerdictLevel
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test

class HeadlineTest {
    private fun damage(answer: ComplaintMatch) = AiReview("broken", answer, "seen", "m", damage = answer)
    private fun same(answer: ComplaintMatch) = AiReview("wrong", ComplaintMatch.UNCLEAR, "seen", "m", same = answer)
    private fun of(level: VerdictLevel, review: AiReview?): Headline = Headlines.of(level, review)

    @Test fun realItemWithDamageSaysDamageFound() {
        val h = of(VerdictLevel.NO_ISSUES, damage(ComplaintMatch.YES))
        assertEquals("Damage found", h.title)
        assertEquals(HeadlineTone.GOOD, h.tone)
    }

    @Test fun damageTheComplaintDoesNotConfirmIsOnlyCalledVisible() {
        listOf(ComplaintMatch.NO, ComplaintMatch.UNCLEAR).forEach { match ->
            val h = of(VerdictLevel.NO_ISSUES, AiReview("broken", match, "seen", "m", damage = ComplaintMatch.YES))
            assertEquals("Damage visible", h.title)
            assertEquals("Save it. A person will confirm your complaint.", h.line)
        }
    }

    @Test fun realItemWithNoVisibleDamageAsksForAPerson() {
        assertEquals("We couldn't see damage", of(VerdictLevel.NO_ISSUES, damage(ComplaintMatch.NO)).title)
        assertEquals("Damage isn't clear", of(VerdictLevel.NO_ISSUES, damage(ComplaintMatch.UNCLEAR)).title)
        assertEquals(HeadlineTone.WARN, of(VerdictLevel.NO_ISSUES, damage(ComplaintMatch.NO)).tone)
    }

    @Test fun withoutAPhotoReadingItNeverSaysWhetherThereIsDamage() {
        assertEquals("Live capture complete", of(VerdictLevel.NO_ISSUES, null).title)
    }

    @Test fun captureProblemsComeBeforeDamage() {
        val seen = damage(ComplaintMatch.YES)
        assertEquals("Looks like a screen or print", of(VerdictLevel.FLAGGED, seen).title)
        assertEquals(HeadlineTone.BAD, of(VerdictLevel.FLAGGED, seen).tone)
        assertEquals("Needs a closer look", of(VerdictLevel.SUSPICIOUS, seen).title)
        assertEquals("Partly captured", of(VerdictLevel.RETAKE, seen).title)
    }

    @Test fun wrongItemIsComparedWithTheOrder() {
        assertEquals("Doesn't match your order", of(VerdictLevel.NO_ISSUES, same(ComplaintMatch.NO)).title)
        assertEquals("Looks like what you ordered", of(VerdictLevel.NO_ISSUES, same(ComplaintMatch.YES)).title)
        assertEquals("Couldn't compare with your order", of(VerdictLevel.NO_ISSUES, same(ComplaintMatch.UNCLEAR)).title)
    }

    @Test fun neverAccusesTheCustomer() {
        VerdictLevel.entries.forEach { level ->
            val h = of(level, damage(ComplaintMatch.NO))
            val words = (h.title + " " + h.line).lowercase()
            listOf("fake", "fraud", "%").forEach { assertFalse(words.contains(it)) }
        }
    }
}
