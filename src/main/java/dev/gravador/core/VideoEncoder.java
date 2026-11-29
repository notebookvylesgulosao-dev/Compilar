package dev.gravador.core;

import org.lwjgl.system.MemoryUtil;

import java.io.IOException;
import java.nio.ByteBuffer;
import java.nio.file.Path;
import java.util.concurrent.BlockingQueue;
import java.util.concurrent.CompletableFuture;
import java.util.concurrent.ConcurrentLinkedQueue;
import java.util.concurrent.LinkedBlockingQueue;
import java.util.concurrent.TimeUnit;
import java.util.concurrent.locks.LockSupport;

/** H.264 a 60 FPS e AAC num MP4, usando os codificadores do Android numa thread própria. */
public final class VideoEncoder {
    public static final int FPS = 60;
    public static final int SAMPLE_RATE = 48000;
    private static final int MAX_BUFFERS = 6;

    private record Frame(byte[] pixels, long index) {}

    private final int width;
    private final int height;
    private final Path output;
    private final BlockingQueue<Frame> video = new LinkedBlockingQueue<>();
    private final ConcurrentLinkedQueue<short[]> audio = new ConcurrentLinkedQueue<>();
    private final ConcurrentLinkedQueue<byte[]> free = new ConcurrentLinkedQueue<>();
    private final CompletableFuture<Path> result = new CompletableFuture<>();
    private final Thread thread;
    private int allocated;
    private volatile long endIndex = -1;

    // Somente a thread do codificador
    private Codec videoCodec;
    private Codec audioCodec;
    private byte[] nv12;
    private long nv12Native;
    private long written;
    private long audioFrames;

    public VideoEncoder(Path output, int width, int height) {
        this.output = output;
        this.width = width;
        this.height = height;
        thread = new Thread(this::run, "screenrecorder-encoder");
        thread.start();
    }

    /**
     * Devolve um buffer livre para um quadro. Se o codificador estiver atrasado, ESPERA em vez de
     * descartar o quadro: o jogo só avança 1/60 s por quadro gravado, então esperar não perde nada
     * e todo quadro do vídeo é um quadro real. Só chamado pela thread de renderização.
     */
    public byte[] awaitBuffer() {
        long deadline = System.nanoTime() + 60_000_000_000L;
        while (true) {
            byte[] buffer = free.poll();
            if (buffer != null) return buffer;
            if (allocated < MAX_BUFFERS) {
                allocated++;
                return new byte[width * height * 4];
            }
            if (result.isDone()) throw new IllegalStateException("O codificador foi encerrado");
            if (System.nanoTime() > deadline) throw new IllegalStateException("O codificador parou de responder");
            LockSupport.parkNanos(500_000L);
        }
    }

    public void submit(byte[] pixels, long index) {
        video.add(new Frame(pixels, index));
    }

    /** PCM 16 bits estéreo intercalado a 48 kHz. */
    public void submitAudio(short[] pcm) {
        audio.add(pcm);
    }

    public CompletableFuture<Path> finish(long totalFrames) {
        endIndex = totalFrames;
        return result;
    }

    public CompletableFuture<Path> result() {
        return result;
    }

    public void join(long millis) throws InterruptedException {
        thread.join(millis);
    }

    private void run() {
        Ndk ndk = null;
        try {
            ndk = new Ndk();
            Muxer muxer = new Muxer(ndk, output);
            try {
                encode(ndk, muxer);
            } finally {
                if (videoCodec != null) videoCodec.close();
                if (audioCodec != null) audioCodec.close();
                if (nv12Native != 0) MemoryUtil.nmemFree(nv12Native);
                muxer.close();
            }
            result.complete(output);
        } catch (Throwable t) {
            result.completeExceptionally(t);
        } finally {
            if (ndk != null) ndk.free();
        }
    }

    private void encode(Ndk ndk, Muxer muxer) throws IOException, InterruptedException {
        long format = format(ndk, "video/avc");
        set(ndk, format, "width", width);
        set(ndk, format, "height", height);
        set(ndk, format, "color-format", 21); // NV12
        set(ndk, format, "bitrate", 20_000_000);
        set(ndk, format, "frame-rate", FPS);
        set(ndk, format, "i-frame-interval", 1);
        set(ndk, format, "color-standard", 1);
        set(ndk, format, "color-range", 2);
        set(ndk, format, "color-transfer", 3);
        videoCodec = new Codec(ndk, muxer, "video/avc", format);

        format = format(ndk, "audio/mp4a-latm");
        set(ndk, format, "sample-rate", SAMPLE_RATE);
        set(ndk, format, "channel-count", 2);
        set(ndk, format, "bitrate", 192_000);
        set(ndk, format, "aac-profile", 2);
        set(ndk, format, "max-input-size", 16384);
        audioCodec = new Codec(ndk, muxer, "audio/mp4a-latm", format);

        int stride = videoCodec.inputValue("stride", width);
        int slice = videoCodec.inputValue("slice-height", height);
        stride = Math.max(stride, width);
        slice = Math.max(slice, height);
        nv12 = new byte[stride * slice + stride * height / 2];
        nv12Native = MemoryUtil.nmemAlloc(nv12.length);
        ByteBuffer nativeView = MemoryUtil.memByteBuffer(nv12Native, nv12.length);

        boolean haveFrame = false;
        while (true) {
            Frame frame = video.poll(5, TimeUnit.MILLISECONDS);
            if (frame != null) {
                // Lacunas (queda de FPS) repetem o quadro anterior
                if (haveFrame) writeVideo(frame.index());
                Nv12.convert(frame.pixels(), nv12, width, height, stride, slice);
                nativeView.put(0, nv12);
                free.add(frame.pixels());
                haveFrame = true;
                writeVideo(frame.index() + 1);
            }
            for (short[] pcm; (pcm = audio.poll()) != null; ) writeAudio(pcm);
            videoCodec.drain();
            audioCodec.drain();
            if (endIndex >= 0 && video.isEmpty() && audio.isEmpty()) break;
        }
        if (!haveFrame) throw new IOException("Nenhum quadro capturado");
        writeVideo(endIndex);
        videoCodec.feed((address, capacity) -> 0, written * 1_000_000L / FPS, Codec.END_OF_STREAM);
        audioCodec.feed((address, capacity) -> 0, audioFrames * 1_000_000L / SAMPLE_RATE, Codec.END_OF_STREAM);
        long deadline = System.nanoTime() + 20_000_000_000L;
        while (!videoCodec.finished || !audioCodec.finished) {
            videoCodec.drain();
            audioCodec.drain();
            if (System.nanoTime() > deadline) throw new IOException("Codificador não finalizou");
            Thread.sleep(2);
        }
    }

    private void writeVideo(long until) throws IOException {
        while (written < until) {
            videoCodec.feed((address, capacity) -> {
                int length = Math.min(capacity, nv12.length);
                MemoryUtil.memCopy(nv12Native, address, length);
                return length;
            }, written * 1_000_000L / FPS, 0);
            written++;
            videoCodec.drain();
        }
    }

    private void writeAudio(short[] pcm) throws IOException {
        audioCodec.feed((address, capacity) -> {
            MemoryUtil.memShortBuffer(address, pcm.length).put(pcm);
            return pcm.length * 2;
        }, audioFrames * 1_000_000L / SAMPLE_RATE, 0);
        audioFrames += pcm.length / 2;
    }

    private static long format(Ndk ndk, String mime) {
        long format = ndk.call("AMediaFormat_new");
        ndk.call("AMediaFormat_setString", format, ndk.string("mime"), ndk.string(mime));
        return format;
    }

    private static void set(Ndk ndk, long format, String key, int value) {
        ndk.call("AMediaFormat_setInt32", format, ndk.string(key), value);
    }
}
