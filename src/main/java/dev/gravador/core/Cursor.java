package dev.gravador.core;

/** O cursor do sistema não está no framebuffer; é desenhado sobre o quadro capturado. */
public final class Cursor {
    private static final String[] SHAPE = {
            "X", "XX", "X.X", "X..X", "X...X", "X....X", "X.....X", "X......X",
            "X.......X", "X........X", "X.....XXXXX", "X..X..X", "X.X X..X",
            "XX  X..X", "X    X..X", "     X..X", "      XX"
    };

    private Cursor() {}

    /** x, y: ponta da seta, com origem no canto superior esquerdo; buffer de baixo para cima. */
    public static void draw(byte[] rgba, int width, int height, int x, int y, int scale) {
        for (int row = 0; row < SHAPE.length * scale; row++) {
            String line = SHAPE[row / scale];
            for (int col = 0; col < line.length() * scale; col++) {
                char c = line.charAt(col / scale);
                int px = x + col;
                int py = y + row;
                if (c == ' ' || px < 0 || py < 0 || px >= width || py >= height) continue;
                int i = ((height - 1 - py) * width + px) * 4;
                byte v = c == 'X' ? 0 : (byte) 255;
                rgba[i] = v;
                rgba[i + 1] = v;
                rgba[i + 2] = v;
                rgba[i + 3] = (byte) 255;
            }
        }
    }
}
