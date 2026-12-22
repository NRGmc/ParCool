package com.alrex.parcool.extern.tacz;

import com.alrex.parcool.ParCool;
import com.alrex.parcool.config.ParCoolConfig;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.fml.ModList;

import java.lang.reflect.Method;

/**
 * Optional, reflection based bridge to TaCZ.
 *
 * <p>TaCZ implements crawling with {@code Player#setForcedPose(Pose.SWIMMING)}. ParCool drives
 * crawling with its own action and pose updates, so when both mods are installed and share the
 * same crawl key they continuously overwrite each other's state (the player cannot stand up or
 * flickers between standing and crawling). ParCool takes over the shared key and asks TaCZ to
 * drop its crawl state; the client side key input is additionally suppressed by
 * {@code TaczCrawlInputMixin}.
 */
public final class TaczCompat {
    private static final String GUN_OPERATOR_CLASS = "com.tacz.guns.api.entity.IGunOperator";
    private static Method crawlMethod = null;
    private static boolean unavailable = false;

    private TaczCompat() {
    }

    public static boolean isLoaded() {
        ModList modList = ModList.get();
        return modList != null && modList.isLoaded("tacz");
    }

    public static boolean isEnabled() {
        if (!isLoaded()) return false;
        try {
            return ParCoolConfig.Client.Booleans.EnableTaczCrawlCompatibility.get();
        } catch (IllegalStateException ignored) {
            // Config not loaded yet (early class loading): keep the safe default.
            return true;
        }
    }

    /**
     * Stops TaCZ's crawl state for the given player, if TaCZ is installed and the compatibility
     * option is enabled. Safe to call when TaCZ is absent.
     */
    public static void stopCrawl(Player player) {
        if (player == null || unavailable || !isEnabled()) return;
        try {
            if (crawlMethod == null) {
                Class<?> operator = Class.forName(GUN_OPERATOR_CLASS);
                if (!operator.isInstance(player)) return;
                crawlMethod = operator.getMethod("crawl", boolean.class);
            }
            crawlMethod.invoke(player, false);
        } catch (Throwable throwable) {
            unavailable = true;
            ParCool.LOGGER.warn("Failed to stop TaCZ crawl through its API; TaCZ crawl may still conflict with ParCool", throwable);
        }
    }
}
