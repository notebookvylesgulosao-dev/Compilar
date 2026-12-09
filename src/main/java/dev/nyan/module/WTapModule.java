package dev.nyan.module;

/** Solta o W por alguns ticks após o golpe, reiniciando o sprint. */
public class WTapModule extends TapModule {
    public WTapModule() { super("wtap", "W-Tap", 2); }
    @Override protected boolean backwards() { return false; }
}
