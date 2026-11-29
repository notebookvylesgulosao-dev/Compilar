package dev.gravador.audio;

import javax.sound.sampled.AudioFormat;
import java.nio.ByteBuffer;
import java.nio.ByteOrder;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/** Cópia do PCM enviado ao OpenAL e das fontes ativas. Alimentado pelos mixins. */
public final class SoundRegistry {
    record Pcm(short[] samples, int channels, int rate) {
        int frames() {
            return samples.length / channels;
        }
    }

    static final Map<Integer, Pcm> BUFFERS = new ConcurrentHashMap<>();
    /** Fonte OpenAL -> fila de buffers (só para sons em streaming, como música). */
    static final Map<Integer, List<Integer>> SOURCES = new ConcurrentHashMap<>();
    private static final ThreadLocal<Integer> READING = new ThreadLocal<>();

    private SoundRegistry() {}

    public static Object copy(ByteBuffer data, AudioFormat format) {
        ByteBuffer b = data.duplicate().order(ByteOrder.LITTLE_ENDIAN);
        boolean wide = format.getSampleSizeInBits() == 16;
        short[] samples = new short[b.remaining() / (wide ? 2 : 1)];
        if (wide) b.asShortBuffer().get(samples, 0, samples.length);
        else for (int i = 0; i < samples.length; i++) samples[i] = (short) (((b.get() & 255) - 128) << 8);
        return new Pcm(samples, format.getChannels(), (int) format.getSampleRate());
    }

    public static void buffer(int id, Object pcm) {
        BUFFERS.put(id, (Pcm) pcm);
    }

    public static void queued(int bufferId) {
        Integer source = READING.get();
        if (source != null) source(source).add(bufferId);
    }

    public static void reading(Integer source) {
        if (source == null) READING.remove();
        else READING.set(source);
    }

    public static List<Integer> source(int id) {
        return SOURCES.computeIfAbsent(id, k -> new CopyOnWriteArrayList<>());
    }

    public static void unqueued(int source, int count) {
        List<Integer> queue = SOURCES.get(source);
        for (int i = 0; queue != null && i < count && !queue.isEmpty(); i++) queue.remove(0);
    }

    public static void closed(int source) {
        SOURCES.remove(source);
    }
}
