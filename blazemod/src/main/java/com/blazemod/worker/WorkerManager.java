package com.blazemod.worker;

import com.blazemod.item.BlazeItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.BlockPos;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntitySpawnReason;
import net.minecraft.world.entity.EntityTypes;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Enemy;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;
import net.minecraft.world.phys.AABB;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class WorkerManager {
	public enum Task {
		IDLE("Idle", Items.AIR, 0),
		CHOP_WOOD("Chop Wood", Items.IRON_INGOT, 4),
		MINE_ORES("Mine Ores", Items.EMERALD, 6),
		GUARD("Guard & Follow", Items.DIAMOND, 2);

		public final String label;
		public final Item costItem;
		public final int costAmount;

		Task(String label, Item costItem, int costAmount) {
			this.label = label;
			this.costItem = costItem;
			this.costAmount = costAmount;
		}
	}

	public static class WorkerState {
		public final UUID ownerId;
		public Task task = Task.IDLE;
		public boolean paid = true;
		public boolean angry = false;
		public int unpaidTicks = 0;
		public int actionCooldown = 0;
		public BlockPos targetBlock = null;

		public WorkerState(UUID ownerId) {
			this.ownerId = ownerId;
		}
	}

	private static final Map<UUID, WorkerState> WORKERS = new HashMap<>();

	private WorkerManager() {}

	public static boolean isWorker(Entity entity) {
		return WORKERS.containsKey(entity.getUUID());
	}

	public static WorkerState getState(UUID entityId) {
		return WORKERS.get(entityId);
	}

	public static void spawnWorker(ServerPlayer owner, ServerLevel level, BlockPos pos, InteractionHand hand) {
		ItemStack held = owner.getItemInHand(hand);
		if (!BlazeItems.ID_WORKER_CONTRACT.equals(BlazeItems.getCustomId(held))) return;

		if (!owner.isCreative()) {
			held.shrink(1);
		}

		Villager worker = EntityTypes.VILLAGER.create(level, EntitySpawnReason.SPAWN_ITEM_USE);
		if (worker == null) return;

		worker.snapTo(pos.getX() + 0.5, pos.getY() + 1.0, pos.getZ() + 0.5, owner.getYRot(), 0.0f);
		worker.setCustomName(Component.literal("Worker [Idle]").withStyle(ChatFormatting.AQUA));
		worker.setCustomNameVisible(true);
		worker.setPersistenceRequired();
		worker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.IRON_AXE));

		CompoundTag tag = new CompoundTag();
		tag.putBoolean("blazemod_worker", true);
		worker.set(DataComponents.CUSTOM_DATA, CustomData.of(tag));

		level.addFreshEntity(worker);
		WORKERS.put(worker.getUUID(), new WorkerState(owner.getUUID()));
		owner.sendSystemMessage(Component.literal("Worker summoned! Right-click him to give a task (and pay him!).")
				.withStyle(ChatFormatting.GREEN));
	}

	public static void assignTask(Villager worker, ServerPlayer owner, Task task) {
		WorkerState state = WORKERS.computeIfAbsent(worker.getUUID(), id -> new WorkerState(owner.getUUID()));
		if (state.angry) {
			owner.sendSystemMessage(Component.literal("This worker is rebelling because you didn't pay him!").withStyle(ChatFormatting.RED));
			return;
		}
		state.task = task;
		state.paid = (task == Task.IDLE);
		state.unpaidTicks = 0;
		state.targetBlock = null;

		Item tool = switch (task) {
			case CHOP_WOOD -> Items.IRON_AXE;
			case MINE_ORES -> Items.DIAMOND_PICKAXE;
			case GUARD -> Items.DIAMOND_SWORD;
			case IDLE -> Items.STICK;
		};
		worker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(tool));
		updateName(worker, state);

		if (task != Task.IDLE) {
			owner.sendSystemMessage(Component.literal("Task assigned: " + task.label + ". Pay him " + task.costAmount + "x "
					+ task.costItem.getName().getString() + " within 30s or he will rebel!")
					.withStyle(ChatFormatting.YELLOW));
		}
	}

	public static boolean payWorker(Villager worker, ServerPlayer player) {
		WorkerState state = WORKERS.get(worker.getUUID());
		if (state == null || state.task == Task.IDLE || state.paid) return false;

		Item costItem = state.task.costItem;
		int needed = state.task.costAmount;

		int have = 0;
		var inv = player.getInventory();
		for (int i = 0; i < inv.getContainerSize(); i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && s.is(costItem)) {
				have += s.getCount();
			}
		}

		if (have < needed) {
			player.sendSystemMessage(Component.literal("You need " + needed + "x " + costItem.getName().getString() + " to pay him!")
					.withStyle(ChatFormatting.RED));
			return false;
		}

		int rem = needed;
		for (int i = 0; i < inv.getContainerSize() && rem > 0; i++) {
			ItemStack s = inv.getItem(i);
			if (!s.isEmpty() && s.is(costItem)) {
				int take = Math.min(rem, s.getCount());
				s.shrink(take);
				if (s.isEmpty()) inv.setItem(i, ItemStack.EMPTY);
				rem -= take;
			}
		}

		state.paid = true;
		state.angry = false;
		state.unpaidTicks = 0;
		updateName(worker, state);
		player.level().playSound(null, worker.blockPosition(), SoundEvents.VILLAGER_YES, SoundSource.NEUTRAL, 1.0f, 1.0f);
		player.sendSystemMessage(Component.literal("Worker paid! He's getting to work.").withStyle(ChatFormatting.GREEN));
		return true;
	}

	public static void triggerRebellion(Villager worker, ServerPlayer owner) {
		WorkerState state = WORKERS.get(worker.getUUID());
		if (state == null) return;
		state.angry = true;
		state.paid = false;
		worker.setItemSlot(EquipmentSlot.MAINHAND, new ItemStack(Items.FLINT_AND_STEEL));
		updateName(worker, state);
		if (owner != null) {
			owner.level().playSound(null, worker.blockPosition(), SoundEvents.VILLAGER_NO, SoundSource.HOSTILE, 1.2f, 0.7f);
			owner.sendSystemMessage(Component.literal("Your Worker wasn't paid! He's fighting back and burning everything nearby!")
					.withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		}
	}

	private static void updateName(Villager worker, WorkerState state) {
		if (state.angry) {
			worker.setCustomName(Component.literal("Worker [UNPAID - REBELLING!]").withStyle(ChatFormatting.DARK_RED, ChatFormatting.BOLD));
		} else if (!state.paid) {
			worker.setCustomName(Component.literal("Worker [" + state.task.label + " - PAY DUE]").withStyle(ChatFormatting.RED));
		} else {
			worker.setCustomName(Component.literal("Worker [" + state.task.label + "]").withStyle(ChatFormatting.GREEN));
		}
	}

	public static void tickWorkers(ServerLevel level) {
		var iterator = WORKERS.entrySet().iterator();
		while (iterator.hasNext()) {
			var entry = iterator.next();
			Entity e = level.getEntity(entry.getKey());
			if (!(e instanceof Villager worker) || !worker.isAlive()) {
				if (e == null && level.getServer() != null) {
					continue; // may be in another dimension
				}
				iterator.remove();
				continue;
			}

			WorkerState state = entry.getValue();
			ServerPlayer owner = level.getServer() != null ? level.getServer().getPlayerList().getPlayer(state.ownerId) : null;

			if (state.actionCooldown > 0) state.actionCooldown--;

			// Payment timer check (30 seconds = 600 ticks)
			if (!state.paid && !state.angry && state.task != Task.IDLE) {
				state.unpaidTicks++;
				if (state.unpaidTicks >= 600) {
					triggerRebellion(worker, owner);
				}
			}

			if (state.angry) {
				tickRebellion(worker, level, owner, state);
			} else if (state.paid && state.task != Task.IDLE) {
				tickWork(worker, level, owner, state);
			}
		}
	}

	private static void tickRebellion(Villager worker, ServerLevel level, ServerPlayer owner, WorkerState state) {
		if (owner != null && owner.isAlive()) {
			worker.getNavigation().moveTo(owner, 1.35);
			if (worker.distanceTo(owner) <= 2.6 && state.actionCooldown == 0) {
				owner.hurtServer(level, level.damageSources().mobAttack(worker), 5.0f);
				owner.igniteForSeconds(4);
				state.actionCooldown = 20;
			}
		}

		// Burn nearby trees, leaves, and ground around the worker & owner
		if (level.getGameTime() % 15 == 0) {
			BlockPos center = worker.blockPosition();
			for (int i = 0; i < 6; i++) {
				int dx = level.random.nextIntBetweenInclusive(-5, 5);
				int dy = level.random.nextIntBetweenInclusive(-2, 4);
				int dz = level.random.nextIntBetweenInclusive(-5, 5);
				BlockPos target = center.offset(dx, dy, dz);
				BlockState st = level.getBlockState(target);
				if (st.isAir() && !level.getBlockState(target.below()).isAir()) {
					level.setBlockAndUpdate(target, Blocks.FIRE.defaultBlockState());
				} else if ((st.is(BlockTags.LOGS) || st.is(BlockTags.LEAVES)) && level.getBlockState(target.above()).isAir()) {
					level.setBlockAndUpdate(target.above(), Blocks.FIRE.defaultBlockState());
				}
			}
		}
	}

	private static void tickWork(Villager worker, ServerLevel level, ServerPlayer owner, WorkerState state) {
		if (state.task == Task.GUARD) {
			if (owner != null && owner.isAlive() && worker.distanceTo(owner) > 4.0) {
				worker.getNavigation().moveTo(owner, 1.15);
			}
			if (state.actionCooldown == 0) {
				AABB box = worker.getBoundingBox().inflate(10.0);
				List<LivingEntity> hostiles = level.getEntitiesOfClass(LivingEntity.class, box, mob -> mob instanceof Enemy);
				if (!hostiles.isEmpty()) {
					LivingEntity target = hostiles.get(0);
					worker.getNavigation().moveTo(target, 1.25);
					if (worker.distanceTo(target) <= 2.8) {
						target.hurtServer(level, level.damageSources().mobAttack(worker), 7.0f);
						state.actionCooldown = 18;
					}
				}
			}
			return;
		}

		// CHOP_WOOD or MINE_ORES
		if (state.targetBlock == null || !isValidTarget(level.getBlockState(state.targetBlock), state.task)) {
			state.targetBlock = findNearestTarget(level, worker.blockPosition(), state.task, 18);
		}

		if (state.targetBlock != null) {
			double distSq = worker.blockPosition().distSqr(state.targetBlock);
			if (distSq > 9.0) {
				worker.getNavigation().moveTo(state.targetBlock.getX() + 0.5, state.targetBlock.getY(), state.targetBlock.getZ() + 0.5, 1.1);
			} else if (state.actionCooldown == 0) {
				level.destroyBlock(state.targetBlock, true, worker);
				state.targetBlock = null;
				state.actionCooldown = 15;
			}
		} else if (owner != null && owner.isAlive() && worker.distanceTo(owner) > 5.0) {
			worker.getNavigation().moveTo(owner, 1.05);
		}
	}

	private static boolean isValidTarget(BlockState state, Task task) {
		if (task == Task.CHOP_WOOD) {
			return state.is(BlockTags.LOGS);
		}
		if (task == Task.MINE_ORES) {
			return state.is(Blocks.COAL_ORE) || state.is(Blocks.DEEPSLATE_COAL_ORE)
					|| state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)
					|| state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE)
					|| state.is(Blocks.DIAMOND_ORE) || state.is(Blocks.DEEPSLATE_DIAMOND_ORE)
					|| state.is(Blocks.EMERALD_ORE) || state.is(Blocks.STONE);
		}
		return false;
	}

	private static BlockPos findNearestTarget(ServerLevel level, BlockPos origin, Task task, int radius) {
		BlockPos best = null;
		double bestDist = Double.MAX_VALUE;
		for (int dx = -radius; dx <= radius; dx += 1) {
			for (int dy = -4; dy <= 10; dy++) {
				for (int dz = -radius; dz <= radius; dz += 1) {
					BlockPos pos = origin.offset(dx, dy, dz);
					if (isValidTarget(level.getBlockState(pos), task)) {
						double d = origin.distSqr(pos);
						if (d < bestDist) {
							bestDist = d;
							best = pos;
						}
					}
				}
			}
		}
		return best;
	}
}
