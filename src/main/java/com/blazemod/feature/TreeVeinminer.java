package com.blazemod.feature;

import com.blazemod.item.BlazeItems;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.BlockTags;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.level.block.Block;
import net.minecraft.world.level.block.Blocks;
import net.minecraft.world.level.block.state.BlockState;

import java.util.ArrayDeque;
import java.util.HashSet;
import java.util.Queue;
import java.util.Set;

public final class TreeVeinminer {
	private static final int MAX_LOGS = 128;
	private static final Set<BlockPos> ACTIVE_VEINMINE = new HashSet<>();

	private TreeVeinminer() {}

	public static void onBlockBroken(ServerLevel level, ServerPlayer player, BlockPos pos, BlockState state) {
		if (ACTIVE_VEINMINE.contains(pos)) return;

		ItemStack tool = player.getMainHandItem();
		boolean hasMagmaSmelt = BlazeItems.getEnchantLevel(tool, BlazeItems.ENCH_MAGMA_SMELT) > 0;

		// Magma Smelt on single ore break
		if (hasMagmaSmelt && !state.is(BlockTags.LOGS)) {
			ItemStack smelted = getSmeltedDrop(state);
			if (!smelted.isEmpty()) {
				level.addFreshEntity(new ItemEntity(level, pos.getX() + 0.5, pos.getY() + 0.5, pos.getZ() + 0.5, smelted));
			}
		}

		// Tree Veinminer for every tree (any log block)
		if (!state.is(BlockTags.LOGS)) return;

		Queue<BlockPos> queue = new ArrayDeque<>();
		Set<BlockPos> visited = new HashSet<>();
		Set<BlockPos> logsToBreak = new HashSet<>();
		Set<BlockPos> leavesToBreak = new HashSet<>();

		queue.add(pos);
		visited.add(pos);

		while (!queue.isEmpty() && logsToBreak.size() < MAX_LOGS) {
			BlockPos current = queue.poll();
			for (int dx = -1; dx <= 1; dx++) {
				for (int dy = -1; dy <= 1; dy++) {
					for (int dz = -1; dz <= 1; dz++) {
						if (dx == 0 && dy == 0 && dz == 0) continue;
						BlockPos next = current.offset(dx, dy, dz);
						if (!visited.add(next)) continue;

						BlockState nextState = level.getBlockState(next);
						if (nextState.is(BlockTags.LOGS)) {
							logsToBreak.add(next);
							queue.add(next);
						} else if (nextState.is(BlockTags.LEAVES)) {
							leavesToBreak.add(next);
						}
					}
				}
			}
		}

		for (BlockPos logPos : logsToBreak) {
			ACTIVE_VEINMINE.add(logPos);
			try {
				BlockState logState = level.getBlockState(logPos);
				if (hasMagmaSmelt) {
					level.setBlock(logPos, Blocks.AIR.defaultBlockState(), Block.UPDATE_ALL);
					level.addFreshEntity(new ItemEntity(level, logPos.getX() + 0.5, logPos.getY() + 0.5, logPos.getZ() + 0.5, new ItemStack(Items.CHARCOAL)));
				} else {
					level.destroyBlock(logPos, !player.isCreative(), player);
				}
				if (!player.isCreative() && tool.isDamageableItem()) {
					tool.hurtAndBreak(1, player, EquipmentSlot.MAINHAND);
				}
			} finally {
				ACTIVE_VEINMINE.remove(logPos);
			}
		}

		for (BlockPos leafPos : leavesToBreak) {
			BlockState leafState = level.getBlockState(leafPos);
			if (leafState.is(BlockTags.LEAVES)) {
				level.destroyBlock(leafPos, !player.isCreative(), player);
			}
		}
	}

	private static ItemStack getSmeltedDrop(BlockState state) {
		if (state.is(Blocks.IRON_ORE) || state.is(Blocks.DEEPSLATE_IRON_ORE)) return new ItemStack(Items.IRON_INGOT);
		if (state.is(Blocks.GOLD_ORE) || state.is(Blocks.DEEPSLATE_GOLD_ORE) || state.is(Blocks.NETHER_GOLD_ORE)) return new ItemStack(Items.GOLD_INGOT);
		if (state.is(Blocks.COPPER_ORE) || state.is(Blocks.DEEPSLATE_COPPER_ORE)) return new ItemStack(Items.COPPER_INGOT, 2);
		if (state.is(Blocks.ANCIENT_DEBRIS)) return new ItemStack(Items.NETHERITE_SCRAP);
		return ItemStack.EMPTY;
	}
}
