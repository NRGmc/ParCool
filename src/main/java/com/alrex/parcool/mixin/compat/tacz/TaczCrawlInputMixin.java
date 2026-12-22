package com.alrex.parcool.mixin.compat.tacz;

import com.alrex.parcool.client.input.KeyBindings;
import com.alrex.parcool.common.action.CrawlDecision;
import com.alrex.parcool.common.action.impl.Crawl;
import com.alrex.parcool.common.capability.Parkourability;
import com.alrex.parcool.extern.tacz.TaczCompat;
import net.minecraft.client.KeyMapping;
import net.minecraft.client.Minecraft;
import net.minecraft.world.entity.player.Player;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

/**
 * When TaCZ's crawl key is the same key as ParCool's crawl key, ParCool becomes the single owner
 * of the crawl state. Otherwise TaCZ's hold-to-crawl handler re-enables its forced swimming pose
 * every tick while ParCool is already crawling, which causes the standing/crawling flicker.
 */
@Mixin(targets = "com.tacz.guns.client.input.CrawlKey", remap = false)
public abstract class TaczCrawlInputMixin {
    @Shadow
    @Final
    public static KeyMapping CRAWL_KEY;

    @Inject(method = "onCrawlInput", at = @At("HEAD"), cancellable = true, remap = false, require = 0)
    private static void parcool$takeOverSharedCrawlKey(boolean isPress, CallbackInfoReturnable<Boolean> cir) {
        if (!TaczCompat.isEnabled()) return;
        Player player = Minecraft.getInstance().player;
        if (player == null) return;
        Parkourability parkourability = Parkourability.get(player);
        if (parkourability == null) return;

        KeyMapping parcoolCrawlKey = KeyBindings.getKeyCrawl();
        boolean sameKey = parcoolCrawlKey.getKey().equals(CRAWL_KEY.getKey())
                && parcoolCrawlKey.getKeyModifier() == CRAWL_KEY.getKeyModifier();
        if (!CrawlDecision.taczShouldTakeOver(
                parkourability.get(Crawl.class).isDoing(),
                sameKey,
                parkourability.getActionInfo().can(Crawl.class),
                true
        )) return;

        cir.setReturnValue(false);
    }
}
