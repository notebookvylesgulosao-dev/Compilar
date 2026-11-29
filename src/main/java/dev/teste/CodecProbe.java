package dev.teste;

import net.fabricmc.api.ClientModInitializer;
import net.fabricmc.loader.api.FabricLoader;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.JNI;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Files;
import java.nio.file.Path;
import java.nio.file.StandardOpenOption;

/** Verifica se o jogo consegue usar a API de mídia nativa do Android. */
public final class CodecProbe implements ClientModInitializer {
    private final Path report = FabricLoader.getInstance().getGameDir().resolve("teste-codec.txt");

    @Override
    public void onInitializeClient() {
        try {
            Files.deleteIfExists(report);
            log("os.arch=" + System.getProperty("os.arch") + " java=" + System.getProperty("java.version"));
            log("carregando libmediandk.so");
            SharedLibrary media = APIUtil.apiCreateLibrary("libmediandk.so");
            log("biblioteca carregada");
            for (String name : new String[]{"AMediaCodec_configure", "AMediaCodec_start",
                    "AMediaCodec_dequeueInputBuffer", "AMediaCodec_dequeueOutputBuffer",
                    "AMediaMuxer_new", "AMediaMuxer_addTrack", "AMediaMuxer_writeSampleData"}) {
                log(name + ": " + (media.getFunctionAddress(name) != 0 ? "OK" : "AUSENTE"));
            }
            encoder(media, "video/avc");
            encoder(media, "audio/mp4a-latm");
            log("FIM");
        } catch (Throwable t) {
            log("FALHOU: " + t);
        }
    }

    private void encoder(SharedLibrary media, String mime) {
        long create = media.getFunctionAddress("AMediaCodec_createEncoderByType");
        long delete = media.getFunctionAddress("AMediaCodec_delete");
        if (create == 0 || delete == 0) {
            log("funções de criação ausentes");
            return;
        }
        log("criando codificador " + mime);
        ByteBuffer text = MemoryUtil.memUTF8(mime);
        try {
            long codec = JNI.invokePP(MemoryUtil.memAddress(text), create);
            log(mime + ": " + (codec != 0 ? "OK" : "NÃO CRIADO"));
            if (codec != 0) JNI.invokePI(codec, delete);
        } finally {
            MemoryUtil.memFree(text);
        }
    }

    // Grava linha a linha para o relatório sobreviver caso o jogo feche
    private void log(String line) {
        System.out.println("[teste-codec] " + line);
        try {
            Files.writeString(report, line + "\n", StandardOpenOption.CREATE, StandardOpenOption.APPEND);
        } catch (IOException e) {
            System.err.println(e);
        }
    }
}
