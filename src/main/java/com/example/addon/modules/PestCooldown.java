package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.FileUtils;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.client.network.PlayerListEntry;
import net.minecraft.text.Text;


public class PestCooldown extends Module {
    private String lastStatus = "";

    public PestCooldown() {
        super(AddonTemplate.CATEGORY, "pest-cooldown", "Writes pest cooldown status to a file");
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
            if (text.toLowerCase().contains("cooldown:")) {
                int index = text.toLowerCase().indexOf("cooldown:") + "cooldown:".length();
                String status = text.substring(index).trim().toLowerCase();
                if (!status.equals(lastStatus)) {
                    lastStatus = status;
                    FileUtils.writeToFile("pest_status.txt",status);
                }
            }
        }
    }

}
