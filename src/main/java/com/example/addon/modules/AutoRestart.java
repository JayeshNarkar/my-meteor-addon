package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.game.ReceiveMessageEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import meteordevelopment.meteorclient.events.world.TickEvent;

public class AutoRestart extends Module {
    private int tickDelay = 0;
    private boolean shouldRestart = false;

    public AutoRestart() {
        super(AddonTemplate.CATEGORY, "auto-restart", "Automatically restarts the farming script when needed");
    }

    @EventHandler
    private void onChat(ReceiveMessageEvent event) {
        String msg = event.getMessage().getString().toLowerCase();

        if (msg.contains("selling done, resuming") || msg.contains("this server will restart soon")) {
            MeteorClient.LOG.info("AutoRestart: Restart trigger detected: {}", msg);
            shouldRestart = true;
            tickDelay = 40; // wait 2 seconds before restarting
        }
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (!shouldRestart) return;
        if (tickDelay > 0) {
            tickDelay--;
            return;
        }

        shouldRestart = false;
        MeteorClient.LOG.info("AutoRestart: Killing and restarting script...");
        mc.execute(() -> {
            mc.player.networkHandler.sendChatMessage("\\killjob 1");
        });

        // small delay between kill and restart
        new Thread(() -> {
            try {
                Thread.sleep(1000);
                mc.execute(() -> mc.player.networkHandler.sendChatMessage("\\flower"));
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }).start();
    }
}
