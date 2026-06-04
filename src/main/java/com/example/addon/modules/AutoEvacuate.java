package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;

public class AutoEvacuate extends Module {

    private enum State {
        IDLE,
        WAITING_TO_EVACUATE,
        WAITING_FOR_EVACUATE_RESPONSE,
        WAITING_TO_WARP,
        WAITING_TO_FLOWER
    }

    private State state = State.IDLE;
    private long actionTime = 0;

    public AutoEvacuate() {
        super(AddonTemplate.CATEGORY, "auto-evacuate", "Automatically evacuates on low sack count or server restart");
    }

    @Override
    public void onActivate() {
        state = State.IDLE;
        actionTime = 0;
    }

    @EventHandler
    private void onMessage(ReceiveMessageEvent event) {
        String msg = event.getMessage().getString().toLowerCase();

        // trigger conditions
        if (state == State.IDLE) {
            if (msg.contains("low sack count") || msg.contains("this server will restart soon")) {
                info("Trigger detected! Killing job...");
                mc.player.networkHandler.sendChatCommand("\\killjob 1");
                actionTime = System.currentTimeMillis() + 1000;
                state = State.WAITING_TO_EVACUATE;
            }
        }

        // check evacuate response
        if (state == State.WAITING_FOR_EVACUATE_RESPONSE) {
            if (msg.contains("this command isn't available right now")) {
                info("Evacuate not available, waiting to use /flower...");
                actionTime = System.currentTimeMillis() + 1000;
                state = State.WAITING_TO_FLOWER;
            }
        }
    }

    @EventHandler
    private void onTick(meteordevelopment.meteorclient.events.world.TickEvent.Post event) {
        if (mc.player == null) return;
        if (System.currentTimeMillis() < actionTime) return;

        switch (state) {
            case WAITING_TO_EVACUATE -> {
                info("Running /evacuate...");
                mc.player.networkHandler.sendChatCommand("evacuate");
                actionTime = System.currentTimeMillis() + 3000; // give 3s for response
                state = State.WAITING_FOR_EVACUATE_RESPONSE;
            }
            case WAITING_FOR_EVACUATE_RESPONSE -> {
                // if we reach here without a response after 3s, assume evacuate worked
                // go to warp garden fallback
                info("No error response, assuming evacuate worked. Warping to garden...");
                mc.player.networkHandler.sendChatCommand("warp garden");
                actionTime = System.currentTimeMillis() + 10000;
                state = State.WAITING_TO_WARP;
            }
            case WAITING_TO_WARP -> {
                info("Running \\flower...");
                mc.player.networkHandler.sendChatCommand("\\flower");
                state = State.IDLE;
            }
            case WAITING_TO_FLOWER -> {
                info("Running \\flower...");
                mc.player.networkHandler.sendChatCommand("\\flower");
                state = State.IDLE;
            }
        }
    }
}
