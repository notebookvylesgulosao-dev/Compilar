package dev.nyan.render;

import net.fabricmc.fabric.api.client.rendering.v1.world.WorldRenderContext;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

/**
 * Verificação do WorldRenderContext do Fabric API.
 * <p>
 * O contexto compartilhado só é preenchido (worldState, matrices, consumers) quando a passada principal do
 * mundo começa. Eventos disparados fora dela (ex.: BEFORE_DEBUG_RENDER, que roda no corpo de renderLevel,
 * antes da passada) recebem o contexto vazio no primeiro frame e o do frame anterior nos seguintes. Por isso
 * o Nyan desenha em BEFORE_TRANSLUCENT (dentro da passada) e ainda confere tudo aqui antes de usar.
 */
public final class RenderCtx {
    private static final Logger LOG = LoggerFactory.getLogger("nyanclient");
    private static boolean warned;

    private RenderCtx() {}

    /** true quando worldState, câmera, matrices e consumers estão disponíveis neste frame. */
    public static boolean ready(WorldRenderContext ctx) {
        boolean ok = ctx != null && ctx.worldState() != null && ctx.worldState().cameraRenderState != null
                && ctx.worldState().cameraRenderState.pos != null && ctx.matrices() != null && ctx.consumers() != null;
        if (!ok && !warned) {
            warned = true;   // um aviso por sessão, para diagnóstico; o frame é só ignorado
            LOG.warn("WorldRenderContext incompleto neste frame; desenho do Nyan ignorado ate o contexto estar pronto.");
        }
        return ok;
    }
}
