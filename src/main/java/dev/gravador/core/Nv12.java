package dev.gravador.core;

import java.util.stream.IntStream;

/** RGBA (de baixo para cima) para NV12 BT.709 em faixa limitada. */
final class Nv12 {
    private Nv12() {}

    static void convert(byte[] rgba, byte[] out, int width, int height, int stride, int sliceHeight) {
        int uvStart = stride * sliceHeight;
        IntStream.range(0, height / 2).parallel().forEach(pair -> {
            for (int dy = 0; dy < 2; dy++) {
                int y = pair * 2 + dy;
                int src = (height - 1 - y) * width * 4;
                int dst = y * stride;
                for (int x = 0; x < width; x++, src += 4) {
                    int r = rgba[src] & 255, g = rgba[src + 1] & 255, b = rgba[src + 2] & 255;
                    out[dst + x] = (byte) (((47 * r + 157 * g + 16 * b + 128) >> 8) + 16);
                    if (dy == 0 && (x & 1) == 0) {
                        int uv = uvStart + pair * stride + x;
                        out[uv] = (byte) (((-26 * r - 86 * g + 112 * b + 128) >> 8) + 128);
                        out[uv + 1] = (byte) (((112 * r - 102 * g - 10 * b + 128) >> 8) + 128);
                    }
                }
            }
        });
    }
}
