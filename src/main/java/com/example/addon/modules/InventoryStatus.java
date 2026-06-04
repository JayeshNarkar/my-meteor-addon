package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.FileUtils;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.item.ItemStack;

public class InventoryStatus extends Module {
    private String lastStatus = "";

    public InventoryStatus() {
        super(AddonTemplate.CATEGORY, "inventory-status", "Writes whether inventory is full to a file");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null) return;

        boolean full = true;
        for (int i = 9; i < 36; i++) { // main inventory slots only
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (stack.isEmpty()) {
                full = false;
                break;
            }
        }

        String status = full ? "full" : "not_full";
        if (!status.equals(lastStatus)) {
            lastStatus = status;
            FileUtils.writeToFile("inventory_status.txt", status);
        }
    }
}
