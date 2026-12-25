package am2.client.vfx;

import java.io.BufferedInputStream;
import java.io.DataInputStream;
import java.io.IOException;
import java.io.InputStream;

/**
 * Immutable, bounded geometry baked from the approved Blockbench models. No GL or world state.
 * All variants have the same cubes: geometry.mesh holds them once, and each variant adds only where its faces sit in its atlas.
 */
final class MahouCastingMesh {
    static final int ELEMENTS = 896;
    static final int FLOATS_PER_ELEMENT = 24 * 5;
    final byte[] phases = new byte[ELEMENTS];
    final float[] starts = new float[ELEMENTS], ends = new float[ELEMENTS];
    final float[][] vertices = new float[ELEMENTS][];
    final float[] phaseEnds = new float[3];

    static MahouCastingMesh read(InputStream geometry, InputStream faces) throws IOException {
        MahouCastingMesh mesh = new MahouCastingMesh();
        try (DataInputStream in = new DataInputStream(new BufferedInputStream(geometry));
                DataInputStream uv = new DataInputStream(new BufferedInputStream(faces))) {
            if (in.readInt() != 0x4d485632 || in.readInt() != 2 || in.readInt() != ELEMENTS)
                throw new IOException("Unsupported Mahou casting mesh");
            int[] counts = new int[3];
            for (int i = 0; i < ELEMENTS; i++) {
                int phase = in.readUnsignedByte();
                float start = in.readFloat(), end = in.readFloat();
                if (phase < 1 || phase > 3 || !finite(start) || !finite(end) || start < 0 || end <= start || end > 8)
                    throw new IOException("Invalid casting phase timing");
                mesh.phases[i] = (byte)phase;
                mesh.starts[i] = start; mesh.ends[i] = end;
                mesh.phaseEnds[phase - 1] = Math.max(mesh.phaseEnds[phase - 1], end);
                counts[phase - 1]++;
                float[] vertices = mesh.vertices[i] = new float[FLOATS_PER_ELEMENT];
                for (int face = 0; face < vertices.length; face += 20) {
                    float u0 = coordinate(uv), v0 = coordinate(uv), u1 = coordinate(uv), v1 = coordinate(uv);
                    for (int corner = 0; corner < 4; corner++) {
                        int at = face + corner * 5;
                        for (int axis = 0; axis < 3; axis++) {
                            float v = in.readFloat();
                            if (!finite(v) || Math.abs(v) > 20) throw new IOException("Invalid casting vertex");
                            vertices[at + axis] = v;
                        }
                        vertices[at + 3] = corner < 2 ? u0 : u1;
                        vertices[at + 4] = corner == 0 || corner == 3 ? v0 : v1;
                    }
                }
            }
            if (counts[0] != 64 || counts[1] != 308 || counts[2] != 524 || in.read() != -1 || uv.read() != -1)
                throw new IOException("Incomplete casting mesh");
        }
        return mesh;
    }

    private static float coordinate(DataInputStream in) throws IOException {
        float v = in.readFloat();
        if (!finite(v) || v < 0 || v > 1) throw new IOException("Invalid casting texture coordinate");
        return v;
    }

    static boolean finite(float value) { return !Float.isNaN(value) && !Float.isInfinite(value); }

    static int maxPhase(boolean superTier) { return superTier ? 3 : 2; }

    static float reveal(float time, float start, float end) {
        float a = Math.max(0, Math.min(1, (time - start) / (end - start)));
        return a * a * (3 - 2 * a);
    }
}
