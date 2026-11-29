package dev.gravador.core;

import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.file.Path;
import java.util.ArrayList;
import java.util.List;

/** AMediaMuxer com duas trilhas; começa quando vídeo e áudio informam o formato. */
final class Muxer {
    private record Held(int track, long data, long info) {}

    private final Ndk ndk;
    private final long file;
    private final long handle;
    private final List<Held> held = new ArrayList<>();
    private int tracks;
    private boolean started;

    Muxer(Ndk ndk, Path output) throws IOException {
        this.ndk = ndk;
        long path = MemoryUtil.memAddress(MemoryUtil.memUTF8(output.toString()));
        file = ndk.call("fopen", path, ndk.string("w+"));
        MemoryUtil.nmemFree(path);
        if (file == 0) throw new IOException("Não foi possível criar " + output);
        handle = ndk.call("AMediaMuxer_new", ndk.callInt("fileno", file), 0);
        if (handle == 0) throw new IOException("Falha ao criar o MP4");
    }

    boolean started() {
        return started;
    }

    int addTrack(long format) throws IOException {
        int track = (int) ndk.call("AMediaMuxer_addTrack", handle, format);
        if (track < 0) throw new IOException("addTrack: " + track);
        if (++tracks == 2) {
            int status = ndk.callInt("AMediaMuxer_start", handle);
            if (status != 0) throw new IOException("AMediaMuxer_start: " + status);
            started = true;
            for (Held h : held) {
                write(h.track, h.data, h.info);
                MemoryUtil.nmemFree(h.data);
                MemoryUtil.nmemFree(h.info);
            }
            held.clear();
        }
        return track;
    }

    /** Guarda uma cópia da amostra produzida antes de o muxer iniciar. */
    void hold(int track, long buffer, long info) {
        int offset = MemoryUtil.memGetInt(info);
        int length = MemoryUtil.memGetInt(info + 4);
        long data = MemoryUtil.nmemAlloc(length);
        MemoryUtil.memCopy(buffer + offset, data, length);
        long copy = MemoryUtil.nmemAlloc(32);
        MemoryUtil.memCopy(info, copy, 24);
        MemoryUtil.memPutInt(copy, 0);
        held.add(new Held(track, data, copy));
    }

    void write(int track, long data, long info) throws IOException {
        int status = ndk.callInt("AMediaMuxer_writeSampleData", handle, (long) track, data, info);
        if (status != 0) throw new IOException("writeSampleData: " + status);
    }

    void close() throws IOException {
        // Sem início não há o que parar; não esconde o erro original
        int status = started ? ndk.callInt("AMediaMuxer_stop", handle) : 0;
        ndk.call("AMediaMuxer_delete", handle);
        ndk.callInt("fclose", file);
        if (status != 0) throw new IOException("O MP4 não foi finalizado: " + status);
    }
}
