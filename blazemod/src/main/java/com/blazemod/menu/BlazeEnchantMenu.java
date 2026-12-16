package com.blazemod.menu;

import com.blazemod.item.BlazeItems;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

public final class BlazeEnchantMenu {
	private BlazeEnchantMenu() {}

	public static void open(ServerPlayer player, InteractionHand hand) {
		ItemStack held = player.getItemInHand(hand);
		if (!BlazeItems.isBlazeTool(held)) {
			player.sendSystemMessage(Component.literal("Hold a Blaze Tool to apply Blaze Enchantments!").withStyle(ChatFormatting.RED));
			return;
		}

		player.openMenu(new SimpleMenuProvider(
				(containerId, playerInventory, p) -> {
					SimpleContainer container = new SimpleContainer(27);
					ServerGuiMenu menu = ServerGuiMenu.threeRows(containerId, playerInventory, container);
					populate(menu, player, hand);
					return menu;
				},
				Component.literal("Blaze Enchanting Table")
		));
	}

	private static void populate(ServerGuiMenu menu, ServerPlayer player, InteractionHand hand) {
		ItemStack filler = new ItemStack(Items.GLASS_PANE);
		filler.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
		for (int i = 0; i < 27; i++) {
			menu.setButton(i, filler.copy(), null);
		}

		addEnchantButton(menu, player, hand, 10, Items.BLAZE_POWDER, BlazeItems.ENCH_INFERNO_STRIKE, "Inferno Strike", 3,
				"Bonus fire damage & longer burn on hit");
		addEnchantButton(menu, player, hand, 11, Items.MAGMA_CREAM, BlazeItems.ENCH_MAGMA_SMELT, "Magma Smelt", 1,
				"Auto-smelts mined ores & logs into Charcoal");
		addEnchantButton(menu, player, hand, 13, Items.FIRE_CHARGE, BlazeItems.ENCH_BLAZE_DASH, "Blaze Dash", 2,
				"Right-click Blaze Spear to dash forward in flames");
		addEnchantButton(menu, player, hand, 15, Items.BLAZE_ROD, BlazeItems.ENCH_EMBER_CHAIN, "Ember Chain", 2,
				"Chains fire sparks to nearby hostile mobs");
		addEnchantButton(menu, player, hand, 16, Items.MAGMA_BLOCK, BlazeItems.ENCH_CINDER_REACH, "Cinder Reach", 3,
				"Increases mining speed & fiery reach");
	}

	private static void addEnchantButton(ServerGuiMenu menu, ServerPlayer player, InteractionHand hand, int slot,
			Item iconItem, String enchantId, String displayName, int maxLevel, String desc) {
		ItemStack held = player.getItemInHand(hand);
		int current = BlazeItems.getEnchantLevel(held, enchantId);
		int costLevels = (current + 1) * 3;

		ItemStack icon = new ItemStack(iconItem);
		icon.set(DataComponents.CUSTOM_NAME,
				Component.literal(displayName + " (" + current + "/" + maxLevel + ")")
						.withStyle(s -> s.withColor(ChatFormatting.GOLD).withBold(true).withItalic(false)));
		icon.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal(desc).withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)),
				current >= maxLevel
						? Component.literal("MAX LEVEL").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true).withItalic(false))
						: Component.literal("Click to upgrade (" + costLevels + " XP Levels)").withStyle(s -> s.withColor(ChatFormatting.YELLOW).withItalic(false))
		)));

		menu.setButton(slot, icon, (clicker, clickType) -> {
			ItemStack tool = clicker.getItemInHand(hand);
			if (!BlazeItems.isBlazeTool(tool)) {
				clicker.closeContainer();
				return;
			}
			int lvl = BlazeItems.getEnchantLevel(tool, enchantId);
			if (lvl >= maxLevel) {
				clicker.sendSystemMessage(Component.literal(displayName + " is already max level!").withStyle(ChatFormatting.YELLOW));
				return;
			}
			int xpCost = (lvl + 1) * 3;
			if (!clicker.isCreative() && clicker.experienceLevel < xpCost) {
				clicker.sendSystemMessage(Component.literal("You need " + xpCost + " XP levels!").withStyle(ChatFormatting.RED));
				return;
			}
			if (!clicker.isCreative()) {
				clicker.giveExperienceLevels(-xpCost);
			}
			BlazeItems.setEnchantLevel(tool, enchantId, lvl + 1);
			clicker.level().playSound(null, clicker.blockPosition(), SoundEvents.ENCHANTMENT_TABLE_USE, SoundSource.PLAYERS, 1.0f, 1.1f);
			clicker.sendSystemMessage(Component.literal("Applied " + displayName + " " + (lvl + 1) + "!").withStyle(ChatFormatting.GREEN));
			populate(menu, clicker, hand);
		});
	}
}
