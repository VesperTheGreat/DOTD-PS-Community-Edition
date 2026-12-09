package emu.grasscutter.game.lab;

/** Diamonds Lab: features that exist only on the testing server (env DOTD_LAB=1). */
public final class Lab {
    private Lab() {}

    public static boolean enabled() {
        return "1".equals(System.getenv("DOTD_LAB"));
    }
}
