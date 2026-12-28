package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import net.minecraft.client.model.ModelBase;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.client.model.ModelRenderer;
import net.minecraft.client.renderer.entity.RenderPlayer;
import org.lwjgl.opengl.GL11;

/**
 * Wrap the actual skin and standard armour parts only during this player's render.
 * ModelBiped sets the angles AFTER RenderPlayerEvent.Pre, so apply them at draw time.
 * All three layers use their original textures, visibility and render passes.
 */
final class GoldenModel {
    private final Pose.Key pose = new Pose.Key();
    private final LimbBender bender = new LimbBender();
    private final Stance stance = new Stance(pose);
    private final ModelBase owner = new ModelBase() {};
    private final Layer skin = new Layer(), chest = new Layer(), leggings = new Layer();

    void begin(RenderPlayer renderer, Pose.Key key) {
        end();
        pose.copy(key);
        skin.attach(renderer.modelBipedMain);
        if (renderer.modelArmorChestplate != renderer.modelBipedMain) chest.attach(renderer.modelArmorChestplate);
        if (renderer.modelArmor != renderer.modelBipedMain && renderer.modelArmor != renderer.modelArmorChestplate)
            leggings.attach(renderer.modelArmor);
    }

    void end() {
        skin.detach();
        chest.detach();
        leggings.detach();
    }

    private final class Layer {
        ModelBiped model;
        final Part right = new Part(pose.right, false), left = new Part(pose.left, false);
        final Part body = new Part(null, false), head = new Part(null, true), hat = new Part(null, true);

        void attach(ModelBiped b) {
            if (b == null || b.bipedRightArm == null || b.bipedLeftArm == null || b.bipedBody == null
                    || b.bipedHead == null || b.bipedHeadwear == null) return;
            model = b;
            b.bipedRightArm = right.wrap(b.bipedRightArm);
            b.bipedLeftArm = left.wrap(b.bipedLeftArm);
            b.bipedBody = body.wrap(b.bipedBody);
            b.bipedHead = head.wrap(b.bipedHead);
            b.bipedHeadwear = hat.wrap(b.bipedHeadwear);
        }

        void detach() {
            if (model == null) return;
            model.bipedRightArm = right.unwrap();
            model.bipedLeftArm = left.unwrap();
            model.bipedBody = body.unwrap();
            model.bipedHead = head.unwrap();
            model.bipedHeadwear = hat.unwrap();
            model = null;
        }
    }

    private final class Part extends ModelRenderer {
        private final double[] target;
        private final float[] angles = new float[3];
        private final boolean face;
        private ModelRenderer original;

        Part(double[] arm, boolean face) {
            super(GoldenModel.this.owner, 0, 0);
            this.target = arm;
            this.face = face;
        }

        Part wrap(ModelRenderer source) {
            original = source;
            showModel = source.showModel;
            isHidden = source.isHidden;
            setRotationPoint(source.rotationPointX, source.rotationPointY, source.rotationPointZ);
            rotateAngleX = source.rotateAngleX;
            rotateAngleY = source.rotateAngleY;
            rotateAngleZ = source.rotateAngleZ;
            cubeList.addAll(source.cubeList);
            childModels = source.childModels;
            return this;
        }

        ModelRenderer unwrap() {
            ModelRenderer part = original;
            original = null;
            childModels = null;
            cubeList.clear();
            return part;
        }

        private void shoulder() {
            angles[0] = blend(rotateAngleX, target[0]);
            angles[1] = blend(rotateAngleY, target[1]);
            angles[2] = blend(rotateAngleZ, target[2]);
        }

        private float blend(float current, double degrees) {
            return (float)(current + (Math.toRadians(degrees) - current) * pose.weight);
        }

        @Override public void render(float scale) {
            if (isHidden || !showModel) return;
            stance.torso();
            try {
                if (target != null) {
                    shoulder();
                    bender.render(this, angles, Math.toRadians(target[Pose.ELBOW] * pose.weight), 1, 0);
                } else {
                    drawRigid(scale);
                }
            } finally {
                stance.end();
            }
        }

        private void drawRigid(float scale) {
            float x = original.rotateAngleX, y = original.rotateAngleY, z = original.rotateAngleZ;
            float px = original.rotationPointX, py = original.rotationPointY, pz = original.rotationPointZ;
            boolean shown = original.showModel;
            try {
                original.showModel = showModel;
                original.setRotationPoint(rotationPointX, rotationPointY, rotationPointZ);
                original.rotateAngleX = rotateAngleX;
                original.rotateAngleY = rotateAngleY;
                original.rotateAngleZ = rotateAngleZ;
                if (face) {
                    original.rotateAngleX += Math.toRadians((pose.head - pose.waist) * pose.weight);
                    original.rotateAngleY -= Math.toRadians(pose.chestYaw * pose.weight);
                    original.rotateAngleZ -= Math.toRadians(.65 * pose.chestRoll * pose.weight);
                }
                original.render(scale);
            } finally {
                original.setRotationPoint(px, py, pz);
                original.rotateAngleX = x;
                original.rotateAngleY = y;
                original.rotateAngleZ = z;
                original.showModel = shown;
            }
        }

        // Vanilla attaches the held item and helmet here, outside the skin's render pass.
        @Override public void postRender(float scale) {
            if (isHidden || !showModel) return;
            stance.transform();
            if (target == null) {
                float x = rotateAngleX, y = rotateAngleY, z = rotateAngleZ;
                try {
                    if (face) {
                        rotateAngleX += Math.toRadians((pose.head - pose.waist) * pose.weight);
                        rotateAngleY -= Math.toRadians(pose.chestYaw * pose.weight);
                        rotateAngleZ -= Math.toRadians(.65 * pose.chestRoll * pose.weight);
                    }
                    super.postRender(scale);
                } finally {
                    rotateAngleX = x;
                    rotateAngleY = y;
                    rotateAngleZ = z;
                }
                return;
            }
            shoulder();
            GL11.glTranslatef(rotationPointX * scale, rotationPointY * scale, rotationPointZ * scale);
            GL11.glRotated(Math.toDegrees(angles[2]), 0, 0, 1);
            GL11.glRotated(Math.toDegrees(angles[1]), 0, 1, 0);
            GL11.glRotated(Math.toDegrees(angles[0]), 1, 0, 0);
            GL11.glTranslated(0, LimbBender.ELBOW * scale, 0);
            GL11.glRotated(target[Pose.ELBOW] * pose.weight, 1, 0, 0);
            GL11.glTranslated(0, -LimbBender.ELBOW * scale, 0);
        }
    }
}
