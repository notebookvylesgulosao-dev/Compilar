package dev.gravador.core;

import org.lwjgl.PointerBuffer;
import org.lwjgl.system.APIUtil;
import org.lwjgl.system.MemoryStack;
import org.lwjgl.system.MemoryUtil;
import org.lwjgl.system.SharedLibrary;
import org.lwjgl.system.libffi.FFICIF;
import org.lwjgl.system.libffi.FFIType;
import org.lwjgl.system.libffi.LibFFI;

import java.nio.ByteBuffer;
import java.util.HashMap;
import java.util.Map;

/**
 * Chamadas nativas via libffi (LWJGL). Argumentos Integer viram int32; Long vira
 * int64/size_t/ponteiro. Usado somente pela thread do codificador.
 */
final class Ndk {
    private final SharedLibrary media = APIUtil.apiCreateLibrary("libmediandk.so");
    private final SharedLibrary libc = APIUtil.apiCreateLibrary("libc.so");
    private final Map<String, Long> functions = new HashMap<>();
    private final Map<String, Long> strings = new HashMap<>();

    /** Chama a função e devolve o retorno bruto (ignore-o em funções void). */
    long call(String name, Object... args) {
        return invoke(name, true, args);
    }

    /** Para funções que retornam int ou bool. */
    int callInt(String name, Object... args) {
        return (int) invoke(name, false, args);
    }

    private long invoke(String name, boolean wide, Object[] args) {
        long fn = functions.computeIfAbsent(name, n -> {
            long address = media.getFunctionAddress(n);
            if (address == 0) address = libc.getFunctionAddress(n);
            if (address == 0) throw new IllegalStateException("Função nativa ausente: " + n);
            return address;
        });
        try (MemoryStack stack = MemoryStack.stackPush()) {
            PointerBuffer types = stack.mallocPointer(args.length);
            PointerBuffer values = stack.mallocPointer(args.length);
            for (int i = 0; i < args.length; i++) {
                ByteBuffer value = stack.malloc(8, 8);
                FFIType type;
                if (args[i] instanceof Integer number) {
                    value.putInt(0, number);
                    type = LibFFI.ffi_type_sint32;
                } else {
                    value.putLong(0, (Long) args[i]);
                    type = LibFFI.ffi_type_sint64;
                }
                types.put(i, type.address());
                values.put(i, MemoryUtil.memAddress(value));
            }
            FFICIF cif = FFICIF.malloc(stack);
            int status = LibFFI.ffi_prep_cif(cif, LibFFI.FFI_DEFAULT_ABI,
                    wide ? LibFFI.ffi_type_sint64 : LibFFI.ffi_type_sint32, types);
            if (status != LibFFI.FFI_OK) throw new IllegalStateException("ffi_prep_cif: " + status);
            ByteBuffer result = stack.calloc(8, 8);
            LibFFI.ffi_call(cif, fn, result, values);
            return wide ? result.getLong(0) : result.getInt(0);
        }
    }

    /** String C permanente (poucas e repetidas). */
    long string(String text) {
        return strings.computeIfAbsent(text, t -> MemoryUtil.memAddress(MemoryUtil.memUTF8(t)));
    }

    void free() {
        strings.values().forEach(MemoryUtil::nmemFree);
        strings.clear();
    }
}
