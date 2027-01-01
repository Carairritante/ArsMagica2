package am2.cinematics.client;

import java.io.ByteArrayOutputStream;
import java.io.IOException;
import java.io.InputStream;
import org.lwjgl.opengl.GL20;
import org.lwjgl.opengl.GLContext;

/** Compila e valida shaders GLSL do mod, limpando objetos temporários e falhas de link. */
public final class SceneShader {
    private static final String SHADERS = "/assets/arsmagica2/shaders/";

    private SceneShader() {}

    public static int compile(String name) throws IOException {
        return compile(name, new String[0]);
    }

    public static int compile(String name, String... attributes) throws IOException {
        if (!GLContext.getCapabilities().OpenGL20) {
            throw new IOException("OpenGL 2.0 indisponível para o shader " + name);
        }
        int program = GL20.glCreateProgram();
        if (program == 0) throw new IOException("glCreateProgram retornou 0 para " + name);
        int[] shaders = new int[2];
        boolean linked = false;
        try {
            for (int i = 0; i < 2; i++) {
                String source = readShaderSource(name + (i == 0 ? ".vert" : ".frag"));
                int shader = GL20.glCreateShader(i == 0 ? GL20.GL_VERTEX_SHADER : GL20.GL_FRAGMENT_SHADER);
                shaders[i] = shader;
                GL20.glShaderSource(shader, source);
                GL20.glCompileShader(shader);
                if (GL20.glGetShaderi(shader, GL20.GL_COMPILE_STATUS) == 0) {
                    throw new IOException(name + (i == 0 ? ".vert: " : ".frag: ") + GL20.glGetShaderInfoLog(shader, 4000));
                }
                GL20.glAttachShader(program, shader);
            }
            if (attributes != null) {
                for (int i = 0; i < attributes.length; i++) {
                    GL20.glBindAttribLocation(program, i, attributes[i]);
                }
            }
            GL20.glLinkProgram(program);
            if (GL20.glGetProgrami(program, GL20.GL_LINK_STATUS) == 0) {
                throw new IOException(name + " link: " + GL20.glGetProgramInfoLog(program, 4000));
            }
            linked = true;
            return program;
        } finally {
            for (int shader : shaders) {
                if (shader != 0) {
                    GL20.glDetachShader(program, shader);
                    GL20.glDeleteShader(shader);
                }
            }
            if (!linked) GL20.glDeleteProgram(program);
        }
    }

    private static String readShaderSource(String file) throws IOException {
        InputStream in = SceneShader.class.getResourceAsStream(SHADERS + file);
        if (in == null) throw new IOException("falta o shader " + file);
        ByteArrayOutputStream text = new ByteArrayOutputStream();
        try {
            byte[] part = new byte[4096];
            for (int n; (n = in.read(part)) > 0;) text.write(part, 0, n);
        } finally {
            in.close();
        }
        return text.toString("UTF-8");
    }
}
