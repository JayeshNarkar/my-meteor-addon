package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import meteordevelopment.meteorclient.MeteorClient;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import java.lang.Thread;

public class AutoSkyblock extends Module {
    private boolean  executed = false;

    public AutoSkyblock(){
        super(AddonTemplate.CATEGORY, "auto-skyblock", "Automatically joins skyblock when entering hypixel.");
    }

    @Override
    public void onActivate() {
        executed = false;
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (executed) return;
        if (mc.player == null || mc.getNetworkHandler() == null) return;
        if (mc.getCurrentServerEntry() == null) return;

        String address = mc.getCurrentServerEntry().address.toLowerCase();

        if (!address.contains("hypixel")) return;

        executed = true;
        new Thread(() -> {
            try {
                Thread.sleep(3000);
                mc.execute(() -> {
                    MeteorClient.LOG.info("AutoSkyblock: Sending /skyblock");
                    mc.player.networkHandler.sendChatCommand("skyblock");
                });
            } catch (InterruptedException e) {
                e.printStackTrace();
            }
        }).start();
    }
}
