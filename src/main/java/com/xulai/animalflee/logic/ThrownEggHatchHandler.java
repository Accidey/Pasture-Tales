package com.xulai.animalflee.logic;

import com.xulai.animalflee.AnimalFleeMod;
import com.xulai.animalflee.Config;
import net.minecraft.core.registries.BuiltInRegistries;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.world.entity.projectile.ThrowableItemProjectile;
import net.minecraft.world.item.EggItem;
import net.minecraft.world.item.ItemStack;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.ProjectileImpactEvent;

@EventBusSubscriber(modid = AnimalFleeMod.MODID)
public class ThrownEggHatchHandler {

    private static final byte BREAK_EVENT = 3;

    @SubscribeEvent
    public static void onProjectileImpact(ProjectileImpactEvent event) {
        if (event.getProjectile().level().isClientSide) return;
        if (!(event.getProjectile() instanceof ThrowableItemProjectile projectile)) return;

        ItemStack stack = projectile.getItem();
        if (stack.isEmpty() || !isEggItem(stack)) return;
        if (!shouldBlockHatching(stack)) return;

        event.setCanceled(true);
        projectile.level().broadcastEntityEvent(projectile, BREAK_EVENT);
        projectile.discard();
    }

    private static boolean shouldBlockHatching(ItemStack stack) {
        if (PregnancySystem.isFertilizedEgg(stack)) return true;
        return Config.BLOCK_NORMAL_EGG_HATCHING.get();
    }

    public static boolean isEggItem(ItemStack stack) {
        if (stack.is(Tags.Items.EGGS)) return true;
        if (stack.getItem() instanceof EggItem) return true;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null && key.getPath().endsWith("_egg");
    }
}
