package dev.gravador.audio;

import java.util.List;
import java.util.concurrent.CopyOnWriteArrayList;

/**
 * Um som sendo remixado no tempo do vídeo. Guarda a própria posição de leitura, porque o OpenAL
 * toca em tempo real e a gravação, quando o aparelho é lento, anda mais devagar que isso.
 * Só a thread de renderização mexe em cursor/consumed/throttled; as demais threads só
 * acrescentam trechos (streaming) e marcam o fim.
 */
final class Voice {
    final int source;
    final boolean streaming;
    /** Estático: um único trecho. Streaming: trechos ainda não consumidos (o mais antigo primeiro). */
    final List<SoundRegistry.Pcm> parts;
    volatile boolean loop;
    /** A fonte OpenAL já foi fechada pelo jogo; o som segue até o fim com os últimos parâmetros. */
    volatile boolean closed;
    volatile boolean ended;
    /** Quadros que o OpenAL já tocou e devolveu (streaming). */
    volatile long alProcessed;

    double cursor;      // posição dentro de `parts`, em quadros na taxa do próprio som
    long consumed;      // quadros já descartados do início de `parts` (streaming)
    boolean throttled;  // pausamos a fonte no OpenAL para ela não adiantar demais
    float left = 1f;
    float right = 1f;
    double step = 1.0;

    Voice(int source, boolean streaming, List<SoundRegistry.Pcm> initial) {
        this.source = source;
        this.streaming = streaming;
        this.parts = new CopyOnWriteArrayList<>(initial);
    }
}
