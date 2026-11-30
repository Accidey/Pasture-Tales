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

/**
 * 通用扔蛋拦截：任何继承 {@link ThrowableItemProjectile} 的蛋投射物在命中时都不孵化。
 *
 * <p>原版 {@code ThrownEgg} 与其它模组的蛋投射物（如 untitledduckmod 的
 * {@code WaterfowlEggEntity}）互不继承，唯一共同祖先是 {@code ThrowableProjectile}。
 * 因此拦截点必须放在基类的 {@code tick()} 里，也就是 NeoForge 的
 * {@link ProjectileImpactEvent}：它在 {@code onHit} 之前触发，取消后子类的孵化代码
 * 根本不会执行。
 *
 * <p>注意该事件的取消语义是「不处理命中、投射物继续飞」，所以这里必须自己收尾：
 * 播放破碎粒子并丢弃投射物，等价于原版「蛋碎了但没孵出东西」。
 *
 * <p>原版 {@code ThrownEgg} 另有 {@code ThrownEggHatchMixin} 作为兜底，
 * 覆盖绕过 tick 直接调用 {@code onHit} 的极端情况；两条路径不会重复生效，
 * 因为事件取消后 {@code onHit} 根本不会被调用。
 */
@EventBusSubscriber(modid = AnimalFleeMod.MODID)
public class ThrownEggHatchHandler {

    /** 原版与多数模组蛋投射物共用的「破碎」实体事件 ID。 */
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

    /**
     * 受精蛋永不孵化；普通蛋按配置决定。
     */
    private static boolean shouldBlockHatching(ItemStack stack) {
        if (PregnancySystem.isFertilizedEgg(stack)) return true;
        return Config.BLOCK_NORMAL_EGG_HATCHING.get();
    }

    /**
     * 判定物品是不是蛋。三层兜底，单靠标签会漏掉没注册标签的模组：
     * <ol>
     *   <li>{@code neoforge:eggs} 标签（untitledduckmod 等已注册）</li>
     *   <li>原版 {@link EggItem} 类型</li>
     *   <li>注册名以 {@code _egg} 结尾</li>
     * </ol>
     */
    public static boolean isEggItem(ItemStack stack) {
        if (stack.is(Tags.Items.EGGS)) return true;
        if (stack.getItem() instanceof EggItem) return true;
        ResourceLocation key = BuiltInRegistries.ITEM.getKey(stack.getItem());
        return key != null && key.getPath().endsWith("_egg");
    }
}
