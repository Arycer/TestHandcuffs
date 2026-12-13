package me.arycer.handcuffs.client;

import me.arycer.handcuffs.network.CuffNetwork;
import net.minecraft.client.Minecraft;
import net.minecraft.client.gui.screens.inventory.AbstractSignEditScreen;
import net.minecraft.client.gui.screens.inventory.BookEditScreen;
import net.minecraft.client.gui.screens.inventory.CreativeModeInventoryScreen;
import net.minecraft.client.gui.screens.inventory.InventoryScreen;
import net.minecraft.client.player.LocalPlayer;

import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

public final class ClientLinks {
    private static final Map<UUID, CuffNetwork.CuffState> CUFFS = new HashMap<>();
    private static final Map<UUID, CuffNetwork.RopeState> ROPES = new HashMap<>();

    private ClientLinks() {}

    static void accept(CuffNetwork.CuffState state) {
        if (state.active()) {
            CUFFS.put(state.captive(), state);
            Minecraft minecraft = Minecraft.getInstance();
            if (minecraft.player != null && state.captive().equals(minecraft.player.getUUID())) {
                minecraft.player.stopUsingItem();
                if (minecraft.screen instanceof InventoryScreen || minecraft.screen instanceof CreativeModeInventoryScreen
                        || minecraft.screen instanceof BookEditScreen || minecraft.screen instanceof AbstractSignEditScreen) {
                    minecraft.setScreen(null);
                }
                if (minecraft.gameMode != null) {
                    minecraft.gameMode.stopDestroyBlock();
                }
            }
        } else {
            CUFFS.remove(state.captive());
        }
    }

    static void accept(CuffNetwork.RopeState state) {
        if (state.active()) {
            ROPES.put(state.captive(), state);
        } else {
            ROPES.remove(state.captive());
        }
    }

    static void clear() {
        CUFFS.clear();
        ROPES.clear();
    }

    public static CuffNetwork.CuffState getCuffs(UUID player) {
        return CUFFS.get(player);
    }

    public static CuffNetwork.RopeState getRope(UUID captive) {
        return ROPES.get(captive);
    }

    static boolean isLocalPlayerCuffed() {
        LocalPlayer player = Minecraft.getInstance().player;
        return player != null && CUFFS.containsKey(player.getUUID());
    }
}
