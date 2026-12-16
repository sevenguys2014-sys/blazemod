package com.blazemod.item;

import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.network.chat.Component;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.component.CustomData;
import net.minecraft.world.item.component.ItemLore;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public final class BlazeItems {
	public static final String TAG_ITEM_ID = "blazemod_item";
	public static final String TAG_ENCHANTS = "blazemod_enchants";

	public static final String ID_BLAZE_SPEAR = "blaze_spear";
	public static final String ID_BLAZE_SWORD = "blaze_sword";
	public static final String ID_BLAZE_PICKAXE = "blaze_pickaxe";
	public static final String ID_BLAZE_AXE = "blaze_axe";
	public static final String ID_BLAZE_SHOVEL = "blaze_shovel";
	public static final String ID_BLAZE_HOE = "blaze_hoe";
	public static final String ID_WORKER_CONTRACT = "worker_contract";

	public static final String ENCH_INFERNO_STRIKE = "inferno_strike";
	public static final String ENCH_MAGMA_SMELT = "magma_smelt";
	public static final String ENCH_BLAZE_DASH = "blaze_dash";
	public static final String ENCH_EMBER_CHAIN = "ember_chain";
	public static final String ENCH_CINDER_REACH = "cinder_reach";

	public static final Map<String, String> ENCHANT_NAMES = new LinkedHashMap<>();
	static {
		ENCHANT_NAMES.put(ENCH_INFERNO_STRIKE, "Inferno Strike");
		ENCHANT_NAMES.put(ENCH_MAGMA_SMELT, "Magma Smelt");
		ENCHANT_NAMES.put(ENCH_BLAZE_DASH, "Blaze Dash");
		ENCHANT_NAMES.put(ENCH_EMBER_CHAIN, "Ember Chain");
		ENCHANT_NAMES.put(ENCH_CINDER_REACH, "Cinder Reach");
	}

	private BlazeItems() {}

	public static String getCustomId(ItemStack stack) {
		if (stack.isEmpty()) return "";
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return "";
		return data.copyTag().getString(TAG_ITEM_ID).orElse("");
	}

	public static boolean isBlazeTool(ItemStack stack) {
		String id = getCustomId(stack);
		return id.equals(ID_BLAZE_SPEAR)
				|| id.equals(ID_BLAZE_SWORD)
				|| id.equals(ID_BLAZE_PICKAXE)
				|| id.equals(ID_BLAZE_AXE)
				|| id.equals(ID_BLAZE_SHOVEL)
				|| id.equals(ID_BLAZE_HOE);
	}

	public static int getEnchantLevel(ItemStack stack, String enchantId) {
		if (stack.isEmpty()) return 0;
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		if (data == null) return 0;
		CompoundTag root = data.copyTag();
		CompoundTag enchants = root.getCompound(TAG_ENCHANTS).orElse(null);
		if (enchants == null) return 0;
		return enchants.getInt(enchantId).orElse(0);
	}

	public static void setEnchantLevel(ItemStack stack, String enchantId, int level) {
		CustomData data = stack.get(DataComponents.CUSTOM_DATA);
		CompoundTag root = data != null ? data.copyTag() : new CompoundTag();
		CompoundTag enchants = root.getCompound(TAG_ENCHANTS).orElse(new CompoundTag());
		if (level <= 0) {
			enchants.remove(enchantId);
		} else {
			enchants.putInt(enchantId, level);
		}
		root.put(TAG_ENCHANTS, enchants);
		stack.set(DataComponents.CUSTOM_DATA, CustomData.of(root));
		refreshLore(stack, enchants);
	}

	private static void refreshLore(ItemStack stack, CompoundTag enchants) {
		List<Component> lines = new ArrayList<>();
		for (Map.Entry<String, String> entry : ENCHANT_NAMES.entrySet()) {
			int lvl = enchants.getInt(entry.getKey()).orElse(0);
			if (lvl > 0) {
				lines.add(Component.literal(entry.getValue() + " " + toRoman(lvl))
						.withStyle(s -> s.withColor(ChatFormatting.GOLD).withItalic(false)));
			}
		}
		if (ID_BLAZE_SPEAR.equals(getCustomId(stack))) {
			lines.add(Component.literal("Forged purely from Blaze Rods").withStyle(s -> s.withColor(ChatFormatting.YELLOW).withItalic(false)));
			lines.add(Component.literal("Right-click: Fireball / Blaze Dash").withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)));
		} else {
			lines.add(Component.literal("Blaze Tool (Shift-click Enchanting Table for Blaze Enchants)")
					.withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false)));
		}
		stack.set(DataComponents.LORE, new ItemLore(lines));
	}

	private static String toRoman(int n) {
		return switch (n) {
			case 1 -> "I";
			case 2 -> "II";
			case 3 -> "III";
			default -> String.valueOf(n);
		};
	}
}
