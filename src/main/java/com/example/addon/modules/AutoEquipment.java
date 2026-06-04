package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.FileUtils;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.gui.screen.ingame.GenericContainerScreen;
import net.minecraft.item.ItemStack;
import net.minecraft.screen.slot.SlotActionType;

public class AutoEquipment extends Module {
    public static String currentSet = null; // "blossom" or "pest"

    private enum State { IDLE, WAITING_FOR_CONTAINER, CLICKING }
    private State state = State.IDLE;
    private String targetSet = null;
    private int tickDelay = 0;

    public AutoEquipment() {
        super(AddonTemplate.CATEGORY, "auto-equipment", "Automatically switches equipment based on pest cooldown");
    }

    @Override
    public void onActivate() {
        state = State.IDLE;
        targetSet = null;
        tickDelay = 0;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null) return;

        if (tickDelay > 0) {
            tickDelay--;
            return;
        }

        switch (state) {
            case IDLE -> handleIdle();
            case WAITING_FOR_CONTAINER -> handleWaitingForContainer();
            case CLICKING -> handleClicking();
        }
    }

    private void handleIdle() {
        String pestStatus = readPestStatus();
        targetSet = shouldSwitchToPest() ? "pest" : "blossom" ;

        if (targetSet.equals(currentSet)) {
            return; // already wearing the right set
        }

        MeteorClient.LOG.info("AutoEquipment: Switching to {} set", targetSet);
        mc.player.networkHandler.sendChatCommand("equipment");
        state = State.WAITING_FOR_CONTAINER;
        tickDelay = 20; // wait 1 second for container to open
    }

    private void handleWaitingForContainer() {
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            MeteorClient.LOG.info("AutoEquipment: Container did not open, retrying...");
            state = State.IDLE;
            tickDelay = 20;
            return;
        }

        String title = screen.getTitle().getString().toLowerCase();
        if (title.contains("equipment")) {
            MeteorClient.LOG.info("AutoEquipment: Equipment container open, clicking items...");
            state = State.CLICKING;
        }
    }

    private void handleClicking() {
        if (!(mc.currentScreen instanceof GenericContainerScreen screen)) {
            state = State.IDLE;
            return;
        }

        var slots = screen.getScreenHandler().slots;
        int chestSize = slots.size() - 36;
        boolean clickedAny = false;

        // only click from player inventory
        for (int i = chestSize; i < slots.size(); i++) {
            ItemStack stack = slots.get(i).getStack();
            if (stack.isEmpty()) continue;

            String name = stack.getName().getString().toLowerCase();
            if (shouldClick(name)) {
                MeteorClient.LOG.info("AutoEquipment: Clicking item '{}' in slot {}", name, i);
                mc.interactionManager.clickSlot(
                    screen.getScreenHandler().syncId,
                    i,
                    0,
                    SlotActionType.PICKUP,
                    mc.player
                );
                clickedAny = true;
                tickDelay = 5;
                return; // one item per tick cycle
            }
        }

        if (!clickedAny) {
            // done clicking, update current set and close
            MeteorClient.LOG.info("AutoEquipment: Done equipping {} set", targetSet);
            currentSet = targetSet;
            mc.player.closeHandledScreen();
            state = State.IDLE;
            tickDelay = 20;
        }
    }
    private int parseSeconds(String status) {
        try {
            // format: "2m 0s"
            if (status.contains("m")) {
                String[] parts = status.split("m");
                int minutes = Integer.parseInt(parts[0].trim());
                int seconds = 0;
                if (parts.length > 1) {
                    seconds = Integer.parseInt(parts[1].replace("s", "").trim());
                }
                return minutes * 60 + seconds;
            }
            // format: "56s"
            if (status.contains("s")) {
                return Integer.parseInt(status.replace("s", "").trim());
            }
        } catch (NumberFormatException e) {
            MeteorClient.LOG.info("AutoEquipment: Could not parse status '{}'", status);
        }
        return Integer.MAX_VALUE; // unknown, assume not ready
    }
    private boolean shouldSwitchToPest() {
        String status = readPestStatus();
        if (status.equals("ready")) return true;

        int totalSeconds = parseSeconds(status);
        return totalSeconds <= 10;
    }
    private boolean shouldClick(String itemName) {
        if (targetSet.equals("blossom")) {
            return itemName.contains("blossom");
        } else {
            return itemName.contains("pest vest") || itemName.contains("pesthunter");
        }
    }

    private String readPestStatus() {
        try {
            java.io.BufferedReader br = new java.io.BufferedReader(new java.io.FileReader("minescript/pest_status.txt"));
            String status = br.readLine().trim().toLowerCase();
            br.close();
            return status;
        } catch (Exception e) {
            return "not_ready";
        }
    }
}
