package me.arycer.handcuffs.network;

import me.arycer.handcuffs.TestHandcuffs;
import me.arycer.handcuffs.cuff.CuffPosition;
import net.minecraft.network.FriendlyByteBuf;
import net.minecraft.server.level.ServerPlayer;
import net.minecraftforge.network.NetworkDirection;
import net.minecraftforge.network.NetworkRegistry;
import net.minecraftforge.network.PacketDistributor;
import net.minecraftforge.network.simple.SimpleChannel;

import java.util.UUID;
import java.util.function.Consumer;

public final class CuffNetwork {
    private static final String VERSION = "2";
    private static final SimpleChannel CHANNEL = NetworkRegistry.newSimpleChannel(TestHandcuffs.id("state"),
            () -> VERSION, VERSION::equals, VERSION::equals);
    private static Consumer<CuffState> cuffReceiver = state -> {};
    private static Consumer<RopeState> ropeReceiver = state -> {};

    private CuffNetwork() {}

    public static void register() {
        CHANNEL.messageBuilder(CuffState.class, 0, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(CuffState::write)
                .decoder(CuffState::read)
                .consumerMainThread((state, context) -> cuffReceiver.accept(state))
                .add();
        CHANNEL.messageBuilder(RopeState.class, 1, NetworkDirection.PLAY_TO_CLIENT)
                .encoder(RopeState::write)
                .decoder(RopeState::read)
                .consumerMainThread((state, context) -> ropeReceiver.accept(state))
                .add();
    }

    public static void setClientReceivers(Consumer<CuffState> cuff, Consumer<RopeState> rope) {
        cuffReceiver = cuff;
        ropeReceiver = rope;
    }

    public static void broadcastCuff(ServerPlayer captive, CuffState state) {
        CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> captive), state);
        send(captive, state);
    }

    public static void broadcastRope(ServerPlayer carrier, ServerPlayer captive, RopeState state) {
        if (carrier != null) {
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> carrier), state);
            send(carrier, state);
        }
        if (captive != null) {
            CHANNEL.send(PacketDistributor.TRACKING_ENTITY.with(() -> captive), state);
            send(captive, state);
        }
    }

    public static void send(ServerPlayer viewer, CuffState state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), state);
    }

    public static void send(ServerPlayer viewer, RopeState state) {
        CHANNEL.send(PacketDistributor.PLAYER.with(() -> viewer), state);
    }

    public record CuffState(UUID captive, boolean active, CuffPosition position) {
        public static CuffState cleared(UUID captive) {
            return new CuffState(captive, false, null);
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(captive);
            buffer.writeBoolean(active);
            if (active) {
                buffer.writeEnum(position);
            }
        }

        private static CuffState read(FriendlyByteBuf buffer) {
            UUID captive = buffer.readUUID();
            if (!buffer.readBoolean()) {
                return cleared(captive);
            }
            return new CuffState(captive, true, buffer.readEnum(CuffPosition.class));
        }
    }

    public record RopeState(UUID captive, boolean active, UUID carrier, int carrierId) {
        public static RopeState active(UUID captive, UUID carrier, int carrierId) {
            return new RopeState(captive, true, carrier, carrierId);
        }

        public static RopeState cleared(UUID captive) {
            return new RopeState(captive, false, null, 0);
        }

        private void write(FriendlyByteBuf buffer) {
            buffer.writeUUID(captive);
            buffer.writeBoolean(active);
            if (active) {
                buffer.writeUUID(carrier);
                buffer.writeVarInt(carrierId);
            }
        }

        private static RopeState read(FriendlyByteBuf buffer) {
            UUID captive = buffer.readUUID();
            if (!buffer.readBoolean()) {
                return cleared(captive);
            }
            return active(captive, buffer.readUUID(), buffer.readVarInt());
        }
    }
}
