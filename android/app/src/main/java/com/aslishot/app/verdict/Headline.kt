package com.aslishot.app.verdict

import com.aslishot.app.ai.AiReview
import com.aslishot.app.ai.ComplaintMatch

enum class HeadlineTone { GOOD, WARN, BAD }

/** The one thing the person reads first. */
data class Headline(val tone: HeadlineTone, val title: String, val line: String)

/**
 * Puts the two checks into one plain answer. Whether the capture looks real comes first; what the photo
 * shows is only reported for a capture that passed. Nothing is said about damage unless it was looked at.
 */
object Headlines {
    fun of(level: VerdictLevel, review: AiReview?): Headline = when (level) {
        VerdictLevel.FLAGGED -> Headline(HeadlineTone.BAD, "Looks like a screen or print", "Please capture the real item itself.")
        VerdictLevel.SUSPICIOUS -> Headline(HeadlineTone.WARN, "Needs a closer look", "A person will check this one.")
        VerdictLevel.RETAKE -> Headline(HeadlineTone.WARN, "Partly captured", "Here is what we got.")
        VerdictLevel.NO_ISSUES -> passed(review)
    }

    private fun passed(review: AiReview?): Headline = when {
        review?.same != null -> when (review.same) {
            ComplaintMatch.NO -> Headline(HeadlineTone.GOOD, "Doesn't match your order", "Save it and share it with the seller.")
            ComplaintMatch.YES -> Headline(HeadlineTone.WARN, "Looks like what you ordered", "You can still save it for a person to check.")
            ComplaintMatch.UNCLEAR -> Headline(HeadlineTone.WARN, "Couldn't compare with your order", "A person will check it.")
        }
        review?.damage != null -> when (review.damage) {
            ComplaintMatch.YES ->
                if (review.match == ComplaintMatch.YES) Headline(HeadlineTone.GOOD, "Damage found", "Save it and share it with the seller.")
                else Headline(HeadlineTone.GOOD, "Damage visible", "Save it. A person will confirm your complaint.")
            ComplaintMatch.NO -> Headline(HeadlineTone.WARN, "We couldn't see damage", "Take a closer photo, or save it for a person to check.")
            ComplaintMatch.UNCLEAR -> Headline(HeadlineTone.WARN, "Damage isn't clear", "Take a closer photo, or save it for a person to check.")
        }
        else -> Headline(HeadlineTone.GOOD, "Live capture complete", "A person will check the damage.")
    }
}
