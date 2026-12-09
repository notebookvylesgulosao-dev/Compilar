package dev.nyan;

import net.minecraft.client.MinecraftClient;
import net.minecraft.client.gui.DrawContext;

/** Formas arredondadas e ícones em pixel art. */
final class Draw {
    static void round(DrawContext c, int x, int y, int w, int h, int r, int color) {
        for (int i = 0; i < r; i++) {
            double d = r - i - 0.5;
            int in = (int) Math.round(r - Math.sqrt(r * r - d * d));
            c.fill(x + in, y + i, x + w - in, y + i + 1, color);
            c.fill(x + in, y + h - i - 1, x + w - in, y + h - i, color);
        }
        c.fill(x, y + r, x + w, y + h - r, color);
    }

    static void box(DrawContext c, int x, int y, int w, int h, int r, int fill, int border) {
        round(c, x, y, w, h, r, border);
        round(c, x + 1, y + 1, w - 2, h - 2, r - 1, fill);
    }

    static void text(DrawContext c, String s, float x, float y, float scale, int color) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(scale, scale);
        c.drawText(MinecraftClient.getInstance().textRenderer, s, 0, 0, color, false);
        c.getMatrices().popMatrix();
    }

    // Ordem: bots, combat, visuals, movement, misc, profiles, settings, play, star, clock, info, logo
    static final String[][] ICONS = {
        {"....#....", "....#....", ".#######.", "##.....##", "##.#.#.##", "##.....##", "##.###.##", ".#######.", "........."},
        {"##.....##", "###...###", ".###.###.", "..#####..", "...###...", "..#####..", "#####.###", ".##...##.", "#.#...#.#"},
        {"#########", "#.......#", "#.......#", "#.......#", "#.......#", "#########", "...###...", "..#####..", "........."},
        {".....##..", ".....##..", "..####...", ".#.###.#.", "...##.##.", "...###...", "..##.##..", ".##...#..", "##....##."},
        {"...###...", ".#.###.#.", ".#######.", "###...###", "###...###", "###...###", ".#######.", ".#.###.#.", "...###..."},
        {".........", "####.....", "#...#####", "#.......#", "#.......#", "#.......#", "#.......#", "#########", "........."},
        {"..##.....", "#########", "..##.....", ".....##..", "#########", ".....##..", "...##....", "#########", "...##...."},
        {".##......", ".####....", ".######..", ".########", ".########", ".######..", ".####....", ".##......", "........."},
        {"....#....", "....#....", "...###...", "..#####..", "#########", "..#####..", "...###...", "....#....", "....#...."},
        {"..#####..", ".#.....#.", "#...#...#", "#...#...#", "#...###.#", "#.......#", "#.......#", ".#.....#.", "..#####.."},
        {"..#####..", ".###.###.", "#########", "###..####", "####.####", "####.####", "###...###", ".#######.", "..#####.."},
        {"#.......#", "##.....##", "###...###", "#########", "##.###.##", "##.###.##", "####.####", ".#######.", "..#####.."}
    };

    static void icon(DrawContext c, int id, float x, float y, float size, int color) {
        c.getMatrices().pushMatrix();
        c.getMatrices().translate(x, y);
        c.getMatrices().scale(size / 9, size / 9);
        // pixels vizinhos da mesma linha viram um único retângulo: mesmo desenho, muito menos elementos por frame
        for (int r = 0; r < 9; r++) {
            String row = ICONS[id][r];
            for (int k = 0; k < 9; k++) {
                if (row.charAt(k) != '#') continue;
                int start = k;
                while (k + 1 < 9 && row.charAt(k + 1) == '#') k++;
                c.fill(start, r, k + 1, r + 1, color);
            }
        }
        c.getMatrices().popMatrix();
    }
}
