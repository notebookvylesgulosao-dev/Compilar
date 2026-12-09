package dev.nyan.mixin;

import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.Unique;
import dev.nyan.render.GroundItem;
import net.minecraft.client.render.entity.state.ItemEntityRenderState;

@Mixin(ItemEntityRenderState.class)
public class ItemEntityRenderStateMixin implements GroundItem {
    @Unique private boolean nyan$onGround;
    @Unique private float nyan$rotation;
    public void nyan$set(boolean ground, float angle) { nyan$onGround = ground; nyan$rotation = angle; }
    public boolean nyan$ground() { return nyan$onGround; }
    public float nyan$angle() { return nyan$rotation; }
}
