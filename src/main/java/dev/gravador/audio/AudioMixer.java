package dev.gravador.audio;

import dev.gravador.core.VideoEncoder;
import org.lwjgl.openal.AL10;
import org.lwjgl.openal.AL11;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Remixa por software os sons que o jogo está tocando, lendo o estado de cada fonte
 * OpenAL: volume, tom, posição e distância. Não grava microfone nem outros apps.
 *
 * <p>O áudio segue o tempo do vídeo, não o relógio real: cada quadro de vídeo gravado produz
 * exatamente 1/60 s (800 amostras a 48 kHz). Por isso o som continua sincronizado mesmo quando
 * o aparelho é lento e a gravação anda em câmera lenta. Roda na thread de renderização.
 */
public final class AudioMixer implements AutoCloseable {
    private static final Logger LOG = LoggerFactory.getLogger("screenrecorder");
    /** Amostras (por canal) de um quadro de vídeo: 48000 / 60 = 800. */
    public static final int CHUNK = VideoEncoder.SAMPLE_RATE / VideoEncoder.FPS;

    private final VideoEncoder encoder;
    private final List<Voice> voices = new CopyOnWriteArrayList<>();
    /** Fonte OpenAL -> som ainda ligado a ela (a mesma fonte pode ser reaproveitada pelo jogo). */
    private final Map<Integer, Voice> live = new ConcurrentHashMap<>();
    private boolean warned;

    public AudioMixer(VideoEncoder encoder) {
        this.encoder = encoder;
        SoundRegistry.attach(this);
        try {
            adoptRunning();
        } catch (RuntimeException e) {
            warn(e);
        }
    }

    // ---- eventos vindos da thread de som do jogo ----

    void played(int source) {
        try {
            Voice voice = create(source);
            if (voice != null) register(voice);
        } catch (RuntimeException e) {
            warn(e);
        }
    }

    void stopped(int source) {
        Voice voice = live.get(source);
        if (voice != null) voice.ended = true;
    }

    void closed(int source) {
        Voice voice = live.remove(source);
        if (voice == null) return;
        voice.closed = true;
        if (voice.loop) voice.ended = true; // repetições só terminam quando a fonte é fechada
    }

    void queued(int source, SoundRegistry.Pcm pcm) {
        Voice voice = live.get(source);
        if (voice != null && voice.streaming) voice.parts.add(pcm);
    }

    void unqueued(int source, long frames) {
        Voice voice = live.get(source);
        if (voice != null) voice.alProcessed += frames;
    }

    // ---- criação ----

    /** Sons que já estavam tocando quando a gravação começou (música, ambiente, repetições). */
    private void adoptRunning() {
        for (var entry : SoundRegistry.SOURCES.entrySet()) {
            int source = entry.getKey();
            if (!AL10.alIsSource(source)
                    || AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE) != AL10.AL_PLAYING) continue;
            Voice voice = create(source);
            if (voice == null) continue;
            voice.cursor = AL10.alGetSourcei(source, AL11.AL_SAMPLE_OFFSET);
            register(voice);
        }
    }

    private Voice create(int source) {
        int buffer = AL10.alGetSourcei(source, AL10.AL_BUFFER);
        Voice voice;
        if (buffer != 0) {
            SoundRegistry.Pcm pcm = SoundRegistry.BUFFERS.get(buffer);
            if (pcm == null) return null;
            voice = new Voice(source, false, List.of(pcm));
            voice.loop = AL10.alGetSourcei(source, AL10.AL_LOOPING) == AL10.AL_TRUE;
        } else {
            List<SoundRegistry.Pcm> parts = new ArrayList<>();
            List<Integer> queue = SoundRegistry.SOURCES.get(source);
            if (queue != null) {
                for (Integer id : queue) {
                    SoundRegistry.Pcm pcm = SoundRegistry.BUFFERS.get(id);
                    if (pcm != null) parts.add(pcm);
                }
            }
            voice = new Voice(source, true, parts);
        }
        return voice;
    }

    private void register(Voice voice) {
        Voice old = live.put(voice.source, voice);
        if (old != null) {
            old.closed = true;
            if (old.loop) old.ended = true;
        }
        voices.add(voice);
    }

    // ---- um quadro de vídeo = 1/60 s de áudio ----

    /** Gera o áudio do quadro de vídeo que acabou de ser capturado. */
    public void frame() {
        float[] mix = new float[CHUNK * 2];
        try {
            mix(mix);
        } catch (RuntimeException e) {
            warn(e);
        }
        short[] pcm = new short[mix.length];
        for (int i = 0; i < mix.length; i++) {
            pcm[i] = (short) (Math.clamp(mix[i], -1f, 1f) * 32767);
        }
        encoder.submitAudio(pcm);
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

        for (Voice voice : voices) {
            if (voice.ended) {
                discard(voice);
                continue;
            }
            if (!voice.closed) {
                if (!refresh(voice, master, lx[0], ly[0], lz[0], rx, ry, rz)) continue;
            }
            mixVoice(voice, out);
            if (voice.ended) discard(voice);
        }
    }

    private void discard(Voice voice) {
        voices.remove(voice);
        live.remove(voice.source, voice);
    }

    /**
     * Lê do OpenAL os parâmetros atuais da fonte.
     *
     * @return false se o som não deve ser misturado neste quadro (ainda não começou ou o jogo o pausou)
     */
    private boolean refresh(Voice voice, float master, float lx, float ly, float lz,
                            double rx, double ry, double rz) {
        int source = voice.source;
        if (!AL10.alIsSource(source)) { // fechada sem aviso
            voice.closed = true;
            if (voice.loop) voice.ended = true;
            return !voice.ended;
        }
        int state = AL10.alGetSourcei(source, AL10.AL_SOURCE_STATE);
        if (state == AL10.AL_INITIAL) return false;
        if (state == AL10.AL_PAUSED && !voice.throttled) return false; // pausado pelo jogo
        if (voice.parts.isEmpty()) return true;
        SoundRegistry.Pcm first = voice.parts.get(0);

        voice.step = first.rate() * (double) AL10.alGetSourcef(source, AL10.AL_PITCH) / VideoEncoder.SAMPLE_RATE;
        float gain = master * AL10.alGetSourcef(source, AL10.AL_GAIN);
        float left = gain, right = gain;
        if (first.channels() == 1) {
            float[] x = new float[1], y = new float[1], z = new float[1];
            AL10.alGetSource3f(source, AL10.AL_POSITION, x, y, z);
            boolean relative = AL10.alGetSourcei(source, AL10.AL_SOURCE_RELATIVE) == AL10.AL_TRUE;
            double dx = x[0] - (relative ? 0 : lx);
            double dy = y[0] - (relative ? 0 : ly);
            double dz = z[0] - (relative ? 0 : lz);
            double distance = Math.sqrt(dx * dx + dy * dy + dz * dz);
            if (AL10.alGetSourcei(source, 0xD000) != AL10.AL_NONE) { // atenuação linear
                float max = AL10.alGetSourcef(source, AL10.AL_MAX_DISTANCE);
                if (max > 0) gain *= (float) Math.max(0, 1 - distance / max);
            }
            double pan = relative || distance < 0.01 ? 0 : (dx * rx + dy * ry + dz * rz) / distance;
            left = gain * (float) Math.min(1, 1 - pan * 0.7);
            right = gain * (float) Math.min(1, 1 + pan * 0.7);
        }
        voice.left = left;
        voice.right = right;

        if (voice.streaming) throttle(voice, state, first.rate());
        return true;
    }

    /**
     * O OpenAL toca em tempo real, mais rápido que a gravação quando o aparelho é lento. Se uma
     * música adiantar demais, pausamos a fonte até o vídeo alcançar, para o jogo não achar que a
     * música acabou antes da hora e para não acumular memória.
     */
    private static void throttle(Voice voice, int state, int rate) {
        double offset = AL10.alGetSourcei(voice.source, AL11.AL_SAMPLE_OFFSET);
        double lead = voice.alProcessed + offset - (voice.consumed + voice.cursor);
        if (!voice.throttled && state == AL10.AL_PLAYING && lead > rate * 0.5) {
            AL10.alSourcePause(voice.source);
            voice.throttled = true;
        } else if (voice.throttled && lead < rate * 0.2) {
            AL10.alSourcePlay(voice.source);
            voice.throttled = false;
        }
    }

    private void mixVoice(Voice voice, float[] out) {
        List<SoundRegistry.Pcm> parts = voice.parts;
        long total = 0;
        for (SoundRegistry.Pcm part : parts) total += part.frames();
        if (total == 0) {
            if (voice.closed && voice.streaming) voice.ended = true;
            return;
        }
        boolean loop = voice.loop && !voice.streaming;
        double cursor = voice.cursor;
        double step = voice.step;
        for (int i = 0; i < CHUNK; i++, cursor += step) {
            long position = (long) cursor;
            if (position >= total) {
                if (loop) {
                    cursor %= total;
                    position = (long) cursor;
                } else {
                    // Streaming sem dados novos espera; o resto termina aqui
                    if (!voice.streaming || voice.closed) voice.ended = true;
                    cursor = Math.min(cursor, total);
                    break;
                }
            }
            for (SoundRegistry.Pcm part : parts) {
                if (position < part.frames()) {
                    int at = (int) position * part.channels();
                    out[i * 2] += part.samples()[at] / 32768f * voice.left;
                    out[i * 2 + 1] += part.samples()[at + part.channels() - 1] / 32768f * voice.right;
                    break;
                }
                position -= part.frames();
            }
        }
        voice.cursor = cursor;
        if (voice.streaming) {
            // Descarta o que já foi tocado
            while (!parts.isEmpty() && voice.cursor >= parts.get(0).frames()) {
                SoundRegistry.Pcm head = parts.remove(0);
                voice.cursor -= head.frames();
                voice.consumed += head.frames();
            }
        }
    }

    private void warn(RuntimeException e) {
        if (!warned) LOG.warn("Erro no áudio", e);
        warned = true;
    }

    @Override
    public void close() {
        SoundRegistry.detach(this);
        for (Voice voice : voices) {
            // Devolve ao OpenAL as fontes que pausamos, para o jogo voltar a tocar normalmente
            if (voice.throttled && !voice.closed) {
                try {
                    if (AL10.alIsSource(voice.source)) AL10.alSourcePlay(voice.source);
                } catch (RuntimeException e) {
                    warn(e);
                }
            }
        }
        voices.clear();
        live.clear();
    }
}
