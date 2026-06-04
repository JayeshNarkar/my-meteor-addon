package com.example.addon.modules;

import com.example.addon.AddonTemplate;
import com.example.addon.utils.SmoothRotation;
import meteordevelopment.meteorclient.events.world.TickEvent;
import meteordevelopment.meteorclient.settings.IntSetting;
import meteordevelopment.meteorclient.settings.Setting;
import meteordevelopment.meteorclient.settings.SettingGroup;
import meteordevelopment.meteorclient.systems.modules.Module;
import meteordevelopment.meteorclient.utils.player.InvUtils;
import meteordevelopment.orbit.EventHandler;
import net.minecraft.entity.Entity;
import net.minecraft.item.ItemStack;
import net.minecraft.util.Hand;

import java.util.*;

public class AutoHunter extends Module {

    private enum State {
        FISHING_ROTATE,
        FISHING_CAST,
        WAITING_FOR_BITE,
        REELING,
        WEAKEN_STRIDERS,
        KILLING_STRIDERS,
        WAITING_FOR_STRIDERS_GONE
    }

    private final SettingGroup sgGeneral = settings.getDefaultGroup();
    private final Setting<Integer> hitsPerStrider = sgGeneral.add(new IntSetting.Builder()
        .name("hits-per-strider")
        .description("How many times to hit each strider to weaken it before moving to the next.")
        .defaultValue(8)
        .min(1)
        .max(20)
        .build()
    );

    private State state = State.FISHING_ROTATE;
    private int tickDelay = 0;
    private float originalYaw = 0;
    private float originalPitch = 0;
    private int stridersFished = 0;
    private final List<Entity> activeStriders = new ArrayList<>();
    private final Map<UUID, Integer> striderHitCounts = new HashMap<>();
    private Entity currentStriderTarget = null;

    private final SmoothRotation smoothRotation = new SmoothRotation();
    private final Random random = new Random();

    public AutoHunter() {
        super(AddonTemplate.CATEGORY, "auto-hunter", "Fishes, weakens 5 striders evenly, then kills them.");
    }

    @Override
    public void onActivate() {
        if (mc.player == null) return;
        originalYaw = mc.player.getYaw();
        originalPitch = mc.player.getPitch();
        startFishing();
    }

    @Override
    public void onDeactivate() {
        if (mc.player == null) return;
        mc.options.attackKey.setPressed(false);
    }

    @EventHandler
    private void onTick(TickEvent.Post event) {
        if (mc.player == null || mc.world == null) return;

        smoothRotation.tick();
        if (smoothRotation.isActive()) return;
        if (tickDelay > 0) {
            tickDelay--;
            return;
        }

        switch (state) {
            case FISHING_ROTATE -> {}
            case FISHING_CAST -> fishCast();
            case WAITING_FOR_BITE -> waitForBite();
            case REELING -> reel();
            case WEAKEN_STRIDERS -> weakenStriders();
            case KILLING_STRIDERS -> killStriders();
            case WAITING_FOR_STRIDERS_GONE -> waitForStriderGone();
        }
    }

    private void startFishing() {
        stridersFished = 0;
        activeStriders.clear();
        striderHitCounts.clear();
        currentStriderTarget = null;
        fish();
    }

    private void fish() {
        if (!switchToMagmaRod()) {
            error("No magma rod found in hotbar! Disabling AutoHunter.");
            toggle();
            return;
        }
        smoothRotation.rotateTo(originalYaw, originalPitch, 15 + random.nextInt(10), () -> {
            state = State.FISHING_CAST;
        });
        state = State.FISHING_ROTATE;
    }

    private void fishCast() {
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        info("Casting rod...");
        tickDelay = 10;
        state = State.WAITING_FOR_BITE;
    }

    private void waitForBite() {
        for (Entity entity : mc.world.getEntities()) {
            if (getCleanName(entity).contains("!!!")) {
                info("Got a bite!");
                tickDelay = 2 + random.nextInt(4);
                state = State.REELING;
                return;
            }
        }
    }

    private void reel() {
        mc.interactionManager.interactItem(mc.player, Hand.MAIN_HAND);
        checkForNewStriders();
        tickDelay = 10;

        if (stridersFished >= 5) {
            info("5 striders fished! Switching to huntaxe and weakening them...");
            if (!switchToHuntaxe()) {
                error("No huntaxe found in hotbar! Disabling AutoHunter.");
                toggle();
                return;
            }
            // Initialize hit counts for all current striders
            for (Entity e : activeStriders) {
                striderHitCounts.putIfAbsent(e.getUuid(), 0);
            }
            state = State.WEAKEN_STRIDERS;
        } else {
            info("Striders: " + stridersFished + "/5, continuing fishing...");
            startFishing();
        }
    }

    private void weakenStriders() {
        // Remove dead striders from active list
        activeStriders.removeIf(Entity::isRemoved);

        // Synchronize hit count map: remove entries for dead striders
        striderHitCounts.keySet().removeIf(uuid -> {
            // Check if an entity with this UUID still exists in activeStriders
            for (Entity e : activeStriders) {
                if (e.getUuid().equals(uuid)) return false;
            }
            return true;
        });

        if (activeStriders.isEmpty()) {
            info("All striders died during weakening! Returning to fishing.");
            startFishing();
            return;
        }

        // Find first strider that still needs hits
        Entity target = null;
        for (Entity e : activeStriders) {
            int hits = striderHitCounts.getOrDefault(e.getUuid(), 0);
            if (hits < hitsPerStrider.get()) {
                target = e;
                break;
            }
        }

        if (target == null) {
            // All striders have been hit enough times -> move to kill phase
            info("All striders weakened! Now finishing them off.");
            state = State.KILLING_STRIDERS;
            return;
        }

        // Attack the target
        lookAtInstant(target.getX(), target.getEyeY(), target.getZ());
        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);

        int newHits = striderHitCounts.getOrDefault(target.getUuid(), 0) + 1;
        striderHitCounts.put(target.getUuid(), newHits);
        info("Hit " + target.getName().getString() + " (" + newHits + "/" + hitsPerStrider.get() + ")");

        tickDelay = 2 + random.nextInt(3);
        currentStriderTarget = target;

        // If the target died after this hit, remove it from lists
        if (target.isRemoved()) {
            activeStriders.remove(target);
            striderHitCounts.remove(target.getUuid());
            info("Strider died after " + newHits + " hits!");
        }
    }

    private void killStriders() {
        activeStriders.removeIf(Entity::isRemoved);

        if (activeStriders.isEmpty()) {
            info("All striders dead! Returning to fishing.");
            startFishing();
            return;
        }

        Entity target = getBestStriderTarget();
        if (target == null) return;

        lookAtInstant(target.getX(), target.getEyeY(), target.getZ());
        mc.interactionManager.attackEntity(mc.player, target);
        mc.player.swingHand(Hand.MAIN_HAND);
        tickDelay = 2 + random.nextInt(3);
        currentStriderTarget = target;
    }

    private void waitForStriderGone() {
        activeStriders.removeIf(Entity::isRemoved);
        if (activeStriders.isEmpty()) {
            info("All striders gone! Going back to fishing...");
            startFishing();
        }
    }

    private void checkForNewStriders() {
        for (Entity entity : mc.world.getEntities()) {
            String name = getCleanName(entity).toLowerCase();
            if (name.contains("strider") && !activeStriders.contains(entity)) {
                activeStriders.add(entity);
                stridersFished++;
                info("New strider found! Total: " + stridersFished);
            }
        }
    }

    private boolean switchToMagmaRod() {
        int slot = findItemInHotbar("magma rod");
        if (slot == -1) return false;
        InvUtils.swap(slot, false);
        return true;
    }

    private boolean switchToHuntaxe() {
        int slot = findItemInHotbar("huntaxe");
        if (slot == -1) return false;
        InvUtils.swap(slot, false);
        return true;
    }

    private int findItemInHotbar(String name) {
        for (int i = 0; i < 9; i++) {
            ItemStack stack = mc.player.getInventory().getStack(i);
            if (!stack.isEmpty() && stack.getName().getString().toLowerCase().contains(name)) {
                return i;
            }
        }
        return -1;
    }

    private String getCleanName(Entity entity) {
        if (entity.getCustomName() != null) return entity.getCustomName().getString();
        return entity.getName().getString();
    }

    private Entity getBestStriderTarget() {
        return activeStriders.stream()
            .filter(e -> !e.isRemoved())
            .min(Comparator.comparingDouble(e -> mc.player.distanceTo(e)))
            .orElse(null);
    }

    private void lookAtInstant(double x, double y, double z) {
        double dx = x - mc.player.getX();
        double dy = y - mc.player.getEyeY();
        double dz = z - mc.player.getZ();
        double horizontalDistance = Math.sqrt(dx * dx + dz * dz);
        float yaw = (float) Math.toDegrees(Math.atan2(dz, dx)) - 90;
        float pitch = (float) -Math.toDegrees(Math.atan2(dy, horizontalDistance));
        mc.player.setYaw(yaw);
        mc.player.setPitch(pitch);
    }
}
