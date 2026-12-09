package dev.nyan.module;

/** Troca W por S por alguns ticks após o golpe. Tem prioridade sobre o W-Tap se os dois armarem juntos. */
public class STapModule extends TapModule {
    public STapModule() { super("stap", "S-Tap", 2); }
    @Override protected boolean backwards() { return true; }
}
