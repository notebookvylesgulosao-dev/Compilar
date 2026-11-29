package dev.gravador;

import dev.gravador.audio.AudioMixer;
import dev.gravador.core.VideoEncoder;
import net.minecraft.client.MinecraftClient;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;

/** Estado da gravação. Todos os métodos rodam na thread de renderização. */
public final class Recorder {
    private static final Logger LOG = LoggerFactory.getLogger("screenrecorder");
    private static final Recorder INSTANCE = new Recorder();

    private AudioMixer mixer;
    private int renderDistance = 12;
    private VideoEncoder encoder;
    private FrameCapture capture;
    private VideoEncoder finishing;
    private long startNanos;
    private long lastIndex;
    private volatile boolean recording; // lido também pela thread do servidor integrado

    public static Recorder get() {
        return INSTANCE;
    }

    void init(int recordingRenderDistance) {
        renderDistance = Math.clamp(recordingRenderDistance, 8, 16);
    }

    public boolean isRecording() {
        return recording;
    }

    public boolean isFinishing() {
        return finishing != null && !finishing.result().isDone();
    }

    /** Distância usada enquanto grava (8 a 16). Nada é escrito nas opções do jogador. */
    public int renderDistance() {
        return renderDistance;
    }

    public void toggle() {
        if (recording) stop();
        else start();
    }

    public void start() {
        if (recording || isFinishing()) return;
        MinecraftClient client = MinecraftClient.getInstance();
        try {
            Path folder = client.runDirectory.toPath().toAbsolutePath().resolve("gravacoes");
            Files.createDirectories(folder);
            String stamp = LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyyy-MM-dd_HH-mm-ss-SSS"));
            int width = 1920;
            int height = 1080;

            VideoEncoder created = new VideoEncoder(folder.resolve("gravacao_" + stamp + ".mp4"), width, height);
            try {
                capture = new FrameCapture(width, height, created);
            } catch (RuntimeException e) {
                created.finish(0);
                throw e;
            }
            encoder = created;
            startNanos = System.nanoTime();
            mixer = new AudioMixer(created, startNanos);
            lastIndex = -1;
            recording = true;
            client.options.sendClientSettings();
            RecorderToast.show("screenrecorder.started", null);
        } catch (IOException | RuntimeException e) {
            LOG.error("Não foi possível iniciar a gravação", e);
            RecorderToast.show("screenrecorder.failed", "screenrecorder.see_log");
        }
    }

    /** Chamado imediatamente antes de a imagem ser apresentada na janela. */
    public void onFrame() {
        if (!recording) return;
        if (encoder.result().isCompletedExceptionally()) {
            stop();
            return;
        }
        long index = currentIndex();
        if (index <= lastIndex) return; // jogo acima de 60 FPS
        try {
            capture.capture(MinecraftClient.getInstance(), index);
            lastIndex = index;
        } catch (RuntimeException e) {
            LOG.error("Erro na captura; gravação interrompida", e);
            stop();
        }
    }

    private long currentIndex() {
        return (System.nanoTime() - startNanos) * VideoEncoder.FPS / 1_000_000_000L;
    }

    public void stop() {
        if (!recording) return;
        recording = false;
        long total = currentIndex();
        mixer.close(); // entrega o áudio restante antes de finalizar
        mixer = null;
        try {
            capture.close();
        } catch (RuntimeException e) {
            LOG.error("Erro ao liberar a captura", e);
        }
        capture = null;
        finishing = encoder;
        encoder = null;
        MinecraftClient client = MinecraftClient.getInstance();
        client.options.sendClientSettings();
        finishing.finish(total).whenComplete((file, error) -> client.execute(() -> {
            if (error == null) {
                LOG.info("Vídeo salvo em {}", file);
                RecorderToast.show("screenrecorder.finished", null);
            } else {
                LOG.error("Falha na codificação", error);
                RecorderToast.show("screenrecorder.failed", "screenrecorder.see_log");
            }
        }));
    }

    /** Ao fechar o jogo, espera o MP4 ser concluído para não corrompê-lo. */
    void shutdown() {
        stop();
        if (finishing != null) {
            try {
                finishing.join(120_000);
            } catch (InterruptedException e) {
                Thread.currentThread().interrupt();
            }
        }
    }
}
