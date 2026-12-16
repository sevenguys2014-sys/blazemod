package com.blazemod.feature;

import com.blazemod.item.BlazeItems;
import net.minecraft.network.protocol.game.ClientboundSetEntityMotionPacket;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.projectile.hurtingprojectile.SmallFireball;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.phys.AABB;
import net.minecraft.world.phys.Vec3;

import java.util.List;

public final class BlazeCombatHandler {
	private BlazeCombatHandler() {}

	public static InteractionResult onAttackEntity(ServerPlayer player, ServerLevel level, InteractionHand hand, Entity target) {
		ItemStack weapon = player.getItemInHand(hand);
		if (!BlazeItems.isBlazeTool(weapon)) {
			return InteractionResult.PASS;
		}

		String id = BlazeItems.getCustomId(weapon);
		int infernoLvl = BlazeItems.getEnchantLevel(weapon, BlazeItems.ENCH_INFERNO_STRIKE);
		int emberLvl = BlazeItems.getEnchantLevel(weapon, BlazeItems.ENCH_EMBER_CHAIN);
		int reachLvl = BlazeItems.getEnchantLevel(weapon, BlazeItems.ENCH_CINDER_REACH);

		// All Blaze tools ignite targets; Inferno Strike extends burn & deals bonus damage
		int fireSeconds = 4 + infernoLvl * 3;
		target.igniteForSeconds(fireSeconds);

		if (target instanceof LivingEntity living) {
			float bonusDamage = (BlazeItems.ID_BLAZE_SPEAR.equals(id) ? 4.0f : 1.5f) + infernoLvl * 2.5f + reachLvl * 0.5f;
			living.hurtServer(level, level.damageSources().onFire(), bonusDamage);

			// Ember Chain: chain fire damage to nearby hostile mobs
			if (emberLvl > 0) {
				double radius = 3.5 + emberLvl * 1.5;
				AABB box = living.getBoundingBox().inflate(radius);
				List<LivingEntity> nearby = level.getEntitiesOfClass(LivingEntity.class, box,
						e -> e != living && e != player && e instanceof Enemy);
				int chained = 0;
				for (LivingEntity mob : nearby) {
					if (chained >= 2 + emberLvl) break;
					mob.igniteForSeconds(3 + emberLvl * 2);
					mob.hurtServer(level, level.damageSources().onFire(), 2.5f * emberLvl);
					chained++;
				}
			}
		}

		return InteractionResult.PASS;
	}

	public static InteractionResult onUseBlazeSpear(ServerPlayer player, ServerLevel level, InteractionHand hand) {
		ItemStack stack = player.getItemInHand(hand);
		if (!BlazeItems.ID_BLAZE_SPEAR.equals(BlazeItems.getCustomId(stack))) {
			return InteractionResult.PASS;
		}

		if (player.getCooldowns().isOnCooldown(stack)) {
			return InteractionResult.FAIL;
		}

		int dashLvl = BlazeItems.getEnchantLevel(stack, BlazeItems.ENCH_BLAZE_DASH);
		Vec3 look = player.getLookAngle();

		if (dashLvl > 0) {
			// Blaze Dash: propel player forward in flames & ignite enemies along the path
			double power = 1.2 + dashLvl * 0.4;
			player.setDeltaMovement(look.x * power, Math.max(0.25, look.y * power + 0.2), look.z * power);
			player.connection.send(new ClientboundSetEntityMotionPacket(player));
			level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0f, 1.3f);

			AABB dashBox = player.getBoundingBox().inflate(3.5);
			for (LivingEntity mob : level.getEntitiesOfClass(LivingEntity.class, dashBox, e -> e != player)) {
				mob.igniteForSeconds(4 + dashLvl * 2);
				mob.hurtServer(level, level.damageSources().playerAttack(player), 4.0f * dashLvl);
			}
			player.getCooldowns().addCooldown(stack, 25);
		} else {
			// Launch a Blaze Fireball
			Vec3 eye = player.getEyePosition();
			SmallFireball fireball = new SmallFireball(level, player, look.scale(1.5));
			fireball.setPos(eye.x + look.x * 1.1, eye.y + look.y * 1.1, eye.z + look.z * 1.1);
			level.addFreshEntity(fireball);
			level.playSound(null, player.blockPosition(), SoundEvents.BLAZE_SHOOT, SoundSource.PLAYERS, 1.0f, 1.0f);
			player.getCooldowns().addCooldown(stack, 20);
		}

		return InteractionResult.SUCCESS;
	}
}
