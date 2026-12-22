package com.alrex.parcool.common.action.impl;

import com.alrex.parcool.client.animation.impl.CrawlAnimator;
import com.alrex.parcool.client.input.KeyBindings;
import com.alrex.parcool.client.input.KeyRecorder;
import com.alrex.parcool.common.action.Action;
import com.alrex.parcool.common.action.CrawlDecision;
import com.alrex.parcool.common.action.StaminaConsumeTiming;
import com.alrex.parcool.common.capability.Animation;
import com.alrex.parcool.common.capability.IStamina;
import com.alrex.parcool.common.capability.Parkourability;
import com.alrex.parcool.config.ParCoolConfig;
import com.alrex.parcool.extern.tacz.TaczCompat;
import net.minecraft.world.entity.Pose;
import net.minecraft.world.entity.player.Player;
import net.minecraftforge.api.distmarker.Dist;
import net.minecraftforge.api.distmarker.OnlyIn;

import java.nio.ByteBuffer;

public class Crawl extends Action {
	public enum ControlType {
		PressKey, Toggle
	}

	public boolean toggleStatus = false;

	@OnlyIn(Dist.CLIENT)
	@Override
	public boolean canStart(Player player, Parkourability parkourability, IStamina stamina, ByteBuffer startInfo) {
		Pose forcedPose = player.getForcedPose();
		return player.isAlive()
				&& CrawlDecision.acceptsForcedPose(forcedPose != null, forcedPose == Pose.SWIMMING)
				&& ((ParCoolConfig.Client.CrawlControl.get() == ControlType.PressKey && KeyRecorder.keyCrawlState.isPressed())
				|| (ParCoolConfig.Client.CrawlControl.get() == ControlType.Toggle && toggleStatus))
				&& !parkourability.get(Roll.class).isDoing()
				&& !parkourability.get(Tap.class).isDoing()
				&& !parkourability.get(ClingToCliff.class).isDoing()
				&& !parkourability.get(Dive.class).isDoing()
				&& parkourability.get(Vault.class).getNotDoingTick() >= 8
				&& player.getVehicle() == null
				&& !player.isInWaterOrBubble()
				&& !player.isFallFlying()
				&& !player.onClimbable()
				&& (player.onGround() || ParCoolConfig.Client.Booleans.EnableCrawlInAir.get());
	}

	public void onClientTick(Player player, Parkourability parkourability, IStamina stamina) {
		if (player.isLocalPlayer()) {
			if (ParCoolConfig.Client.CrawlControl.get() == Crawl.ControlType.Toggle) {
				if (KeyRecorder.keyCrawlState.isPressed())
					toggleStatus = !toggleStatus;
			} else {
				toggleStatus = false;
			}
		}
	}

	private static boolean canStandUp(Player player) {
		return player.level().noCollision(
				player,
				player.getDimensions(Pose.STANDING).makeBoundingBox(player.position()).deflate(1.0E-7)
		);
	}

	@Override
	public boolean canContinue(Player player, Parkourability parkourability, IStamina stamina) {
		Pose forcedPose = player.getForcedPose();
		if (!CrawlDecision.acceptsForcedPose(forcedPose != null, forcedPose == Pose.SWIMMING)) return false;
		// A forced SWIMMING pose (for example from another mod's crawl implementation) must not make us
		// ignore the crawl key forever. Only a player that physically cannot stand may keep crawling
		// after the key has been released.
		boolean toggleMode = ParCoolConfig.Client.CrawlControl.get() == ControlType.Toggle;
		boolean keyDown = KeyBindings.getKeyCrawl().isDown();
		if (!CrawlDecision.inputAllowsContinue(canStandUp(player), keyDown, toggleMode, toggleStatus)) return false;
		return player.isAlive()
				&& !parkourability.get(Roll.class).isDoing()
				&& !parkourability.get(Tap.class).isDoing()
				&& !parkourability.get(ClingToCliff.class).isDoing()
				&& !parkourability.get(Dive.class).isDoing()
				&& parkourability.get(Vault.class).getNotDoingTick() >= 8
				&& player.getVehicle() == null
				&& !player.isInWaterOrBubble()
				&& !player.isFallFlying()
				&& !player.onClimbable()
				&& (player.onGround() || ParCoolConfig.Client.Booleans.EnableCrawlInAir.get());
	}

	@OnlyIn(Dist.CLIENT)
	@Override
	public void onStartInLocalClient(Player player, Parkourability parkourability, IStamina stamina, ByteBuffer startData) {
		// If another mod (TaCZ) already owns the crawl pose, take it over so that only one mod
		// drives the player's pose. Otherwise both mods keep clearing/setting the same state.
		TaczCompat.stopCrawl(player);
	}

	@Override
	public void onWorkingTickInClient(Player player, Parkourability parkourability, IStamina stamina) {
		Animation animation = Animation.get(player);
		if (animation != null && !animation.hasAnimator()) {
			animation.setAnimator(new CrawlAnimator());
		}
	}

	@Override
	public StaminaConsumeTiming getStaminaConsumeTiming() {
		return StaminaConsumeTiming.None;
	}

	@OnlyIn(Dist.CLIENT)
	@Override
	public void onWorkingTickInLocalClient(Player player, Parkourability parkourability, IStamina stamina) {
		// Sliding is allowed to keep sprinting; normal crawling still suppresses it.
		Slide slide = parkourability.get(Slide.class);
		if (CrawlDecision.shouldCancelSprint(
				slide.isDoing(),
				slide.canStartSliding(player, parkourability, stamina),
				slide.isChainActive(player)
		)) {
			player.setSprinting(false);
		}
	}

	@Override
	public void onWorkingTick(Player player, Parkourability parkourability, IStamina stamina) {
		player.setPose(Pose.SWIMMING);
	}
}
