package me.arycer.handcuffs.mixin;

import me.arycer.handcuffs.server.CuffLinks;
import net.minecraft.network.protocol.game.ServerboundPlayerActionPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.server.network.ServerGamePacketListenerImpl;
import org.spongepowered.asm.mixin.Final;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Shadow;
import org.spongepowered.asm.mixin.Unique;
import org.spongepowered.asm.mixin.injection.At;
import org.spongepowered.asm.mixin.injection.Inject;
import org.spongepowered.asm.mixin.injection.callback.CallbackInfo;

@Mixin(ServerGamePacketListenerImpl.class)
abstract class ServerGamePacketListenerMixin {
    @Shadow @Final private MinecraftServer server;
    @Shadow public ServerPlayer player;

    @Inject(method = "handlePlayerAction", at = @At("HEAD"), cancellable = true)
    private void testhandcuffs$guardHandActions(ServerboundPlayerActionPacket packet, CallbackInfo callback) {
        if (!testhandcuffs$blocked()) {
            return;
        }
        switch (packet.getAction()) {
            case DROP_ITEM, DROP_ALL_ITEMS, SWAP_ITEM_WITH_OFFHAND, RELEASE_USE_ITEM -> {
                player.containerMenu.sendAllDataToRemote();
                callback.cancel();
            }
            default -> {
                // Forge's block interaction events handle sequenced mining packets.
            }
        }
    }

    @Inject(method = {"handleContainerClick", "handleContainerButtonClick", "handlePlaceRecipe", "handleSetCreativeModeSlot", "handlePickItem"},
            at = @At("HEAD"), cancellable = true)
    private void testhandcuffs$guardInventory(CallbackInfo callback) {
        if (testhandcuffs$blocked()) {
            player.containerMenu.sendAllDataToRemote();
            callback.cancel();
        }
    }

    @Inject(method = {"updateBookContents", "signBook", "updateSignText"}, at = @At("HEAD"), cancellable = true)
    private void testhandcuffs$guardEditors(CallbackInfo callback) {
        // These commits run on the server thread after asynchronous text filtering.
        if (CuffLinks.isCuffed(player)) {
            callback.cancel();
        }
    }

    @Unique
    private boolean testhandcuffs$blocked() {
        // Vanilla reschedules these handlers on the server thread before they mutate state.
        return server.isSameThread() && CuffLinks.isCuffed(player);
    }
}
