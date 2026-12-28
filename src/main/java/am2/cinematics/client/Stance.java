package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.cinematics.scene.LegPose;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import org.lwjgl.opengl.GL11;

/**
 * O corpo que se curva: quadril mais baixo, joelhos dobrados e tronco inclinado, com os pés no
 * chão. Serve para a pele e para a casca das veias, que usam os mesmos ângulos.
 */
final class Stance {
    private static final float PIXEL = 0.0625F;

    private final Pose.Key pose;
    private final LegPose leg = new LegPose();
    private final float[] rotation = new float[3];

    /** @param pose a pose do momento, em que {@link Pose#bends} é verdadeiro */
    Stance(Pose.Key pose) {
        this.pose = pose;
    }

    void legs(LimbBender bender, ModelRenderer right, ModelRenderer left) {
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(0, Pose.drop(pose) * PIXEL, 0);
            if (pose.hipYaw != 0) GL11.glRotated(pose.hipYaw * pose.weight, 0, 1, 0);
            leg(bender, right, true);
            leg(bender, left, false);
        } finally {
            GL11.glPopMatrix();
        }
    }

    private void leg(LimbBender bender, ModelRenderer model, boolean right) {
        leg.solve(pose, right);
        rotation[0] = (float) Math.toRadians(leg.pitch);
        rotation[2] = (float) Math.toRadians(leg.spread);
        bender.leg(model, rotation, Math.toRadians(leg.knee));
    }

    /** Daqui até {@link #end} tudo é desenhado junto com o tronco. */
    void torso() {
        GL11.glPushMatrix();
        transform();
    }

    void transform() {
        GL11.glTranslated(0, (Pose.HIP + Pose.drop(pose)) * PIXEL, 0);
        // Mesma ordem de Pose.fromTorso, em ordem inversa nas chamadas OpenGL.
        if (pose.hipYaw + pose.chestYaw != 0) GL11.glRotated((pose.hipYaw + pose.chestYaw) * pose.weight, 0, 1, 0);
        if (pose.chestRoll != 0) GL11.glRotated(pose.chestRoll * pose.weight, 0, 0, 1);
        GL11.glRotated(pose.waist * pose.weight, 1, 0, 0);
        GL11.glTranslated(0, -Pose.HIP * PIXEL, 0);
    }

    void end() {
        GL11.glPopMatrix();
    }

    static void hide(ModelBiped model, boolean hidden) {
        ModelRenderer[] parts = { model.bipedHead, model.bipedHeadwear, model.bipedBody, model.bipedRightLeg, model.bipedLeftLeg };
        for (ModelRenderer part : parts) part.isHidden = hidden;
    }
}
