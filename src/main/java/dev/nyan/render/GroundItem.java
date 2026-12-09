package dev.nyan.render;

/** Dados extras anexados ao ItemEntityRenderState. */
public interface GroundItem {
    void nyan$set(boolean ground, float angle);
    boolean nyan$ground();
    float nyan$angle();
}
