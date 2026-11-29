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
    private long frames; // quadros de vídeo já capturados; cada um vale exatamente 1/60 s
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
            frames = 0;
            mixer = new AudioMixer(created);
            Clock.begin(); // daqui em diante o tempo do jogo só avança 1/60 s por quadro gravado
            recording = true;
            client.options.sendClientSettings();
            RecorderToast.show("screenrecorder.started", null);
        } catch (IOException | RuntimeException e) {
            LOG.error("Não foi possível iniciar a gravação", e);
            RecorderToast.show("screenrecorder.failed", "screenrecorder.see_log");
        }
    }

    /**
     * Chamado imediatamente antes de a imagem ser apresentada na janela. Todo quadro desenhado é
     * gravado, e cada um faz o relógio do jogo (e o áudio) avançar exatamente 1/60 s: o vídeo sai
     * sempre a 60 FPS, e se o aparelho for lento o jogo apenas roda em câmera lenta enquanto grava.
     */
    public void onFrame() {
        if (!recording) return;
        if (encoder.result().isCompletedExceptionally()) {
            stop();
            return;
        }
        try {
            if (capture.capture(MinecraftClient.getInstance(), frames)) {
                frames++;
                mixer.frame(); // 1/60 s de áudio, do mesmo instante do quadro
                Clock.advance();
            }
        } catch (RuntimeException e) {
            LOG.error("Erro na captura; gravação interrompida", e);
            stop();
        }
    }

    public void stop() {
        if (!recording) return;
        recording = false;
        long total = frames;
        mixer.close();
        mixer = null;
        try {
            capture.close();
        } catch (RuntimeException e) {
            LOG.error("Erro ao liberar a captura", e);
        }
        capture = null;
        Clock.end(); // depois de esvaziar a captura: o tempo real volta sem salto, sem contar a espera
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
