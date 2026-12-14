package me.arycer.handcuffs.server;

import me.arycer.handcuffs.TestHandcuffs;
import me.arycer.handcuffs.cuff.CuffPosition;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.InteractionResult;
import net.minecraft.world.item.ItemStack;
import net.minecraftforge.event.TickEvent;
import net.minecraftforge.event.entity.living.LivingDeathEvent;
import net.minecraftforge.event.entity.living.LivingEntityUseItemEvent;
import net.minecraftforge.event.entity.player.AttackEntityEvent;
import net.minecraftforge.event.entity.player.EntityItemPickupEvent;
import net.minecraftforge.event.entity.player.PlayerEvent;
import net.minecraftforge.event.entity.player.PlayerInteractEvent;
import net.minecraftforge.event.level.BlockEvent;
import net.minecraftforge.event.server.ServerStoppedEvent;
import net.minecraftforge.eventbus.api.EventPriority;
import net.minecraftforge.eventbus.api.SubscribeEvent;
import net.minecraftforge.fml.common.Mod;

@Mod.EventBusSubscriber(modid = TestHandcuffs.ID)
public final class ServerEvents {
    private ServerEvents() {}

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onInteract(PlayerInteractEvent event) {
        if (event.isCancelable() && event.getEntity() instanceof ServerPlayer player && CuffLinks.isCuffed(player)) {
            if (event instanceof PlayerInteractEvent.RightClickItem && event.getItemStack().is(TestHandcuffs.KEY.get())) {
                return;
            }
            if (event instanceof PlayerInteractEvent.EntityInteractSpecific specific
                    && specific.getTarget() instanceof ServerPlayer
                    && canTetherSelf(player, specific.getItemStack())) {
                return;
            }
            event.setCancellationResult(InteractionResult.FAIL);
            event.setCanceled(true);
        }
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onRightClickItem(PlayerInteractEvent.RightClickItem event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) {
            return;
        }

        ItemStack held = event.getItemStack();
        boolean cuffed = CuffLinks.isCuffed(player);
        if (cuffed && held.is(TestHandcuffs.KEY.get())) {
            CuffLinks.useKey(player, player);
        } else if (!cuffed && player.isShiftKeyDown() && held.is(TestHandcuffs.HANDCUFFS.get())) {
            CuffLinks.cuffSelf(player);
        } else {
            return;
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    private static boolean canTetherSelf(ServerPlayer player, ItemStack held) {
        return player.isShiftKeyDown() && held.is(TestHandcuffs.HANDCUFFS.get()) && CuffLinks.isSelfCuffed(player);
    }

    @SubscribeEvent(priority = EventPriority.HIGHEST)
    public static void onSpecificEntityInteract(PlayerInteractEvent.EntityInteractSpecific event) {
        if (event.isCanceled() || !(event.getEntity() instanceof ServerPlayer actor)
                || !(event.getTarget() instanceof ServerPlayer target)) {
            return;
        }

        ItemStack held = actor.getItemInHand(event.getHand());
        boolean key = held.is(TestHandcuffs.KEY.get());
        if (!key && !held.is(TestHandcuffs.HANDCUFFS.get())) {
            return;
        }

        if (canTetherSelf(actor, held)) {
            CuffLinks.tetherSelf(actor, target);
        } else {
            CuffLinks.use(actor, target, key, CuffPosition.fromLocalHit(target, event.getLocalPos()));
        }
        event.setCancellationResult(InteractionResult.SUCCESS);
        event.setCanceled(true);
    }

    @SubscribeEvent
    public static void onAttack(AttackEntityEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CuffLinks.isCuffed(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onBreak(BlockEvent.BreakEvent event) {
        if (event.getPlayer() instanceof ServerPlayer player && CuffLinks.isCuffed(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onUse(LivingEntityUseItemEvent.Start event) {
        if (event.getEntity() instanceof ServerPlayer player && CuffLinks.isCuffed(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onPickup(EntityItemPickupEvent event) {
        if (event.getEntity() instanceof ServerPlayer player && CuffLinks.isCuffed(player)) {
            event.setCanceled(true);
        }
    }

    @SubscribeEvent
    public static void onTick(TickEvent.ServerTickEvent event) {
        if (event.phase == TickEvent.Phase.END) {
            CuffLinks.tick(event.getServer());
        }
    }

    @SubscribeEvent
    public static void onStartTracking(PlayerEvent.StartTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer tracked) {
            CuffLinks.startTracking(viewer, tracked);
        }
    }

    @SubscribeEvent
    public static void onStopTracking(PlayerEvent.StopTracking event) {
        if (event.getEntity() instanceof ServerPlayer viewer && event.getTarget() instanceof ServerPlayer tracked) {
            CuffLinks.stopTracking(viewer, tracked);
        }
    }

    @SubscribeEvent
    public static void onLogout(PlayerEvent.PlayerLoggedOutEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CuffLinks.leave(player);
        }
    }

    @SubscribeEvent
    public static void onDimensionChange(PlayerEvent.PlayerChangedDimensionEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CuffLinks.leave(player);
        }
    }

    @SubscribeEvent(priority = EventPriority.LOWEST)
    public static void onDeath(LivingDeathEvent event) {
        if (event.getEntity() instanceof ServerPlayer player) {
            CuffLinks.leave(player);
        }
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        CuffLinks.clear();
    }
}
