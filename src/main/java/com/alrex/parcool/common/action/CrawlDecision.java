package com.alrex.parcool.common.action;

/**
 * Pure decision helpers for crawl/slide state. Kept free of Minecraft types so the exact
 * key-release, narrow-space, sprint and TaCZ-takeover rules can be unit tested without a client.
 */
public final class CrawlDecision {
    private CrawlDecision() {
    }

    /**
     * ParCool may take over a forced SWIMMING pose (TaCZ crawl), but must not start or continue
     * while another mod forces a pose that is not compatible with crawling.
     */
    public static boolean acceptsForcedPose(boolean hasForcedPose, boolean forcedIsSwimming) {
        return !hasForcedPose || forcedIsSwimming;
    }

    /**
     * @param canStandUp    the player can physically fit while standing (not under a low ceiling)
     * @param keyDown       the crawl key is currently held (PressKey mode)
     * @param toggleMode    crawl control is Toggle instead of PressKey
     * @param toggleStatus  current toggle state
     * @return whether the current input still wants the crawl action to continue
     */
    public static boolean inputAllowsContinue(boolean canStandUp, boolean keyDown,
                                              boolean toggleMode, boolean toggleStatus) {
        // Only a player that cannot stand up may keep crawling after releasing the key.
        // Previously this was skipped whenever the pose happened to be SWIMMING, which let a
        // forced pose from another mod keep the player crawling forever.
        if (!canStandUp) return true;
        return toggleMode ? toggleStatus : keyDown;
    }

    /**
     * Sliding keeps sprinting, and so does the post-slide chain window while the player is still
     * sprinting. Ordinary crawling suppresses it.
     */
    public static boolean shouldCancelSprint(boolean slideDoing, boolean slideStarting,
                                              boolean slideChainActive) {
        return !slideDoing && !slideStarting && !slideChainActive;
    }

    /**
     * A slide can start when the FastRun dash counter is ready, or — after a previous slide —
     * while the player is still sprinting (the chain window).
     */
    public static boolean slideReady(boolean dashReady, boolean chainActive, boolean sprinting) {
        return dashReady || (chainActive && sprinting);
    }

    /**
     * When ParCool is crawling, TaCZ must never drive the same pose. When both mods share the
     * crawl key, ParCool owns the key even before its action has started.
     */
    public static boolean taczShouldTakeOver(boolean parcoolCrawling, boolean sameKey,
                                             boolean parcoolCrawlAllowed, boolean compatibilityEnabled) {
        if (!compatibilityEnabled) return false;
        if (parcoolCrawling) return true;
        return sameKey && parcoolCrawlAllowed;
    }
}
