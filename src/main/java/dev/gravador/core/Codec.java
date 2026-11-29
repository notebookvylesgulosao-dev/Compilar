package dev.gravador.core;

import org.lwjgl.system.MemoryUtil;

import java.io.IOException;

/** Um codificador AMediaCodec e sua trilha no MP4. */
final class Codec {
    static final int END_OF_STREAM = 4;
    private static final int CODEC_CONFIG = 2;

    private final Ndk ndk;
    private final Muxer muxer;
    private final long handle;
    private final long info = MemoryUtil.nmemCalloc(1, 32);
    private final long size = MemoryUtil.nmemCalloc(1, 8);
    private int track = -1;
    boolean finished;

    Codec(Ndk ndk, Muxer muxer, String mime, long format) throws IOException {
        this.ndk = ndk;
        this.muxer = muxer;
        handle = ndk.call("AMediaCodec_createEncoderByType", ndk.string(mime));
        if (handle == 0) throw new IOException("Codificador indisponível: " + mime);
        check("configure " + mime, ndk.callInt("AMediaCodec_configure", handle, format, 0L, 0L, 1));
        check("start " + mime, ndk.callInt("AMediaCodec_start", handle));
        ndk.call("AMediaFormat_delete", format);
    }

    private static void check(String what, int status) throws IOException {
        if (status != 0) throw new IOException(what + " falhou: " + status);
    }

    /** Lê um inteiro do formato de entrada (alinhamento exigido pelo aparelho). */
    int inputValue(String key, int fallback) {
        long format = ndk.call("AMediaCodec_getInputFormat", handle);
        if (format == 0) return fallback;
        MemoryUtil.memPutInt(size, 0);
        boolean found = (ndk.callInt("AMediaFormat_getInt32", format, ndk.string(key), size) & 0xFF) != 0;
        int value = MemoryUtil.memGetInt(size);
        ndk.call("AMediaFormat_delete", format);
        return found && value > 0 ? value : fallback;
    }

    interface Filler {
        /** Escreve em address e devolve o número de bytes. */
        int fill(long address, int capacity);
    }

    void feed(Filler filler, long timeUs, int flags) throws IOException {
        long deadline = System.nanoTime() + 5_000_000_000L;
        long index;
        while ((index = ndk.call("AMediaCodec_dequeueInputBuffer", handle, 10_000L)) < 0) {
            drain();
            if (System.nanoTime() > deadline) throw new IOException("Codificador parou de aceitar dados");
        }
        long buffer = ndk.call("AMediaCodec_getInputBuffer", handle, index, size);
        int length = filler.fill(buffer, (int) MemoryUtil.memGetLong(size));
        check("queueInputBuffer", ndk.callInt("AMediaCodec_queueInputBuffer",
                handle, index, 0L, (long) length, timeUs, flags));
    }

    /** Move os dados já codificados para o MP4. */
    void drain() throws IOException {
        while (!finished) {
            long index = ndk.call("AMediaCodec_dequeueOutputBuffer", handle, info, 0L);
            if (index == -2) { // formato de saída definido
                long format = ndk.call("AMediaCodec_getOutputFormat", handle);
                track = muxer.addTrack(format);
                ndk.call("AMediaFormat_delete", format);
                continue;
            }
            if (index == -3) continue;
            if (index < 0) return;
            int length = MemoryUtil.memGetInt(info + 4);
            int flags = MemoryUtil.memGetInt(info + 16);
            if (length > 0 && (flags & CODEC_CONFIG) == 0) {
                if (!muxer.started()) {
                    muxer.hold(track, ndk.call("AMediaCodec_getOutputBuffer", handle, index, size), info);
                } else {
                    muxer.write(track, ndk.call("AMediaCodec_getOutputBuffer", handle, index, size), info);
                }
            }
            ndk.call("AMediaCodec_releaseOutputBuffer", handle, index, 0);
            if ((flags & END_OF_STREAM) != 0) finished = true;
        }
    }

    void close() {
        ndk.call("AMediaCodec_stop", handle);
        ndk.call("AMediaCodec_delete", handle);
        MemoryUtil.nmemFree(info);
        MemoryUtil.nmemFree(size);
    }
}
