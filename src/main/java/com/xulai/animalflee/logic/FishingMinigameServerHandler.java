package com.xulai.animalflee.logic;

import com.xulai.animalflee.Config;
import com.xulai.animalflee.network.FishingMinigameOpenPacket;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.projectile.FishingHook;
import net.neoforged.neoforge.network.PacketDistributor;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class FishingMinigameServerHandler {

    private static final Map<UUID, UUID> ACTIVE_HOOKS = new HashMap<>();

    private FishingMinigameServerHandler() {
    }

    public static void begin(ServerPlayer player, FishingHook hook) {
        ACTIVE_HOOKS.put(player.getUUID(), hook.getUUID());
        sendOpen(player);
    }

    public static void beginGeneric(ServerPlayer player) {
        sendOpen(player);
    }

    public static boolean hasActiveHook(ServerPlayer player) {
        return ACTIVE_HOOKS.containsKey(player.getUUID());
    }

    public static void finish(ServerPlayer player, FishingMinigameResult result) {
        UUID hookId = ACTIVE_HOOKS.get(player.getUUID());
        if (hookId == null) {
            FishingMinigameFallback.finish(player, result);
            return;
        }
        Entity entity = player.serverLevel().getEntities().get(hookId);
        if (entity instanceof FishingMinigameHook hook) {
            try {
                hook.animalflee$finishMinigame(result);
            } finally {
                ACTIVE_HOOKS.remove(player.getUUID());
            }
        } else {
            ACTIVE_HOOKS.remove(player.getUUID());
        }
    }

    public static void clear(ServerPlayer player) {
        ACTIVE_HOOKS.remove(player.getUUID());
        FishingMinigameFallback.clear(player);
    }

    private static void sendOpen(ServerPlayer player) {
        PacketDistributor.sendToPlayer(player, new FishingMinigameOpenPacket(
                Config.FISHING_MINIGAME_CATCH_WINDOW.get().floatValue(),
                Config.FISHING_MINIGAME_CRIT_RATE.get().floatValue(),
                Config.FISHING_MINIGAME_SPEED.get().floatValue(),
                Config.FISHING_MINIGAME_SECONDS.get()
        ));
    }
}
