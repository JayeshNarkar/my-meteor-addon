package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.FileUtils;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;


public class SprayStatus extends Module {
    private String lastStatus = "";

    public SprayStatus() {
        super(AddonTemplate.CATEGORY, "spray-status", "Writes spray status to a file");
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        getTabText();
    }

    private void getTabText() {
        if (mc.getNetworkHandler() == null) return;

        for (PlayerListEntry entry : mc.getNetworkHandler().getPlayerList()) {
            Text displayName = entry.getDisplayName();
            if (displayName == null) continue;

            String text = displayName.getString();
            if (text.toLowerCase().contains("spray:")) {
                int index = text.toLowerCase().indexOf("spray:") + "spray:".length();
                String status = text.substring(index).trim().toLowerCase();
                if (!status.equals(lastStatus)) {
                    lastStatus = status;
                    FileUtils.writeToFile("spray_status.txt",status);
                }
            }
        }
    }

}
