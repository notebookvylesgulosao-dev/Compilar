package dev.gravador;

import dev.gravador.core.VideoEncoder;

/**
 * Relógio do jogo durante a gravação.
 *
 * <p>Enquanto grava, cada quadro capturado avança exatamente 1/60 s no relógio do jogo,
 * não importa quanto tempo real o quadro levou para ser desenhado e codificado. Com isso
 * o vídeo sai sempre a 60 FPS reais (sem quadros repetidos), mesmo que o jogo rode a 1 FPS
 * durante a gravação: ele só fica em câmera lenta enquanto grava.
 *
 * <p>Fora da gravação o relógio é o relógio normal; ao parar, o tempo continua de onde estava
 * (sem saltos), por meio de um deslocamento.
 */
public final class Clock {
    private record State(boolean virtual, long offset) {}

    private static volatile State state = new State(false, 0);
    private static volatile long frames;
    private static volatile long lastClient; // último instante entregue ao contador de ticks do cliente

    private Clock() {}

    /** Relógio monotônico em nanossegundos, no lugar de Util.getMeasuringTimeNano(). */
    public static long nanos() {
        State s = state;
        if (s.virtual()) return s.offset() + frames * 1_000_000_000L / VideoEncoder.FPS;
        return System.nanoTime() + s.offset();
    }

    /** Relógio em milissegundos para o contador de ticks do cliente. */
    public static long millis(long original) {
        State s = state;
        long now = s.virtual()
                ? s.offset() + frames * 1_000_000_000L / VideoEncoder.FPS
                : System.nanoTime() + s.offset();
        lastClient = now;
        if (!s.virtual() && s.offset() == 0) return original;
        return now / 1_000_000L;
    }

    /** Só para o servidor integrado: com ele desligando, não espera um relógio que talvez não avance mais. */
    public static long serverNanos(boolean serverRunning) {
        return serverRunning ? nanos() : Long.MAX_VALUE / 4;
    }

    /** Início da gravação: o tempo do jogo congela e só avança quando um quadro é gravado. */
    static void begin() {
        // Continua exatamente de onde o jogo parou de ver o tempo: o primeiro quadro avança só 1/60 s
        long last = lastClient;
        long now = last != 0 ? last : nanos();
        frames = 0;
        state = new State(true, now);
    }

    /** Um quadro de vídeo foi capturado: o jogo avança 1/60 s. */
    static void advance() {
        frames = frames + 1;
    }

    /** Fim da gravação: volta ao relógio real sem saltos. */
    static void end() {
        State s = state;
        if (!s.virtual()) return;
        long now = nanos();
        state = new State(false, now - System.nanoTime());
    }
}
