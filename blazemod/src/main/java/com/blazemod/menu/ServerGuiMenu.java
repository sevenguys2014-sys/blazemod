package com.blazemod.menu;

import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.SimpleContainer;
import net.minecraft.world.entity.player.Inventory;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.inventory.ChestMenu;
import net.minecraft.world.inventory.ContainerInput;
import net.minecraft.world.inventory.MenuType;
import net.minecraft.world.item.ItemStack;

import java.util.HashMap;
import java.util.Map;
import java.util.function.BiConsumer;

public class ServerGuiMenu extends ChestMenu {
	private final Map<Integer, BiConsumer<ServerPlayer, ContainerInput>> clickHandlers = new HashMap<>();

	public ServerGuiMenu(MenuType<?> menuType, int containerId, Inventory playerInventory, SimpleContainer container, int rows) {
		super(menuType, containerId, playerInventory, container, rows);
	}

	public static ServerGuiMenu threeRows(int containerId, Inventory playerInventory, SimpleContainer container) {
		return new ServerGuiMenu(MenuType.GENERIC_9x3, containerId, playerInventory, container, 3);
	}

	public void setButton(int slot, ItemStack icon, BiConsumer<ServerPlayer, ContainerInput> onClick) {
		getContainer().setItem(slot, icon);
		if (onClick != null) {
			clickHandlers.put(slot, onClick);
		} else {
			clickHandlers.remove(slot);
		}
	}

	@Override
	public void clicked(int slotId, int button, ContainerInput containerInput, Player player) {
		if (slotId >= 0 && slotId < getContainer().getContainerSize()) {
			if (player instanceof ServerPlayer serverPlayer) {
				BiConsumer<ServerPlayer, ContainerInput> handler = clickHandlers.get(slotId);
				if (handler != null) {
					handler.accept(serverPlayer, containerInput);
				}
			}
			broadcastChanges();
			return;
		}
		if (containerInput == ContainerInput.QUICK_MOVE) {
			broadcastChanges();
			return;
		}
		super.clicked(slotId, button, containerInput, player);
	}

	@Override
	public ItemStack quickMoveStack(Player player, int index) {
		return ItemStack.EMPTY;
	}
}
