package com.blazemod.menu;

import com.blazemod.feature.FlagManager;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.sounds.SoundSource;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.InteractionHand;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.io.File;
import java.util.List;

public final class FlagLoomMenu {
	private FlagLoomMenu() {}

	public static void open(ServerPlayer player, InteractionHand hand) {
		List<File> flags = FlagManager.listFlagFiles();

		player.openMenu(new SimpleMenuProvider(
				(containerId, playerInventory, p) -> {
					SimpleContainer container = new SimpleContainer(27);
					ServerGuiMenu menu = ServerGuiMenu.threeRows(containerId, playerInventory, container);

					ItemStack filler = new ItemStack(Items.GLASS_PANE);
					filler.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
					for (int i = 0; i < 27; i++) {
						menu.setButton(i, filler.copy(), null);
					}

					if (flags.isEmpty()) {
						ItemStack empty = new ItemStack(Items.BARRIER);
						empty.set(DataComponents.CUSTOM_NAME,
								Component.literal("No .png flags found!").withStyle(s -> s.withColor(ChatFormatting.RED).withItalic(false)));
						empty.set(DataComponents.LORE, new ItemLore(List.of(
								Component.literal("Put .png files in config/blazemod/flags/").withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false))
						)));
						menu.setButton(13, empty, null);
						return menu;
					}

					int slot = 0;
					for (File flagFile : flags) {
						if (slot >= 27) break;
						ItemStack icon = new ItemStack(Items.WHITE_BANNER);
						icon.set(DataComponents.CUSTOM_NAME,
								Component.literal(flagFile.getName())
										.withStyle(s -> s.withColor(ChatFormatting.AQUA).withBold(true).withItalic(false)));
						icon.set(DataComponents.LORE, new ItemLore(List.of(
								Component.literal("Click to apply this .png flag to your Banner!")
										.withStyle(s -> s.withColor(ChatFormatting.YELLOW).withItalic(false))
						)));

						menu.setButton(slot, icon, (clicker, clickType) -> {
							ItemStack held = clicker.getItemInHand(hand);
							if (!held.is(ItemTags.BANNERS)) {
								clicker.closeContainer();
								clicker.sendSystemMessage(Component.literal("Hold a Banner in your hand!").withStyle(ChatFormatting.RED));
								return;
							}
							MinecraftServer server = clicker.level().getServer();
							if (server != null && FlagManager.applyPngToBanner(server, held, flagFile)) {
								clicker.level().playSound(null, clicker.blockPosition(), SoundEvents.UI_LOOM_TAKE_RESULT, SoundSource.BLOCKS, 1.0f, 1.0f);
								clicker.sendSystemMessage(Component.literal("Applied PNG flag: " + flagFile.getName()).withStyle(ChatFormatting.GREEN));
							} else {
								clicker.sendSystemMessage(Component.literal("Failed to load " + flagFile.getName()).withStyle(ChatFormatting.RED));
							}
							clicker.closeContainer();
						});
						slot++;
					}

					return menu;
				},
				Component.literal("Loom - Custom PNG Flags")
		));
	}
}
