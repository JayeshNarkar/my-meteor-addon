package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.FileUtils;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.Item;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;
import net.minecraft.text.Text;

import java.util.ArrayList;
import java.util.List;

public class AutoVisitor extends Module {
    private int tickDelay = 0;
    private int lastAcceptSlot = -1;

    public AutoVisitor() {
        super(AddonTemplate.CATEGORY, "auto-visitor", "Automatically accepts visitors when items are ready");
        FileUtils.createFileIfNotExists("refuse_visitors.txt");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null) return;
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) return;
        if (tickDelay > 0) { tickDelay--; return; }

        String title = screen.getTitle().getString().toLowerCase();
        List<String> refuseList = FileUtils.readLines("refuse_visitors.txt");

        // check if this visitor should be refused
        boolean shouldRefuse = refuseList.stream()
            .map(String::toLowerCase)
            .map(String::trim)
            .anyMatch(title::contains);

        if (shouldRefuse) {
            MeteorClient.LOG.info("AutoVisitor: Refusing visitor '{}'", title);
            clickItemByName(screen, "refuse offer");
            return;
        }

        var slots = screen.getScreenHandler().slots;

        // build ordered slot list: check last known accept slot first
        List<Integer> slotOrder = new ArrayList<>();
        if (lastAcceptSlot >= 0 && lastAcceptSlot < slots.size()) {
            slotOrder.add(lastAcceptSlot);
        }
        for (int i = 0; i < slots.size(); i++) {
            if (i != lastAcceptSlot) slotOrder.add(i);
        }

        for (int i : slotOrder) {
            ItemStack stack = slots.get(i).getStack();
            if (stack.isEmpty()) continue;

            if (hasMissingItems(stack)) {
                MeteorClient.LOG.info("AutoVisitor: Required items not available");
                mc.player.closeHandledScreen();
                return;
            }

            if (hasClickToGive(stack)) {
                MeteorClient.LOG.info("AutoVisitor: Clicking slot {}", i);
                lastAcceptSlot = i;
                mc.interactionManager.clickSlot(
                    screen.getScreenHandler().syncId,
                    i,
                    0,
                    SlotActionType.PICKUP,
                    mc.player
                );
                assert mc.world != null;
                tickDelay = 20 + mc.world.random.nextInt(20);
                return;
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
                assert mc.world != null;
                tickDelay = 20 + mc.world.random.nextInt(20);
                return;
            }
        }
    }

    private boolean hasMissingItems(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase();
        if (name.contains("personal compactor") || name.contains("personal deletor")) return false;
        List<Text> lore = stack.getTooltip(
            Item.TooltipContext.DEFAULT,
            mc.player,
            mc.options.advancedItemTooltips ? net.minecraft.item.tooltip.TooltipType.ADVANCED : net.minecraft.item.tooltip.TooltipType.BASIC
        );
        for (Text line : lore) {
            if (line.getString().toLowerCase().contains("missing items to accept"))
                if (name.contains("accept offer"))
                    return true;
        }
        return false;
    }

    private boolean hasClickToGive(ItemStack stack) {
        String name = stack.getName().getString().toLowerCase();
        List<Text> lore = stack.getTooltip(
            Item.TooltipContext.DEFAULT,
            mc.player,
            mc.options.advancedItemTooltips ? net.minecraft.item.tooltip.TooltipType.ADVANCED : net.minecraft.item.tooltip.TooltipType.BASIC
        );
        for (Text line : lore) {
            if (line.getString().toLowerCase().contains("click to give"))
                if (name.contains("accept offer"))
                    return true;
        }
        return false;
    }
}
