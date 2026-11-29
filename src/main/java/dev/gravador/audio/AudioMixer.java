package dev.gravador.audio;

import dev.gravador.core.VideoEncoder;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.slf4j.LoggerFactory;

import java.util.HashMap;
import java.util.List;
import java.util.Map;

/**
 * Remixa por software os sons que o jogo está tocando, lendo o estado de cada fonte
 * OpenAL: volume, tom, posição e distância. Não grava microfone nem outros apps.
 */
public final class AudioMixer implements AutoCloseable {
    private static final int CHUNK = 480; // 10 ms

    private final VideoEncoder encoder;
    private final long start;
    private final Map<Integer, Double> cursors = new HashMap<>();
    private final Thread thread;
    private volatile boolean running = true;

    public AudioMixer(VideoEncoder encoder, long startNanos) {
        this.encoder = encoder;
        this.start = startNanos;
        thread = new Thread(this::run, "screenrecorder-audio");
        thread.start();
    }

    private void run() {
        long produced = 0;
        boolean warned = false;
        try {
            while (running) {
                long due = (System.nanoTime() - start) * VideoEncoder.SAMPLE_RATE / 1_000_000_000L;
                while (produced + CHUNK <= due) {
                    float[] mix = new float[CHUNK * 2];
                    // Muito atrasado: preenche com silêncio para manter a sincronia
                    if (due - produced < CHUNK * 20) {
                        try {
                            mix(mix);
                        } catch (RuntimeException e) {
                            if (!warned) LoggerFactory.getLogger("screenrecorder").warn("Erro no áudio", e);
                            warned = true;
                        }
                    }
                    short[] pcm = new short[mix.length];
                    for (int i = 0; i < mix.length; i++) {
                        pcm[i] = (short) (Math.clamp(mix[i], -1f, 1f) * 32767);
                    }
                    encoder.submitAudio(pcm);
                    produced += CHUNK;
                }
                Thread.sleep(5);
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }

    private void mix(float[] out) {
        float[] lx = new float[1], ly = new float[1], lz = new float[1];
        AL10.alGetListener3f(AL10.AL_POSITION, lx, ly, lz);
        float[] o = new float[6];
        AL10.alGetListenerfv(AL10.AL_ORIENTATION, o);
        float master = AL10.alGetListenerf(AL10.AL_GAIN);
        // vetor "direita" = frente x cima
        double rx = o[1] * o[5] - o[2] * o[4];
        double ry = o[2] * o[3] - o[0] * o[5];
        double rz = o[0] * o[4] - o[1] * o[3];

        for (var entry : SoundRegistry.SOURCES.entrySet()) {
            int source = entry.getKey();
            if (!AL10.alIsSource(source)
                    || AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) {
                cursors.remove(source);
                continue;
            }
            List<Integer> queue = entry.getValue();
            boolean streaming = !queue.isEmpty();
            Object[] ids = streaming ? queue.toArray()
                    : new Object[]{AL10.alGetSourcei(source, AL10.AL_BUFFER)};
            SoundRegistry.Pcm[] parts = new SoundRegistry.Pcm[ids.length];
            long total = 0;
            for (int i = 0; i < ids.length; i++) {
                parts[i] = SoundRegistry.BUFFERS.get((Integer) ids[i]);
                if (parts[i] != null) total += parts[i].frames();
            }
            if (total == 0 || parts[0] == null) continue;

            double actual = AL10.alGetSourcei(source, AL11.AL_SAMPLE_OFFSET);
            Double kept = cursors.get(source);
            int rate = parts[0].rate();
            double cursor = kept == null || Math.abs(kept - actual) > rate / 10.0 ? actual : kept;
            double step = rate * (double) AL10.alGetSourcef(source, AL10.AL_PITCH) / VideoEncoder.SAMPLE_RATE;
            boolean loop = !streaming && AL10.alGetSourcei(source, AL10.AL_LOOPING) == AL10.AL_TRUE;

            float gain = master * AL10.alGetSourcef(source, AL10.AL_GAIN);
            float left = gain, right = gain;
            if (parts[0].channels() == 1) {
                float[] x = new float[1], y = new float[1], z = new float[1];
                AL10.alGetSource3f(source, AL10.AL_POSITION, x, y, z);
                boolean relative = AL10.alGetSourcei(source, AL10.AL_SOURCE_RELATIVE) == AL10.AL_TRUE;
                double dx = x[0] - (relative ? 0 : lx[0]);
                double dy = y[0] - (relative ? 0 : ly[0]);
                double dz = z[0] - (relative ? 0 : lz[0]);
                double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
                if (AL10.alGetSourcei(source, 0xD000) != AL10.AL_NONE) { // atenuação linear
                    float max = AL10.alGetSourcef(source, AL10.AL_MAX_DISTANCE);
                    if (max > 0) gain *= (float) Math.max(0, 1 - distance / max);
                }
                double pan = relative || distance < 0.01 ? 0 : (dx * rx + dy * ry + dz * rz) / distance;
                left = gain * (float) Math.min(1, 1 - pan * 0.7);
                right = gain * (float) Math.min(1, 1 + pan * 0.7);
            }

            for (int i = 0; i < CHUNK; i++, cursor += step) {
                long position = (long) cursor;
                if (position >= total) {
                    if (!loop) break;
                    cursor %= total;
                    position = (long) cursor;
                }
                for (SoundRegistry.Pcm part : parts) {
                    if (part == null) continue;
                    if (position < part.frames()) {
                        int at = (int) position * part.channels();
                        out[i * 2] += part.samples()[at] / 32768f * left;
                        out[i * 2 + 1] += part.samples()[at + part.channels() - 1] / 32768f * right;
                        break;
                    }
                    position -= part.frames();
                }
            }
            cursors.put(source, cursor);
        }
    }

    @Override
    public void close() {
        running = false;
        try {
            thread.join(1000);
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}
