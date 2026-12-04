package com.xulai.animalflee.mixin.aquaculture;

import com.xulai.animalflee.logic.FishingMinigameHook;
import it.unimi.dsi.fastutil.objects.ObjectArrayList;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.world.entity.projectile.FishingHook;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.level.storage.loot.LootParams;
import net.minecraft.world.level.storage.loot.LootTable;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Pseudo;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.Redirect;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfoReturnable;

import java.util.List;

@Pseudo
@Mixin(targets = "com.teammetallurgy.aquaculture.entity.AquaFishingBobberEntity", remap = false)
public class AquaFishingBobberEntityMixin {

    @Unique
    private List<ItemStack> animalflee$aquaLoot;

    @Unique
    private LootParams animalflee$aquaParams;

    @Redirect(
            method = "getLoot(Lnet/minecraft/world/level/storage/loot/LootParams;Lnet/minecraft/server/level/ServerLevel;)Ljava/util/List;",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/minecraft/world/level/storage/loot/LootTable;getRandomItems(Lnet/minecraft/world/level/storage/loot/LootParams;)Lit/unimi/dsi/fastutil/objects/ObjectArrayList;"
            )
    )
    private ObjectArrayList<ItemStack> animalflee$captureLoot(LootTable table, LootParams params) {
        ObjectArrayList<ItemStack> loot = table.getRandomItems(params);
        this.animalflee$aquaLoot = loot;
        this.animalflee$aquaParams = params;
        return loot;
    }

    @Inject(
            method = "retrieve(Lnet/minecraft/world/item/ItemStack;)I",
            at = @At(
                    value = "INVOKE",
                    target = "Lnet/neoforged/neoforge/event/entity/player/ItemFishedEvent;<init>(Ljava/util/List;ILnet/minecraft/world/entity/projectile/FishingHook;)V",
                    ordinal = 0
            ),
            cancellable = true
    )
    private void animalflee$openMinigame(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        List<ItemStack> loot = this.animalflee$aquaLoot;
        LootParams params = this.animalflee$aquaParams;
        this.animalflee$aquaLoot = null;
        this.animalflee$aquaParams = null;
        if (this instanceof FishingMinigameHook hook && hook.animalflee$tryOpenMinigame(stack, loot, params)) {
            cir.setReturnValue(((FishingHook) (Object) this).onGround() ? 2 : 1);
        }
    }

    @Inject(method = "retrieve(Lnet/minecraft/world/item/ItemStack;)I", at = @At("HEAD"), cancellable = true)
    private void animalflee$blockReelDuringMinigame(ItemStack stack, CallbackInfoReturnable<Integer> cir) {
        if (this instanceof FishingMinigameHook hook && hook.animalflee$isMinigameActive()) {
            cir.setReturnValue(0);
        }
    }

    @Inject(method = "tick()V", at = @At("HEAD"))
    private void animalflee$tickMinigame(CallbackInfo ci) {
        if (this instanceof FishingMinigameHook hook) {
            hook.animalflee$tickMinigameTimeout();
        }
    }
}
