package gw;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandManager;
import net.fabricmc.fabric.api.client.command.v2.ClientCommandRegistrationCallback;
import net.fabricmc.fabric.api.client.event.lifecycle.v1.ClientTickEvents;
import com.mojang.blaze3d.platform.InputConstants;
import org.lwjgl.glfw.GLFW;
import java.util.*;

public class Mod implements ClientModInitializer {
    /** Twitch user -> Minecraft name. Only touched on the game thread. */
    static final Map<String, String> entries = new LinkedHashMap<>();
    static boolean open = false;
    static String channel = "", amount = "100k";
    static final TwitchChat chat = new TwitchChat();
    private boolean showMenu, shiftWasDown;

    static void join(String user, String name) {
        if (!open) return;
        for (var e : entries.entrySet())
            if (e.getValue().equalsIgnoreCase(name) && !e.getKey().equals(user)) return;
        entries.put(user, name);
    }

    @Override public void onInitializeClient() {
        ClientCommandRegistrationCallback.EVENT.register((d, a) ->
            d.register(ClientCommandManager.literal("giveaway").executes(c -> { showMenu = true; return 1; })));
        ClientTickEvents.END_CLIENT_TICK.register(mc -> {
            // Opens once per press, and only when no other screen is open
            boolean shift = InputConstants.isKeyDown(mc.getWindow(), GLFW.GLFW_KEY_LEFT_SHIFT);
            if (shift && !shiftWasDown && mc.screen == null && mc.player != null) showMenu = true;
            shiftWasDown = shift;
            if (showMenu) { showMenu = false; mc.setScreen(new GiveawayScreen()); }
        });
    }
}
