package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.cinematics.scene.RigSample;
import am2.cinematics.scene.Scene;
import net.minecraft.client.renderer.entity.RenderManager;
import org.lwjgl.opengl.GL11;
import static am2.cinematics.scene.RigSample.*;

/** Esqueleto e rastros da faixa pose. Amostras anteriores são recalculadas também ao rebobinar. */
final class RigOverlay {
    private static final int HISTORY = 12;
    private static final int[] ENDS = {HAND, HAND + LEFT, FOOT, FOOT + LEFT};
    private final RigSample[] samples = new RigSample[HISTORY + 1];
    private final Pose.Key key = new Pose.Key();
    private final Pose.Key past = new Pose.Key();

    RigOverlay() {
        for (int i = 0; i < samples.length; i++) samples[i] = new RigSample();
    }

    void draw(DirectorReview review, double t, double x, double y, double z, float yaw) {
        Scene scene = review.scene();
        if ((!review.joints && !review.trails) || !Pose.sample(scene.pose, t, key) || key.hidden) return;
        samples[0].sample(key);
        int length = 1;
        while (review.trails && length <= HISTORY && length <= t
                && Pose.sample(scene.pose, t - length, past) && !past.hidden) {
            samples[length++].sample(past);
        }
        GL11.glPushAttrib(GL11.GL_ALL_ATTRIB_BITS);
        GL11.glPushMatrix();
        try {
            GL11.glTranslated(x - RenderManager.renderPosX, y - RenderManager.renderPosY, z - RenderManager.renderPosZ);
            GL11.glRotated(-yaw, 0, 1, 0);
            GL11.glDisable(GL11.GL_TEXTURE_2D);
            GL11.glDisable(GL11.GL_LIGHTING);
            GL11.glDisable(GL11.GL_FOG);
            GL11.glDisable(GL11.GL_DEPTH_TEST);
            GL11.glDisable(GL11.GL_BLEND);
            GL11.glLineWidth(2);
            if (review.joints) skeleton();
            if (review.trails) {
                for (int end : ENDS) {
                    GL11.glBegin(GL11.GL_LINE_STRIP);
                    for (int i = 0; i < length; i++) {
                        float v = 1 - .8F * i / HISTORY;
                        GL11.glColor3f(v, end % LEFT == HAND ? v * .4F : v, v * .3F);
                        point(samples[i].points[end]);
                    }
                    GL11.glEnd();
                }
            }
        } finally {
            GL11.glPopMatrix();
            GL11.glPopAttrib();
        }
    }

    private void skeleton() {
        double[][] p = samples[0].points;
        GL11.glBegin(GL11.GL_LINES);
        GL11.glColor3f(1, 1, 1);
        line(HIP, NECK);
        for (int side = 0; side <= LEFT; side += LEFT) {
            GL11.glColor3f(side == 0 ? .2F : 1, side == 0 ? 1 : .3F, 1);
            line(NECK, SHOULDER + side);
            line(SHOULDER + side, ELBOW + side);
            line(ELBOW + side, HAND + side);
            line(HIP, THIGH + side);
            line(THIGH + side, KNEE + side);
            line(KNEE + side, FOOT + side);
        }
        GL11.glColor3f(1, .85F, 0);
        point(p[CENTER]);
        GL11.glVertex3d(-p[CENTER][0], 0, p[CENTER][2]);
        GL11.glEnd();
        GL11.glPointSize(5);
        GL11.glBegin(GL11.GL_POINTS);
        for (double[] joint : p) point(joint);
        GL11.glEnd();
        target(key.rightFoot, p[FOOT]);
        target(key.leftFoot, p[FOOT + LEFT]);
    }

    /** Vermelho indica alvo fora do alcance. Exibir somente quando o pé está totalmente apoiado. */
    private void target(Pose.Foot foot, double[] actual) {
        if (foot.plant * key.weight < .999) return;
        double error = 0;
        for (int i = 0; i < 3; i++) {
            double d = foot.target[i] - actual[i];
            error += d * d;
        }
        if (error > .0001) GL11.glColor3f(1, .16F, .12F);
        else GL11.glColor3f(.2F, 1, .4F);
        GL11.glBegin(GL11.GL_LINES);
        point(actual);
        point(foot.target);
        GL11.glEnd();
        GL11.glPointSize(7);
        GL11.glBegin(GL11.GL_POINTS);
        point(foot.target);
        GL11.glEnd();
    }

    private void line(int a, int b) {
        point(samples[0].points[a]);
        point(samples[0].points[b]);
    }

    private static void point(double[] p) { GL11.glVertex3d(-p[0], p[1], p[2]); }
}
