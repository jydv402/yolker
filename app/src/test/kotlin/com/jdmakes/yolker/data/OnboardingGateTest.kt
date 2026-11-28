package com.jdmakes.yolker.data

import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Test

class OnboardingGateTest {
    @Test
    fun `fresh install with no media uri shows onboarding`() {
        assertTrue(
            PrefsStore.resolveShouldShowOnboarding(
                onboardingCompleted = false,
                hasMediaTreeUri = false,
            ),
        )
    }

    @Test
    fun `existing install with saved media uri skips onboarding`() {
        assertFalse(
            PrefsStore.resolveShouldShowOnboarding(
                onboardingCompleted = false,
                hasMediaTreeUri = true,
            ),
        )
    }

    @Test
    fun `completed onboarding stays skipped even if media uri is later cleared or revoked`() {
        assertFalse(
            PrefsStore.resolveShouldShowOnboarding(
                onboardingCompleted = true,
                hasMediaTreeUri = false,
            ),
        )
        assertFalse(
            PrefsStore.resolveShouldShowOnboarding(
                onboardingCompleted = true,
                hasMediaTreeUri = true,
            ),
        )
    }
}
