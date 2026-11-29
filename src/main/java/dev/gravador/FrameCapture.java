package dev.gravador;

import com.mojang.blaze3d.platform.GlStateManager;
import dev.gravador.core.Cursor;
import dev.gravador.core.VideoEncoder;
import net.minecraft.client.MinecraftClient;
import net.minecraft.client.util.Window;
import org.lwjgl.opengl.GL11;
import org.lwjgl.opengl.GL15;
import org.lwjgl.opengl.GL21;
import org.lwjgl.opengl.GL30;

import java.nio.ByteBuffer;

/**
 * Copia a imagem final da janela (mundo, HUD, telas e notificações) para um framebuffer
 * do tamanho do vídeo e a lê de forma assíncrona com PBOs. Só na thread de renderização.
 */
final class FrameCapture {
    private static final int RING = 3;

    private final int width;
    private final int height;
    private final VideoEncoder encoder;
    private final int fbo;
    private final int renderbuffer;
    private final int[] pbo = new int[RING];
    private final Pending[] pending = new Pending[RING];
    private int next;

    private record Pending(long index, boolean cursor, int cursorX, int cursorY, int cursorScale) {}

    FrameCapture(int width, int height, VideoEncoder encoder) {
        this.width = width;
        this.height = height;
        this.encoder = encoder;

        renderbuffer = GL30.glGenRenderbuffers();
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, renderbuffer);
        GL30.glRenderbufferStorage(GL30.GL_RENDERBUFFER, GL11.GL_RGBA8, width, height);
        GL30.glBindRenderbuffer(GL30.GL_RENDERBUFFER, 0);

        fbo = GL30.glGenFramebuffers();
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, fbo);
        GL30.glFramebufferRenderbuffer(GL30.GL_FRAMEBUFFER, GL30.GL_COLOR_ATTACHMENT0,
                GL30.GL_RENDERBUFFER, renderbuffer);
        int status = GL30.glCheckFramebufferStatus(GL30.GL_FRAMEBUFFER);
        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        if (status != GL30.GL_FRAMEBUFFER_COMPLETE) {
            GL30.glDeleteFramebuffers(fbo);
            GL30.glDeleteRenderbuffers(renderbuffer);
            throw new IllegalStateException("Framebuffer incompleto: " + status);
        }

        int previous = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        for (int i = 0; i < RING; i++) {
            pbo[i] = GL15.glGenBuffers();
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbo[i]);
            GL15.glBufferData(GL21.GL_PIXEL_PACK_BUFFER, width * (long) height * 4, GL15.GL_STREAM_READ);
        }
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, previous);
    }

    /** @return false se nada foi capturado (janela minimizada); o tempo do jogo não avança nesse caso */
    boolean capture(MinecraftClient client, long index) {
        Window window = client.getWindow();
        int srcW = window.getFramebufferWidth();
        int srcH = window.getFramebufferHeight();
        if (srcW <= 0 || srcH <= 0) return false; // janela minimizada

        // Mantém a proporção; barras pretas se a janela não for 16:9 ou for redimensionada
        double scale = Math.min(width / (double) srcW, height / (double) srcH);
        int dstW = (int) Math.round(srcW * scale);
        int dstH = (int) Math.round(srcH * scale);
        int dstX = (width - dstW) / 2;
        int dstY = (height - dstH) / 2;

        int previousPbo = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        collect(next);

        boolean scissor = GL11.glIsEnabled(GL11.GL_SCISSOR_TEST);
        if (scissor) GlStateManager._disableScissorTest();

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, 0);
        GlStateManager._glBindFramebuffer(GL30.GL_DRAW_FRAMEBUFFER, fbo);
        float[] clear = new float[4];
        GL11.glGetFloatv(GL11.GL_COLOR_CLEAR_VALUE, clear);
        GL11.glClearColor(0, 0, 0, 1);
        GL11.glClear(GL11.GL_COLOR_BUFFER_BIT);
        GL11.glClearColor(clear[0], clear[1], clear[2], clear[3]);
        GL30.glBlitFramebuffer(0, 0, srcW, srcH, dstX, dstY, dstX + dstW, dstY + dstH,
                GL11.GL_COLOR_BUFFER_BIT, GL11.GL_LINEAR);

        GlStateManager._glBindFramebuffer(GL30.GL_READ_FRAMEBUFFER, fbo);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbo[next]);
        GL11.glPixelStorei(GL11.GL_PACK_ALIGNMENT, 4);
        GL11.glPixelStorei(GL11.GL_PACK_ROW_LENGTH, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_ROWS, 0);
        GL11.glPixelStorei(GL11.GL_PACK_SKIP_PIXELS, 0);
        GL11.glReadPixels(0, 0, width, height, GL11.GL_RGBA, GL11.GL_UNSIGNED_BYTE, 0L);

        GlStateManager._glBindFramebuffer(GL30.GL_FRAMEBUFFER, 0);
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, previousPbo);
        if (scissor) GlStateManager._enableScissorTest();

        boolean cursor = !client.mouse.isCursorLocked() && client.isWindowFocused();
        double toFbX = srcW / (double) Math.max(1, window.getWidth());
        double toFbY = srcH / (double) Math.max(1, window.getHeight());
        int cx = (int) (dstX + client.mouse.getX() * toFbX * scale);
        int cy = (int) (height - dstY - dstH + client.mouse.getY() * toFbY * scale);
        pending[next] = new Pending(index, cursor, cx, cy, Math.max(1, height / 720));
        next = (next + 1) % RING;
        return true;
    }

    private void collect(int slot) {
        Pending frame = pending[slot];
        if (frame == null) return;
        pending[slot] = null;
        byte[] pixels = encoder.awaitBuffer(); // codificador atrasado: espera, nunca descarta o quadro
        GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, pbo[slot]);
        ByteBuffer mapped = GL15.glMapBuffer(GL21.GL_PIXEL_PACK_BUFFER, GL15.GL_READ_ONLY);
        if (mapped == null) throw new IllegalStateException("Falha ao ler o quadro da GPU");
        mapped.get(pixels);
        GL15.glUnmapBuffer(GL21.GL_PIXEL_PACK_BUFFER);
        if (frame.cursor()) {
            Cursor.draw(pixels, width, height, frame.cursorX(), frame.cursorY(), frame.cursorScale());
        }
        encoder.submit(pixels, frame.index());
    }

    /** Entrega os quadros ainda na GPU e libera os recursos. */
    void close() {
        int previous = GL11.glGetInteger(GL21.GL_PIXEL_PACK_BUFFER_BINDING);
        try {
            for (int i = 0; i < RING; i++) collect((next + i) % RING);
        } finally {
            GL15.glBindBuffer(GL21.GL_PIXEL_PACK_BUFFER, previous);
            for (int id : pbo) GL15.glDeleteBuffers(id);
            GL30.glDeleteFramebuffers(fbo);
            GL30.glDeleteRenderbuffers(renderbuffer);
        }
    }
}
