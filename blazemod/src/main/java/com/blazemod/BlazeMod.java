package com.blazemod;

import com.blazemod.feature.BlazeCombatHandler;
import com.blazemod.feature.FlagManager;
import com.blazemod.feature.TreeVeinminer;
import com.blazemod.item.BlazeItems;
import com.blazemod.menu.BlazeEnchantMenu;
import com.blazemod.menu.FlagLoomMenu;
import com.blazemod.worker.WorkerManager;
import com.blazemod.worker.WorkerMenu;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.command.v2.CommandRegistrationCallback;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.fabricmc.fabric.api.event.player.AttackEntityCallback;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.event.player.UseBlockCallback;
import net.fabricmc.fabric.api.event.player.UseEntityCallback;
import net.fabricmc.fabric.api.event.player.UseItemCallback;
import net.minecraft.ChatFormatting;
import net.minecraft.commands.Commands;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.block.Blocks;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.File;
import java.util.List;

public class BlazeMod implements ModInitializer {
	public static final String MOD_ID = "blazemod";
	public static final Logger LOGGER = LoggerFactory.getLogger(MOD_ID);

	@Override
	public void onInitialize() {
		LOGGER.info("Initializing Blaze & Workers Mod (Minecraft 26.3)");
		FlagManager.init();

		// Tree Veinminer + Magma Smelt
		PlayerBlockBreakEvents.AFTER.register((world, player, pos, state, blockEntity) -> {
			if (world instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
				TreeVeinminer.onBlockBroken(serverLevel, serverPlayer, pos, state);
			}
		});

		// Blaze Tools Combat & Enchants
		AttackEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (world instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
				return BlazeCombatHandler.onAttackEntity(serverPlayer, serverLevel, hand, entity);
			}
			return InteractionResult.PASS;
		});

		// Blaze Spear Right-Click Ability
		UseItemCallback.EVENT.register((player, world, hand) -> {
			if (world instanceof ServerLevel serverLevel && player instanceof ServerPlayer serverPlayer) {
				return BlazeCombatHandler.onUseBlazeSpear(serverPlayer, serverLevel, hand);
			}
			return InteractionResult.PASS;
		});

		// Loom PNG Flag GUI, Enchanting Table Blaze Enchants GUI, & Worker Spawning
		UseBlockCallback.EVENT.register((player, world, hand, hitResult) -> {
			if (world.isClientSide() || !(player instanceof ServerPlayer serverPlayer)) {
				return InteractionResult.PASS;
			}
			ItemStack held = serverPlayer.getItemInHand(hand);
			var blockState = world.getBlockState(hitResult.getBlockPos());

			if (blockState.is(Blocks.LOOM) && held.is(ItemTags.BANNERS)) {
				FlagLoomMenu.open(serverPlayer, hand);
				return InteractionResult.SUCCESS;
			}

			if (blockState.is(Blocks.ENCHANTING_TABLE) && BlazeItems.isBlazeTool(held)) {
				BlazeEnchantMenu.open(serverPlayer, hand);
				return InteractionResult.SUCCESS;
			}

			if (BlazeItems.ID_WORKER_CONTRACT.equals(BlazeItems.getCustomId(held))) {
				WorkerManager.spawnWorker(serverPlayer, (ServerLevel) world, hitResult.getBlockPos(), hand);
				return InteractionResult.SUCCESS;
			}

			return InteractionResult.PASS;
		});

		// Right-click Worker to open Command & Payment GUI
		UseEntityCallback.EVENT.register((player, world, hand, entity, hitResult) -> {
			if (!world.isClientSide() && player instanceof ServerPlayer serverPlayer
					&& entity instanceof Villager villager && WorkerManager.isWorker(villager)) {
				WorkerMenu.open(serverPlayer, villager);
				return InteractionResult.SUCCESS;
			}
			return InteractionResult.PASS;
		});

		// Worker AI Tick
		ServerTickEvents.END_WORLD_TICK.register(WorkerManager::tickWorkers);

		// /flag and /blazeenchant commands
		CommandRegistrationCallback.EVENT.register((dispatcher, registryAccess, environment) -> {
			dispatcher.register(Commands.literal("flag")
					.then(Commands.literal("list").executes(ctx -> {
						List<File> files = FlagManager.listFlagFiles();
						ctx.getSource().sendSuccess(() -> Component.literal("PNG Flags (" + files.size() + "): "
								+ files.stream().map(File::getName).reduce((a, b) -> a + ", " + b).orElse("none"))
								.withStyle(ChatFormatting.AQUA), false);
						return 1;
					}))
					.then(Commands.literal("reload").executes(ctx -> {
						FlagManager.init();
						ctx.getSource().sendSuccess(() -> Component.literal("Reloaded PNG flags from config/blazemod/flags/")
								.withStyle(ChatFormatting.GREEN), false);
						return 1;
					})));

			dispatcher.register(Commands.literal("blazeenchant")
					.executes(ctx -> {
						ServerPlayer player = ctx.getSource().getPlayerOrException();
						BlazeEnchantMenu.open(player, player.getUsedItemHand());
						return 1;
					}));
		});
	}
}
