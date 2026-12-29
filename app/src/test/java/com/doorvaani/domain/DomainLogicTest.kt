package com.doorvaani.domain

import com.doorvaani.domain.model.CallDirection
import com.doorvaani.domain.model.CallState
import com.doorvaani.domain.model.RecordingSource
import com.doorvaani.domain.model.SecurityLevel
import com.doorvaani.domain.model.VaultRecord
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test
import java.util.concurrent.TimeUnit

class DomainLogicTest {
    @Test
    fun relativeDayLabels() {
        val now = 1_700_000_000_000L
        val todayStart = CallLogFormatter.startOfDay(now)
        assertEquals("Today", CallLogFormatter.relativeDayLabel(todayStart + 1_000, now))
        assertEquals("Yesterday", CallLogFormatter.relativeDayLabel(todayStart - TimeUnit.HOURS.toMillis(2), now))
        assertEquals("Earlier", CallLogFormatter.relativeDayLabel(todayStart - TimeUnit.DAYS.toMillis(3), now))
    }

    @Test
    fun durationFormatting() {
        assertEquals("0:05", CallLogFormatter.formatDuration(5))
        assertEquals("8:12", CallLogFormatter.formatDuration(492))
        assertEquals("1:01:01", CallLogFormatter.formatDuration(3661))
    }

    @Test
    fun insightGeneratorUsesSecurityAndDuration() {
        val secure = VaultRecord("v1", "Guru Ji", "+91 1", 0, 492, CallDirection.OUTGOING, SecurityLevel.Secure, RecordingSource.Internal, "")
        val insight = InsightGenerator.generate(secure)
        assertTrue(insight.contains("Spiritual guidance"))
        assertTrue(insight.contains("Extended exchange"))
        assertTrue(insight.contains("ॐ शान्ति"))

        val standard = secure.copy(displayName = "Unknown", securityLevel = SecurityLevel.Standard, durationSeconds = 12)
        val practical = InsightGenerator.generate(standard)
        assertTrue(practical.contains("Practical daily connection"))
        assertTrue(practical.contains("Brief but purposeful"))
    }

    @Test
    fun spamClassifierBlocksReportedAndShortCodes() {
        val blocked = SpamClassifier.classify("+91 98765 00000", setOf("+91 98765 00000"), knownContact = false, enhancedProtection = true)
        assertTrue(blocked.blocked)

        val known = SpamClassifier.classify("9876543210", emptySet(), knownContact = true, enhancedProtection = true)
        assertFalse(known.blocked)

        val shortCode = SpamClassifier.classify("121", emptySet(), knownContact = false, enhancedProtection = true)
        assertTrue(shortCode.blocked)

        val enhancedOff = SpamClassifier.classify("121", emptySet(), knownContact = false, enhancedProtection = false)
        assertFalse(enhancedOff.blocked)
    }

    @Test
    fun threatLabels() {
        assertEquals("Low", SpamClassifier.threatLabel(0.2f))
        assertEquals("Elevated", SpamClassifier.threatLabel(0.55f))
        assertEquals("High", SpamClassifier.threatLabel(0.9f))
    }

    @Test
    fun callStateMachineHappyPathAndCancel() {
        val dialing = CallStateMachine.startOutgoing("999")
        assertTrue(dialing is CallState.Dialing)
        val ringing = CallStateMachine.advanceFromDialing(dialing)
        assertTrue(ringing is CallState.Ringing)
        val active = CallStateMachine.connect(ringing, 10_000)
        assertTrue(active is CallState.Active)
        val ended = CallStateMachine.end(active, 15_400)
        assertTrue(ended is CallState.Ended)
        assertEquals(5, (ended as CallState.Ended).durationSeconds)

        val cancelled = CallStateMachine.end(CallState.Dialing("111"), 20)
        assertEquals("cancelled", (cancelled as CallState.Ended).reason)
        assertEquals(0, cancelled.durationSeconds)
    }
}
