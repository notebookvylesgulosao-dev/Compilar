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
    private static volatile AudioMixer mixer;

    private SoundRegistry() {}

    static void attach(AudioMixer m) {
        mixer = m;
    }

    static void detach(AudioMixer m) {
        if (mixer == m) mixer = null;
    }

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
        if (source == null) return;
        source(source).add(bufferId);
        AudioMixer m = mixer;
        Pcm pcm = BUFFERS.get(bufferId);
        if (m != null && pcm != null) m.queued(source, pcm);
    }

    public static void reading(Integer source) {
        if (source == null) READING.remove();
        else READING.set(source);
    }

    public static List<Integer> source(int id) {
        return SOURCES.computeIfAbsent(id, k -> new CopyOnWriteArrayList<>());
    }

    /** O jogo vai começar a tocar a fonte (antes do alSourcePlay). */
    public static void played(int source) {
        source(source);
        AudioMixer m = mixer;
        if (m != null) m.played(source);
    }

    /** O jogo parou a fonte de propósito (não é o fim natural do som). */
    public static void stopped(int source) {
        AudioMixer m = mixer;
        if (m != null) m.stopped(source);
    }

    public static void unqueued(int source, int count) {
        List<Integer> queue = SOURCES.get(source);
        long frames = 0;
        for (int i = 0; queue != null && i < count && !queue.isEmpty(); i++) {
            Pcm pcm = BUFFERS.get(queue.get(0));
            if (pcm != null) frames += pcm.frames();
            queue.remove(0);
        }
        AudioMixer m = mixer;
        if (m != null && frames > 0) m.unqueued(source, frames);
    }

    public static void closed(int source) {
        SOURCES.remove(source);
        AudioMixer m = mixer;
        if (m != null) m.closed(source);
    }
}
