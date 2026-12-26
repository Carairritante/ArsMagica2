package am2.cinematics.client;

import am2.cinematics.scene.Pose;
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

    /** @param pose a pose do momento, em que {@link Pose#bends} é verdadeiro */
    Stance(Pose.Key pose) {
        this.pose = pose;
    }

    void legs(LimbBender bender, ModelRenderer right, ModelRenderer left) {
        GL11.glPushMatrix();
        GL11.glTranslated(0, Pose.drop(pose) * PIXEL, 0);
        leg(bender, right, pose.rightLeg, 1);
        leg(bender, left, pose.leftLeg, -1);
        GL11.glPopMatrix();
    }

    private void leg(LimbBender bender, ModelRenderer leg, double[] angles, int side) {
        double k = Math.toRadians(pose.weight);
        // Uma perna não atravessa a outra: cada uma abre para o seu lado.
        bender.leg(leg, new float[] { (float) (angles[Pose.X] * k), 0, (float) (side * angles[Pose.SPREAD] * k) },
                angles[Pose.KNEE] * k);
    }

    /** Daqui até {@link #end} tudo é desenhado junto com o tronco. */
    void torso() {
        GL11.glPushMatrix();
        GL11.glTranslated(0, (Pose.HIP + Pose.drop(pose)) * PIXEL, 0);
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
