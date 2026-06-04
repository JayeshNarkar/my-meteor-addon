package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.FileUtils;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

import java.util.List;

public class SkyMartSeller extends Module {
    private enum State { WAITING_FOR_DESK, WAITING_FOR_SKYMART, WAITING_FOR_PESTS, SELLING, DONE }
    private State state = State.WAITING_FOR_DESK;
    private int tickDelay = 0;

    public SkyMartSeller() {
        super(AddonTemplate.CATEGORY, "skymart-seller", "Automatically sells pests through SkyMart");
        FileUtils.createFileIfNotExists("sell_items.txt");
    }

    @Override
    public void onActivate() {
        state = State.WAITING_FOR_DESK;
        tickDelay = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.currentScreen == null) return;
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) return;

        // add a tick delay between clicks to avoid clicking too fast
        if (tickDelay > 0) {
            tickDelay--;
            return;
        }

        String title = screen.getTitle().getString().toLowerCase();

        switch (state) {
            case WAITING_FOR_DESK -> {
                if (title.contains("desk")) {
                    clickItemByName(screen, "skymart");
                    state = State.WAITING_FOR_SKYMART;
                    tickDelay = 5;
                }
            }
            case WAITING_FOR_SKYMART -> {
                if (title.contains("skymart") && !title.contains("pest")) {
                    clickItemByName(screen, "pests");
                    state = State.WAITING_FOR_PESTS;
                    tickDelay = 5;
                }
            }
            case WAITING_FOR_PESTS -> {
                if (title.contains("skymart pests")) {
                    state = State.SELLING;
                    tickDelay = 5;
                }
            }
            case SELLING -> {
                if (!title.contains("skymart pests")) {
                    state = State.DONE;
                    return;
                }
                sellFromInventory(screen);
                tickDelay = 3;
            }
            case DONE -> {
                mc.player.closeHandledScreen();
                state = State.WAITING_FOR_DESK;
            }
        }
    }

    private void clickItemByName(GenericContainerScreen screen, String name) {
        var slots = screen.getScreenHandler().slots;
        for (int i = 0; i < slots.size(); i++) {
            ItemStack stack = slots.get(i).getStack();
            if (stack.isEmpty()) continue;
            if (stack.getName().getString().toLowerCase().contains(name)) {
                mc.interactionManager.clickSlot(
                    screen.getScreenHandler().syncId,
                    i,
                    0,
                    SlotActionType.PICKUP,
                    mc.player
                );
                return;
            }
        }
    }
    private int randomTickDelay() {
        assert mc.world != null;
        return 3 + mc.world.random.nextInt(4); // 3 to 6 ticks
    }

    private void sellFromInventory(GenericContainerScreen screen) {
        // read sell list from file
        List<String> sellItems = FileUtils.readLines("sell_items.txt");
        if (sellItems.isEmpty()) return;

        var slots = screen.getScreenHandler().slots;
        // player inventory starts after the chest slots
        int chestSize = screen.getScreenHandler().slots.size() - 36;

        for (int i = chestSize; i < slots.size(); i++) {
            ItemStack stack = slots.get(i).getStack();
            if (stack.isEmpty()) continue;

            String itemName = stack.getName().getString().toLowerCase();
            for (String sellItem : sellItems) {
                if (itemName.contains(sellItem.toLowerCase().trim())) {
                    mc.interactionManager.clickSlot(
                        screen.getScreenHandler().syncId,
                        i,
                        0,
                        SlotActionType.PICKUP,
                        mc.player
                    );
                    tickDelay = randomTickDelay(); // pause between each item click
                    return; // one item per tick cycle
                }
            }
        }

        // nothing left to sell
        state = State.DONE;
    }
}
