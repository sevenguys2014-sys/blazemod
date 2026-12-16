package com.blazemod.worker;

import com.blazemod.menu.ServerGuiMenu;
import net.minecraft.ChatFormatting;
import net.minecraft.core.component.DataComponents;
import net.minecraft.network.chat.Component;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.SimpleMenuProvider;
import net.minecraft.world.entity.npc.villager.Villager;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.Items;
import net.minecraft.world.item.component.ItemLore;

import java.util.List;

public final class WorkerMenu {
	private WorkerMenu() {}

	public static void open(ServerPlayer player, Villager worker) {
		player.openMenu(new SimpleMenuProvider(
				(containerId, playerInventory, p) -> {
					SimpleContainer container = new SimpleContainer(27);
					ServerGuiMenu menu = ServerGuiMenu.threeRows(containerId, playerInventory, container);

					ItemStack filler = new ItemStack(Items.GLASS_PANE);
					filler.set(DataComponents.CUSTOM_NAME, Component.literal(" "));
					for (int i = 0; i < 27; i++) {
						menu.setButton(i, filler.copy(), null);
					}

					addTaskBtn(menu, 10, Items.IRON_AXE, WorkerManager.Task.CHOP_WOOD, worker);
					addTaskBtn(menu, 11, Items.DIAMOND_PICKAXE, WorkerManager.Task.MINE_ORES, worker);
					addTaskBtn(menu, 12, Items.DIAMOND_SWORD, WorkerManager.Task.GUARD, worker);

					// Pay button (Slot 14)
					ItemStack payBtn = new ItemStack(Items.EMERALD_BLOCK);
					payBtn.set(DataComponents.CUSTOM_NAME,
							Component.literal("Pay Worker").withStyle(s -> s.withColor(ChatFormatting.GREEN).withBold(true).withItalic(false)));
					payBtn.set(DataComponents.LORE, new ItemLore(List.of(
							Component.literal("Click to pay the Worker for his current task!")
									.withStyle(s -> s.withColor(ChatFormatting.GRAY).withItalic(false))
					)));
					menu.setButton(14, payBtn, (clicker, clickType) -> {
						WorkerManager.payWorker(worker, clicker);
						clicker.closeContainer();
					});

					// Refuse to Pay button (Slot 16)
					ItemStack refuseBtn = new ItemStack(Items.REDSTONE_BLOCK);
					refuseBtn.set(DataComponents.CUSTOM_NAME,
							Component.literal("Refuse to Pay").withStyle(s -> s.withColor(ChatFormatting.RED).withBold(true).withItalic(false)));
					refuseBtn.set(DataComponents.LORE, new ItemLore(List.of(
							Component.literal("WARNING: He will fight back & burn forests!")
									.withStyle(s -> s.withColor(ChatFormatting.DARK_RED).withItalic(false))
					)));
					menu.setButton(16, refuseBtn, (clicker, clickType) -> {
						clicker.closeContainer();
						WorkerManager.triggerRebellion(worker, clicker);
					});

					return menu;
				},
				Component.literal("Worker Commands & Payment")
		));
	}

	private static void addTaskBtn(ServerGuiMenu menu, int slot, Item iconItem, WorkerManager.Task task, Villager worker) {
		ItemStack icon = new ItemStack(iconItem);
		icon.set(DataComponents.CUSTOM_NAME,
				Component.literal("Task: " + task.label).withStyle(s -> s.withColor(ChatFormatting.AQUA).withBold(true).withItalic(false)));
		icon.set(DataComponents.LORE, new ItemLore(List.of(
				Component.literal("Cost: " + task.costAmount + "x " + new ItemStack(task.costItem).getHoverName().getString())
						.withStyle(s -> s.withColor(ChatFormatting.YELLOW).withItalic(false)),
				Component.literal("Click to assign this task!").withStyle(s -> s.withColor(ChatFormatting.GREEN).withItalic(false))
		)));

		menu.setButton(slot, icon, (clicker, clickType) -> {
			WorkerManager.assignTask(worker, clicker, task);
			clicker.closeContainer();
		});
	}
}
