package com.alrex.parcool.common.action;

import org.junit.jupiter.api.Test;

import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;

class CrawlDecisionTest {
    @Test
    void forcedSwimmingPoseIsCompatibleButOtherForcedPosesAreNot() {
        assertTrue(CrawlDecision.acceptsForcedPose(false, false));
        assertTrue(CrawlDecision.acceptsForcedPose(true, true));
        assertFalse(CrawlDecision.acceptsForcedPose(true, false));
    }

    @Test
    void releasingTheKeyStopsCrawlingWhenThePlayerCanStand() {
        // PressKey mode, key released, standing space available.
        assertFalse(CrawlDecision.inputAllowsContinue(true, false, false, false));
        // PressKey mode, key held.
        assertTrue(CrawlDecision.inputAllowsContinue(true, true, false, false));
    }

    @Test
    void toggleModeUsesToggleStateOnlyWhenThePlayerCanStand() {
        assertFalse(CrawlDecision.inputAllowsContinue(true, true, true, false));
        assertTrue(CrawlDecision.inputAllowsContinue(true, false, true, true));
    }

    @Test
    void narrowSpaceKeepsCrawlingAfterKeyRelease() {
        // Under a low ceiling the player cannot stand; releasing the key must not force them up.
        assertTrue(CrawlDecision.inputAllowsContinue(false, false, false, false));
        assertTrue(CrawlDecision.inputAllowsContinue(false, false, true, false));
    }

    @Test
    void forcedSwimmingPoseDoesNotBypassTheKeyReleaseCheck() {
        // Regression: the old code skipped the key check whenever the pose was SWIMMING, so a
        // forced pose (TaCZ crawl) could keep ParCool crawling forever. Forced pose compatibility
        // and input handling are independent decisions now.
        assertTrue(CrawlDecision.acceptsForcedPose(true, true));
        assertFalse(CrawlDecision.inputAllowsContinue(true, false, false, false));
    }

    @Test
    void sprintIsKeptWhileSlidingButCancelledForNormalCrawling() {
        assertFalse(CrawlDecision.shouldCancelSprint(true, false, false));
        assertFalse(CrawlDecision.shouldCancelSprint(false, true, false));
        assertTrue(CrawlDecision.shouldCancelSprint(false, false, false));
    }

    @Test
    void postSlideChainWindowKeepsSprintSoTheNextSlideCanStartImmediately() {
        // Slide has ended, the player is still crawling and still sprinting: a fresh crawl-key
        // press may chain another slide, so sprint must not be cleared here.
        assertFalse(CrawlDecision.shouldCancelSprint(false, false, true));
        // Once sprinting stops the chain window closes and normal crawl cancels sprint.
        assertTrue(CrawlDecision.shouldCancelSprint(false, false, false));
    }

    @Test
    void aSlideNeedsFastRunDashOrAnActiveSprintChain() {
        assertTrue(CrawlDecision.slideReady(true, false, false));
        assertTrue(CrawlDecision.slideReady(false, true, true));
        assertFalse(CrawlDecision.slideReady(false, true, false));
        assertFalse(CrawlDecision.slideReady(false, false, true));
    }

    @Test
    void taczIsSuppressedWhileParCoolCrawlsEvenWithDifferentKeys() {
        assertTrue(CrawlDecision.taczShouldTakeOver(true, false, false, true));
    }

    @Test
    void taczIsSuppressedOnTheSharedKeyBeforeParCoolStarts() {
        assertTrue(CrawlDecision.taczShouldTakeOver(false, true, true, true));
        assertFalse(CrawlDecision.taczShouldTakeOver(false, false, true, true));
        assertFalse(CrawlDecision.taczShouldTakeOver(false, true, false, true));
    }

    @Test
    void compatibilitySwitchCanDisableTheTakeover() {
        assertFalse(CrawlDecision.taczShouldTakeOver(true, true, true, false));
    }
}
