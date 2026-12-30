package gw;

import net.minecraft.client.gui.GuiGraphics;
import net.minecraft.client.gui.components.Button;
import net.minecraft.client.gui.components.EditBox;
import net.minecraft.client.gui.screens.ChatScreen;
import net.minecraft.client.gui.screens.Screen;
import net.minecraft.client.resources.sounds.SimpleSoundInstance;
import net.minecraft.network.chat.Component;
import net.minecraft.sounds.SoundEvent;
import net.minecraft.sounds.SoundEvents;
import java.util.*;

public class GiveawayScreen extends Screen {
    private static final String[] GAMES = {"Spin Reel", "Last Standing", "Donut Race"};
    private static final int[] COLORS = {0xFFFF6FB5, 0xFF5BE7FF, 0xFFFFD45B, 0xFF8CFF7A, 0xFFB98CFF, 0xFFFF8A5B};
    private final Random random = new Random();
    private final List<String> players = new ArrayList<>();
    private final double[] race = new double[6];
    private int game = -1, ticks, target;
    private String winner;
    private int left, top;

    GiveawayScreen() { super(Component.literal("Donut Giveaway")); }

    @Override public boolean isPauseScreen() { return false; }

    private void button(String label, int x, int y, int w, Runnable action) {
        addRenderableWidget(Button.builder(Component.literal(label), b -> action.run()).bounds(x, y, w, 20).build());
    }

    private EditBox box(int x, int w, String value, java.util.function.Consumer<String> save) {
        EditBox b = new EditBox(font, x, top + 34, w, 18, Component.empty());
        b.setValue(value);
        b.setResponder(save);
        return addRenderableWidget(b);
    }

    @Override protected void init() {
        left = width / 2 - 150;
        top = Math.max(4, height / 2 - 115);
        box(left + 10, 100, Mod.channel, v -> Mod.channel = v);
        button("Connect", left + 114, top + 33, 60, () -> Mod.chat.connect(Mod.channel));
        box(left + 220, 70, Mod.amount, v -> Mod.amount = v);
        button("Open / Close", left + 10, top + 58, 100, () -> { if (!busy()) { reset(); Mod.open = !Mod.open; } });
        button("Clear", left + 114, top + 58, 60, () -> { if (!busy()) { Mod.entries.clear(); reset(); } });
        for (int i = 0; i < GAMES.length; i++) {
            int g = i;
            button(GAMES[i], left + 10 + i * 95, top + 182, 90, () -> start(g));
        }
        button("Pay winner", left + 100, top + 206, 100, () -> {
            if (winner != null && Mod.amount.matches("\\d+(\\.\\d+)?[kKmMbB]?"))
                // Only fills the chat box. You press Enter yourself.
                minecraft.setScreen(new ChatScreen("/pay " + winner + " " + Mod.amount, false));
        });
    }

    private boolean busy() { return game >= 0 && winner == null; }

    private void reset() { game = -1; winner = null; players.clear(); }

    private void start(int g) {
        if (busy() || Mod.entries.isEmpty()) return;
        reset();
        Mod.open = false;
        players.addAll(Mod.entries.values());
        Collections.shuffle(players, random);
        game = g;
        ticks = 0;
        Arrays.fill(race, 0);
        target = random.nextInt(players.size());
        // Race shows up to 6 names, drawn at random from everyone
        if (g == 2 && players.size() > 6) players.subList(6, players.size()).clear();
    }

    private void play(SoundEvent s, float pitch) {
        minecraft.getSoundManager().play(SimpleSoundInstance.forUI(s, pitch));
    }

    private void win(String name) {
        winner = name;
        play(SoundEvents.UI_TOAST_CHALLENGE_COMPLETE, 1f);
    }

    /** Reel position in cards, easing out onto the target. */
    private double reel(float t) {
        double p = Math.min(1, t / 140.0);
        return (players.size() * 6 + target) * (1 - Math.pow(1 - p, 3));
    }

    @Override public void tick() {
        if (!busy()) return;
        ticks++;
        if (game == 0) {
            if ((int) reel(ticks) != (int) reel(ticks - 1)) play(SoundEvents.NOTE_BLOCK_HAT.value(), 1.4f);
            if (ticks >= 140) win(players.get(target));
        } else if (game == 1) {
            // Speeds through big crowds, slows for the finale
            if (players.size() > 1 && ticks % (players.size() > 6 ? 2 : 20) == 0) {
                players.remove(random.nextInt(players.size()));
                play(SoundEvents.NOTE_BLOCK_BASS.value(), 1f);
            }
            if (players.size() == 1) win(players.get(0));
        } else {
            List<Integer> done = new ArrayList<>();
            for (int i = 0; i < players.size(); i++) {
                race[i] += random.nextDouble() * 0.02;
                if (race[i] >= 1) done.add(i);
            }
            if (!done.isEmpty()) win(players.get(done.get(random.nextInt(done.size()))));
        }
    }

    @Override public void render(GuiGraphics g, int mx, int my, float delta) {
        g.fill(left - 2, top - 2, left + 302, top + 232, COLORS[(int) (System.currentTimeMillis() / 400 % COLORS.length)]);
        g.fillGradient(left, top, left + 300, top + 230, 0xFF24103A, 0xFF0C0C1C);
        g.drawCenteredString(font, "✦ DONUT GIVEAWAY ✦", left + 150, top + 8, 0xFFFF6FB5);
        g.drawCenteredString(font, Mod.chat.status, left + 150, top + 20, 0xFFAAAAAA);
        g.drawString(font, "Prize $", left + 180, top + 39, 0xFF8CFF7A, true);
        g.drawString(font, (Mod.open ? "OPEN: type !join name" : "CLOSED") + "  (" + Mod.entries.size() + ")",
            left + 180, top + 64, Mod.open ? 0xFF8CFF7A : 0xFFFF6B6B, true);
        g.fill(left + 10, top + 84, left + 290, top + 178, 0x80000000);
        drawStage(g, delta);
        super.render(g, mx, my, delta);
    }

    private void drawStage(GuiGraphics g, float delta) {
        int cx = left + 150;
        if (game < 0) {
            List<String> names = new ArrayList<>(Mod.entries.values());
            int first = Math.max(0, names.size() - 24);
            for (int i = first; i < names.size(); i++) grid(g, names.get(i), i - first);
            if (names.isEmpty()) g.drawCenteredString(font, "Waiting for chat...", cx, top + 126, 0xFFFFFFFF);
        } else if (winner != null) {
            g.drawCenteredString(font, "★ WINNER ★", cx, top + 108, 0xFFFFD45B);
            g.drawCenteredString(font, winner, cx, top + 126, COLORS[(int) (System.currentTimeMillis() / 150 % COLORS.length)]);
            g.drawCenteredString(font, "$" + Mod.amount, cx, top + 144, 0xFF8CFF7A);
        } else if (game == 0) {
            double pos = reel(ticks + delta - 1 < 0 ? 0 : ticks + delta - 1);
            g.enableScissor(left + 10, top + 84, left + 290, top + 178);
            for (int k = -2; k <= 2; k++) {
                int i = (int) Math.floor(pos) + k;
                int x = cx + (int) ((i - pos) * 100);
                int n = Math.floorMod(i, players.size());
                g.fill(x - 47, top + 110, x + 47, top + 150, COLORS[n % COLORS.length]);
                g.fill(x - 45, top + 112, x + 45, top + 148, 0xFF14142A);
                g.drawCenteredString(font, players.get(n), x, top + 126, 0xFFFFFFFF);
            }
            g.disableScissor();
            g.fill(cx - 1, top + 100, cx + 1, top + 160, 0xFFFFFFFF);
        } else if (game == 1) {
            for (int i = 0; i < Math.min(24, players.size()); i++) grid(g, players.get(i), i);
            g.drawString(font, players.size() + " left", left + 14, top + 166, 0xFFFFD45B, true);
        } else {
            for (int i = 0; i < players.size(); i++) {
                int y = top + 87 + i * 15;
                g.drawString(font, players.get(i), left + 14, y + 2, 0xFFFFFFFF, true);
                int x = left + 120 + (int) (Math.min(1, race[i]) * 155);
                g.fill(left + 120, y + 5, x, y + 7, 0x60FFFFFF);
                g.fill(x, y, x + 12, y + 12, COLORS[i]);
                g.fill(x + 4, y + 4, x + 8, y + 8, 0xFF14142A);
            }
            g.fill(left + 287, top + 86, left + 289, top + 176, 0xFFFFFFFF);
        }
    }

    private void grid(GuiGraphics g, String name, int i) {
        g.drawCenteredString(font, name, left + 57 + (i % 3) * 93, top + 88 + (i / 3) * 11, COLORS[i % COLORS.length]);
    }
}
