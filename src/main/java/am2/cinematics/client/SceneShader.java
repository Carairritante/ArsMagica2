package am2.cinematics.client;

import java.io.IOException;

/** Compila os shaders do mod para efeitos fora das cenas. */
public final class SceneShader {
    private SceneShader() {}

    public static int compile(String name) throws IOException {
        return BlockPlanet.compile(name);
    }
}
