package me.arycer.handcuffs.server;

import me.arycer.handcuffs.cuff.CuffPosition;
import me.arycer.handcuffs.network.CuffNetwork;
import net.minecraft.network.chat.Component;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.MoverType;
import net.minecraft.world.phys.Vec3;

import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

public final class CuffLinks {
    private static final double SLACK = 5.0;
    private static final double CORRECTION_DISTANCE = 7.0;
    private static final double SNAP_DISTANCE = 24.0;
    private static final int CORRECTION_INTERVAL = 8;
    private static final int MAX_TICKS_OVER_LIMIT = 100;

    private static final Map<UUID, CuffBinding> CUFFS = new HashMap<>();
    private static final Map<UUID, RopeLink> ROPES_BY_CAPTIVE = new HashMap<>();
    private static final Map<UUID, RopeLink> ROPES_BY_CARRIER = new HashMap<>();
    private static final Map<UUID, UUID> HELD_ROPES = new HashMap<>();

    private CuffLinks() {}

    public static boolean isCuffed(ServerPlayer player) {
        return CUFFS.containsKey(player.getUUID());
    }

    static void cuffSelf(ServerPlayer player) {
        if (eligible(player) && !isCuffed(player)) {
            applyCuffs(player, player, CuffPosition.FRONT);
        }
    }

    static boolean isSelfCuffed(ServerPlayer player) {
        CuffBinding binding = CUFFS.get(player.getUUID());
        return binding != null && binding.cuffer().equals(player.getUUID());
    }

    static void tetherSelf(ServerPlayer actor, ServerPlayer target) {
        if (!isSelfCuffed(actor) || !canInteract(actor, target)) {
            return;
        }

        UUID actorId = actor.getUUID();
        UUID targetId = target.getUUID();
        if (isRopeBusy(actorId) || isRopeBusy(targetId)) {
            tell(actor, "message.testhandcuffs.busy");
            return;
        }

        RopeLink link = new RopeLink(targetId, actorId);
        addRope(link);
        publishRope(target, actor, link);
        tell(actor, "message.testhandcuffs.self_tethered", target.getDisplayName());
        tell(target, "message.testhandcuffs.self_tethered_target", actor.getDisplayName());
    }

    private static boolean canInteract(ServerPlayer actor, ServerPlayer target) {
        return eligible(actor) && eligible(target) && actor != target && actor.level() == target.level()
                && actor.canReach(target, 0) && actor.hasLineOfSight(target);
    }

    static void use(ServerPlayer actor, ServerPlayer target, boolean key, CuffPosition clickedPosition) {
        if (!canInteract(actor, target) || isCuffed(actor)) {
            return;
        }

        if (key) {
            useKey(actor, target);
        } else if (actor.isShiftKeyDown()) {
            useRope(actor, target);
        } else {
            applyCuffs(actor, target, clickedPosition);
        }
    }

    private static void applyCuffs(ServerPlayer actor, ServerPlayer target, CuffPosition position) {
        UUID targetId = target.getUUID();
        CuffBinding existing = CUFFS.get(targetId);
        if (existing != null) {
            if (existing.cuffer().equals(actor.getUUID()) && existing.position() != position) {
                CUFFS.put(targetId, new CuffBinding(existing.cuffer(), position));
                publishCuffs(target, position);
                tell(actor, "message.testhandcuffs.position_changed", target.getDisplayName(),
                        Component.translatable(position.translation()));
                tell(target, "message.testhandcuffs.position_changed_target", Component.translatable(position.translation()));
            } else {
                tell(actor, "message.testhandcuffs.already_cuffed");
            }
            return;
        }

        CUFFS.put(targetId, new CuffBinding(actor.getUUID(), position));
        target.stopUsingItem();
        target.stopRiding();
        if (target.containerMenu != target.inventoryMenu) {
            target.closeContainer();
        }
        publishCuffs(target, position);
        Component localizedPosition = Component.translatable(position.translation());
        if (actor == target) {
            tell(actor, "message.testhandcuffs.self_cuffed");
            return;
        }
        tell(actor, "message.testhandcuffs.applied", target.getDisplayName(), localizedPosition);
        tell(target, "message.testhandcuffs.cuffed", actor.getDisplayName(), localizedPosition);
    }

    private static void useRope(ServerPlayer actor, ServerPlayer target) {
        UUID actorId = actor.getUUID();
        UUID targetId = target.getUUID();
        UUID heldCaptiveId = HELD_ROPES.get(actorId);

        if (heldCaptiveId == null) {
            if (!CUFFS.containsKey(targetId)) {
                tell(actor, "message.testhandcuffs.not_cuffed");
                return;
            }
            if (isRopeBusy(actorId) || isRopeBusy(targetId)) {
                tell(actor, "message.testhandcuffs.busy");
                return;
            }

            RopeLink link = new RopeLink(actorId, targetId);
            addRope(link);
            HELD_ROPES.put(actorId, targetId);
            publishRope(actor, target, link);
            tell(actor, "message.testhandcuffs.rope_held", target.getDisplayName());
            tell(target, "message.testhandcuffs.rope_taken", actor.getDisplayName());
            return;
        }

        RopeLink heldLink = ROPES_BY_CARRIER.get(actorId);
        ServerPlayer first = actor.server.getPlayerList().getPlayer(heldCaptiveId);
        if (first == null || heldLink == null || !heldLink.captive.equals(heldCaptiveId)) {
            HELD_ROPES.remove(actorId);
            tell(actor, "message.testhandcuffs.link_ended");
            return;
        }

        if (targetId.equals(heldCaptiveId)) {
            removeRope(actor.server, heldLink, true);
            tell(actor, "message.testhandcuffs.rope_released");
            return;
        }

        if (isRopeBusy(targetId)) {
            tell(actor, "message.testhandcuffs.busy");
            return;
        }

        removeRope(actor.server, heldLink, false);
        RopeLink pairedPlayers = new RopeLink(first.getUUID(), targetId);
        addRope(pairedPlayers);
        publishRope(first, target, pairedPlayers);

        Component firstName = first.getDisplayName();
        Component secondName = target.getDisplayName();
        tell(actor, "message.testhandcuffs.rope_linked", firstName, secondName);
        tell(first, "message.testhandcuffs.rope_linked", firstName, secondName);
        tell(target, "message.testhandcuffs.rope_linked", firstName, secondName);
    }

    static void useKey(ServerPlayer actor, ServerPlayer target) {
        UUID targetId = target.getUUID();
        CuffBinding binding = CUFFS.remove(targetId);
        if (binding != null) {
            CuffNetwork.broadcastCuff(target, CuffNetwork.CuffState.cleared(targetId));
            ServerPlayer cuffer = actor.server.getPlayerList().getPlayer(binding.cuffer());
            if (cuffer != null && !cuffer.equals(actor)) {
                tell(cuffer, "message.testhandcuffs.link_ended");
            }

            cancelHeldRopesFor(actor.server, targetId);
            removeRopesForPlayer(actor.server, targetId, true);
            tell(target, "message.testhandcuffs.released");
            if (actor != target) {
                tell(actor, "message.testhandcuffs.unlocked", target.getDisplayName());
            }
            return;
        }

        RopeLink rope = ropeFor(targetId);
        if (rope != null) {
            removeRope(actor.server, rope, true);
            tell(actor, "message.testhandcuffs.rope_unbound", target.getDisplayName());
        } else {
            tell(actor, "message.testhandcuffs.not_cuffed");
        }
    }

    static void tick(MinecraftServer server) {
        for (RopeLink link : List.copyOf(ROPES_BY_CAPTIVE.values())) {
            ServerPlayer carrier = server.getPlayerList().getPlayer(link.carrier);
            ServerPlayer captive = server.getPlayerList().getPlayer(link.captive);
            if (!eligible(carrier) || !eligible(captive) || carrier.level() != captive.level()) {
                removeRope(server, link, true);
                continue;
            }

            Vec3 offset = carrier.position().subtract(captive.position());
            double distance = offset.length();
            link.overLimitTicks = distance > CORRECTION_DISTANCE ? link.overLimitTicks + 1 : 0;
            if (distance > SNAP_DISTANCE || link.overLimitTicks >= MAX_TICKS_OVER_LIMIT) {
                removeRope(server, link, true);
                continue;
            }

            if (distance > SLACK) {
                pull(link, captive, offset.scale(1.0 / distance), distance, server.getTickCount());
            }
        }
    }

    private static void pull(RopeLink link, ServerPlayer captive, Vec3 direction, double distance, int tick) {
        if (distance > CORRECTION_DISTANCE && tick - link.lastCorrection >= CORRECTION_INTERVAL) {
            Vec3 from = captive.position();
            Vec3 correction = direction.scale(Math.min(distance - SLACK, 1.75));
            captive.move(MoverType.SELF, correction);
            if (!from.equals(captive.position())) {
                link.lastCorrection = tick;
                captive.connection.teleport(captive.getX(), captive.getY(), captive.getZ(), captive.getYRot(), captive.getXRot());
            }
        }

        double speed = Math.min(0.65, (distance - SLACK) * 0.21);
        Vec3 velocity = captive.getDeltaMovement();
        double alongRope = velocity.dot(direction);
        Vec3 motion = velocity.add(direction.scale(Math.max(0, speed - alongRope)));
        captive.setDeltaMovement(motion);
        captive.hurtMarked = true;
    }

    static void startTracking(ServerPlayer viewer, ServerPlayer tracked) {
        UUID trackedId = tracked.getUUID();
        CuffBinding cuff = CUFFS.get(trackedId);
        if (cuff != null) {
            CuffNetwork.send(viewer, new CuffNetwork.CuffState(trackedId, true, cuff.position()));
        }

        RopeLink rope = ropeFor(trackedId);
        if (rope != null) {
            ServerPlayer carrier = viewer.server.getPlayerList().getPlayer(rope.carrier);
            if (carrier != null) {
                CuffNetwork.send(viewer, rope.state(carrier));
            }
        }
    }

    static void stopTracking(ServerPlayer viewer, ServerPlayer tracked) {
        UUID trackedId = tracked.getUUID();
        if (CUFFS.containsKey(trackedId)) {
            CuffNetwork.send(viewer, CuffNetwork.CuffState.cleared(trackedId));
        }
        RopeLink rope = ropeFor(trackedId);
        if (rope != null) {
            CuffNetwork.send(viewer, CuffNetwork.RopeState.cleared(rope.captive));
        }
    }

    static void leave(ServerPlayer player) {
        MinecraftServer server = player.server;
        UUID playerId = player.getUUID();
        for (Map.Entry<UUID, CuffBinding> entry : List.copyOf(CUFFS.entrySet())) {
            if (entry.getKey().equals(playerId) || entry.getValue().cuffer().equals(playerId)) {
                releaseCuffs(server, entry.getKey());
            }
        }
        cancelHeldRopesFor(server, playerId);
        removeRopesForPlayer(server, playerId, true);
    }

    static void clear() {
        CUFFS.clear();
        ROPES_BY_CAPTIVE.clear();
        ROPES_BY_CARRIER.clear();
        HELD_ROPES.clear();
    }

    private static void releaseCuffs(MinecraftServer server, UUID captiveId) {
        CuffBinding binding = CUFFS.remove(captiveId);
        if (binding == null) {
            return;
        }

        ServerPlayer captive = server.getPlayerList().getPlayer(captiveId);
        if (captive != null) {
            CuffNetwork.broadcastCuff(captive, CuffNetwork.CuffState.cleared(captiveId));
            tell(captive, "message.testhandcuffs.released");
        }
        ServerPlayer cuffer = server.getPlayerList().getPlayer(binding.cuffer());
        if (cuffer != null) {
            tell(cuffer, "message.testhandcuffs.link_ended");
        }

        cancelHeldRopesFor(server, captiveId);
        removeRopesForPlayer(server, captiveId, true);
    }

    private static void cancelHeldRopesFor(MinecraftServer server, UUID playerId) {
        for (Map.Entry<UUID, UUID> entry : List.copyOf(HELD_ROPES.entrySet())) {
            if (!entry.getKey().equals(playerId) && !entry.getValue().equals(playerId)) {
                continue;
            }
            HELD_ROPES.remove(entry.getKey());
            RopeLink link = ROPES_BY_CARRIER.get(entry.getKey());
            if (link != null && link.captive.equals(entry.getValue())) {
                removeRope(server, link, true);
            }
        }
    }

    private static void removeRopesForPlayer(MinecraftServer server, UUID playerId, boolean notify) {
        RopeLink carrierLink = ROPES_BY_CARRIER.get(playerId);
        if (carrierLink != null) {
            removeRope(server, carrierLink, notify);
        }
        RopeLink captiveLink = ROPES_BY_CAPTIVE.get(playerId);
        if (captiveLink != null) {
            removeRope(server, captiveLink, notify);
        }
    }

    private static void removeRope(MinecraftServer server, RopeLink link, boolean notify) {
        ROPES_BY_CARRIER.remove(link.carrier, link);
        ROPES_BY_CAPTIVE.remove(link.captive, link);
        if (link.captive.equals(HELD_ROPES.get(link.carrier))) {
            HELD_ROPES.remove(link.carrier);
        }

        ServerPlayer carrier = server.getPlayerList().getPlayer(link.carrier);
        ServerPlayer captive = server.getPlayerList().getPlayer(link.captive);
        CuffNetwork.broadcastRope(carrier, captive, CuffNetwork.RopeState.cleared(link.captive));
        if (notify) {
            if (carrier != null) {
                tell(carrier, "message.testhandcuffs.link_ended");
            }
            if (captive != null) {
                tell(captive, "message.testhandcuffs.link_ended");
            }
        }
    }

    private static void addRope(RopeLink link) {
        ROPES_BY_CARRIER.put(link.carrier, link);
        ROPES_BY_CAPTIVE.put(link.captive, link);
    }

    private static boolean isRopeBusy(UUID player) {
        return ROPES_BY_CARRIER.containsKey(player) || ROPES_BY_CAPTIVE.containsKey(player);
    }

    private static RopeLink ropeFor(UUID player) {
        RopeLink rope = ROPES_BY_CAPTIVE.get(player);
        return rope != null ? rope : ROPES_BY_CARRIER.get(player);
    }

    private static void publishCuffs(ServerPlayer captive, CuffPosition position) {
        CuffNetwork.broadcastCuff(captive,
                new CuffNetwork.CuffState(captive.getUUID(), true, position));
    }

    private static void publishRope(ServerPlayer carrier, ServerPlayer captive, RopeLink link) {
        CuffNetwork.broadcastRope(carrier, captive, link.state(carrier));
    }

    private static boolean eligible(ServerPlayer player) {
        return player != null && player.isAlive() && !player.isRemoved() && !player.isSpectator();
    }

    private static void tell(ServerPlayer player, String key, Object... args) {
        player.displayClientMessage(Component.translatable(key, args), true);
    }

    private record CuffBinding(UUID cuffer, CuffPosition position) {}

    private static final class RopeLink {
        private final UUID carrier;
        private final UUID captive;
        private int lastCorrection = -CORRECTION_INTERVAL;
        private int overLimitTicks;

        private RopeLink(UUID carrier, UUID captive) {
            this.carrier = carrier;
            this.captive = captive;
        }

        private CuffNetwork.RopeState state(ServerPlayer carrierPlayer) {
            return CuffNetwork.RopeState.active(captive, carrier, carrierPlayer.getId());
        }
    }
}
