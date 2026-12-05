package io.github.grumpydrago.kilovolt.softgl;

/**
 * Dev-only Java agent for machines without a GPU. Loads Mesa's software {@code opengl32.dll} before the game
 * starts, so that GLFW's later {@code LoadLibrary("opengl32.dll")} gets Mesa instead of the Windows stub
 * (Windows reuses an already-loaded module of the same name). Wired up by {@code useSoftwareGl} in
 * build.gradle; never part of the mod jar.
 */
public final class SoftGlAgent {
    private SoftGlAgent() {}

    public static void premain(String dllPath) {
        System.load(dllPath);
        System.out.println("[SoftGlAgent] loaded " + dllPath);
    }
}
