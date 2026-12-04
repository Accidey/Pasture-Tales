package com.xulai.animalflee.logic;

import com.xulai.animalflee.AnimalFleeMod;
import com.xulai.animalflee.Config;
import net.minecraft.advancements.CriteriaTriggers;
import net.minecraft.core.BlockPos;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.stats.Stats;
import net.minecraft.tags.ItemTags;
import net.minecraft.world.entity.ExperienceOrb;
import net.minecraft.world.entity.animal.AbstractFish;
import net.minecraft.world.entity.item.ItemEntity;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.FishingRodItem;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.phys.Vec3;
import net.neoforged.bus.api.EventPriority;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.ItemAbilities;
import net.neoforged.neoforge.common.util.FakePlayer;
import net.neoforged.neoforge.event.entity.player.ItemFishedEvent;
import net.neoforged.neoforge.event.entity.player.PlayerEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

@EventBusSubscriber(modid = AnimalFleeMod.MODID)
public final class FishingMinigameFallback {

    private static final Map<UUID, Session> SESSIONS = new HashMap<>();

    private FishingMinigameFallback() {
    }

    public static boolean hasSession(Player player) {
        return player != null && SESSIONS.containsKey(player.getUUID());
    }

    public static void clear(Player player) {
        if (player != null) {
            SESSIONS.remove(player.getUUID());
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onItemFished(ItemFishedEvent event) {
        if (event.isCanceled() || !Config.FISHING_MINIGAME_ENABLED.get()) {
            return;
        }
        if (!(event.getEntity() instanceof ServerPlayer player) || player instanceof FakePlayer) {
            return;
        }
        FishingHook hook = event.getHookEntity();
        if (hook == null || !(hook.level() instanceof ServerLevel level)) {
            return;
        }
        if (player.serverLevel() != level || event.getDrops().isEmpty()) {
            return;
        }
        if (SESSIONS.containsKey(player.getUUID()) || FishingMinigameServerHandler.hasActiveHook(player)) {
            return;
        }
        ItemStack rod = findRod(player);
        if (rod.isEmpty()) {
            return;
        }
        Session session = new Session(
                level,
                player,
                hook,
                hook.position(),
                hook.blockPosition(),
                event.getDrops(),
                rod,
                FishPopulationHandler.pickFishNearby(level, hook.blockPosition()),
                level.getGameTime()
        );
        SESSIONS.put(player.getUUID(), session);
        event.setCanceled(true);
        FishingMinigameServerHandler.beginGeneric(player);
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        if (SESSIONS.isEmpty()) {
            return;
        }
        long limit = (long) Config.FISHING_MINIGAME_SECONDS.get() * 20L + 200L;
        SESSIONS.values().removeIf(session -> session.player().isRemoved()
                || session.player().level() != session.level()
                || session.level().getGameTime() - session.startTick() > limit);
    }

    @SubscribeEvent
    public static void onLoggedOut(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            FishingMinigameServerHandler.clear(player);
        }
    }

    public static void finish(ServerPlayer player, FishingMinigameResult result) {
        Session session = SESSIONS.remove(player.getUUID());
        if (session == null || result == FishingMinigameResult.FAIL) {
            return;
        }
        deliver(session, result);
    }

    private static void deliver(Session session, FishingMinigameResult result) {
        ServerPlayer player = session.player();
        ServerLevel level = session.level();
        if (player.isRemoved() || player.level() != level) {
            return;
        }
        List<ItemStack> drops = session.drops();
        boolean caughtFish = FishPopulationHandler.containsFishItem(drops);
        if (result == FishingMinigameResult.CRIT) {
            LootParams params = FishPopulationHandler.fishingParams(level, session.hook(), player, session.rod(), (float) player.getLuck());
            drops.addAll(FishPopulationHandler.rollFishingLoot(level, params));
            if (caughtFish) {
                AbstractFish extra = FishPopulationHandler.pickFishNearby(level, session.blockPos(), session.targetFish());
                if (extra != null) {
                    FishConsumptionHandler.pullFishToPlayer(extra, player, session.hook());
                }
            }
        }
        if (caughtFish) {
            AbstractFish fish = session.targetFish();
            if (fish == null || !fish.isAlive()) {
                fish = FishPopulationHandler.pickFishNearby(level, session.blockPos());
            }
            if (fish != null) {
                FishConsumptionHandler.pullFishToPlayer(fish, player, session.hook());
            }
            for (ItemStack stack : drops) {
                if (stack.is(ItemTags.FISHES)) {
                    stack.setCount(0);
                }
            }
        }
        CriteriaTriggers.FISHING_ROD_HOOKED.trigger(player, session.rod(), session.hook(), drops);
        spawnDrops(level, player, session.position(), drops);
    }

    private static void spawnDrops(ServerLevel level, ServerPlayer player, Vec3 position, List<ItemStack> drops) {
        for (ItemStack stack : drops) {
            if (!stack.isEmpty()) {
                ItemEntity itemEntity = new ItemEntity(level, position.x, position.y, position.z, stack);
                double dx = player.getX() - position.x;
                double dy = player.getY() - position.y;
                double dz = player.getZ() - position.z;
                itemEntity.setDeltaMovement(dx * 0.1, dy * 0.1 + Math.sqrt(Math.sqrt(dx * dx + dy * dy + dz * dz)) * 0.08, dz * 0.1);
                level.addFreshEntity(itemEntity);
            }
            level.addFreshEntity(new ExperienceOrb(level, player.getX(), player.getY() + 0.5, player.getZ() + 0.5, player.getRandom().nextInt(6) + 1));
            if (stack.is(ItemTags.FISHES)) {
                player.awardStat(Stats.FISH_CAUGHT, 1);
            }
        }
    }

    private static ItemStack findRod(ServerPlayer player) {
        ItemStack mainHand = player.getMainHandItem();
        if (isFishingRod(mainHand)) {
            return mainHand;
        }
        ItemStack offHand = player.getOffhandItem();
        if (isFishingRod(offHand)) {
            return offHand;
        }
        return ItemStack.EMPTY;
    }

    private static boolean isFishingRod(ItemStack stack) {
        return stack.getItem() instanceof FishingRodItem
                || stack.getItem().canPerformAction(stack, ItemAbilities.FISHING_ROD_CAST);
    }

    private record Session(
            ServerLevel level,
            ServerPlayer player,
            FishingHook hook,
            Vec3 position,
            BlockPos blockPos,
            List<ItemStack> drops,
            ItemStack rod,
            AbstractFish targetFish,
            long startTick
    ) {
    }
}
