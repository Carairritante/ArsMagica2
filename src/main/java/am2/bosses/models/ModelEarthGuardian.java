package am2.bosses.models;

import am2.entities.renderers.AM2ModelRenderer;
import net.minecraft.client.model.ModelBase;

/** The old boxes of the Earth Guardian. It is drawn by am2.client.guardian.EarthBody; these are only for what asks its renderer for a model. */
public class ModelEarthGuardian extends ModelBase{
	//fields
	AM2ModelRenderer Core2;
	AM2ModelRenderer Rod3;
	AM2ModelRenderer Rod4;
	AM2ModelRenderer Rod2;
	AM2ModelRenderer Rod1;
	AM2ModelRenderer Core1;
	AM2ModelRenderer LeftShoulder1;
	AM2ModelRenderer Shoulders;
	AM2ModelRenderer RightArmUpper;
	AM2ModelRenderer LeftArm1;
	AM2ModelRenderer RightArmLower;
	AM2ModelRenderer LeftArm2;
	AM2ModelRenderer RodMain;
	AM2ModelRenderer Neck;
	AM2ModelRenderer Head;
	AM2ModelRenderer LeftShoulder2;
	AM2ModelRenderer RightShoulder2;
	AM2ModelRenderer RightShoulder1;
	AM2ModelRenderer Rock1;
	AM2ModelRenderer Rock2;
	AM2ModelRenderer Rock3;

	public ModelEarthGuardian(){
		textureWidth = 64;
		textureHeight = 64;

		Core2 = new AM2ModelRenderer(this, 33, 2);
		Core2.addBox(-3F, -3F, -3F, 6, 6, 6);
		Core2.setRotationPoint(0F, -2F, 0F);
		Core2.setTextureSize(64, 64);
		Core2.mirror = true;
		setRotation(Core2, -0.7853982F, -1.570796F, 0.7853982F);
		Core2.mirror = false;

		Rod3 = new AM2ModelRenderer(this, 42, 31);
		Rod3.addBox(-2.5F, -5F, 1.5F, 1, 10, 1);
		Rod3.setRotationPoint(0F, 11F, 0F);
		Rod3.setTextureSize(64, 64);
		Rod3.mirror = true;
		setRotation(Rod3, 0F, 0F, 0F);
		Rod3.mirror = false;

		Rod4 = new AM2ModelRenderer(this, 42, 31);
		Rod4.addBox(1.5F, -5F, 1.5F, 1, 10, 1);
		Rod4.setRotationPoint(0F, 11F, 0F);
		Rod4.setTextureSize(64, 64);
		Rod4.mirror = true;
		setRotation(Rod4, 0F, 0F, 0F);
		Rod4.mirror = false;

		Rod2 = new AM2ModelRenderer(this, 42, 31);
		Rod2.addBox(-2.5F, -5F, -2.5F, 1, 10, 1);
		Rod2.setRotationPoint(0F, 11F, 0F);
		Rod2.setTextureSize(64, 64);
		Rod2.mirror = true;
		setRotation(Rod2, 0F, 0F, 0F);
		Rod2.mirror = false;

		Rod1 = new AM2ModelRenderer(this, 42, 31);
		Rod1.addBox(1.5F, -5F, -2.5F, 1, 10, 1);
		Rod1.setRotationPoint(0F, 11F, 0F);
		Rod1.setTextureSize(64, 64);
		Rod1.mirror = true;
		setRotation(Rod1, 0F, 0F, 0F);
		Rod1.mirror = false;

		Core1 = new AM2ModelRenderer(this, 33, 2);
		Core1.addBox(-3F, -3F, -3F, 6, 6, 6);
		Core1.setRotationPoint(0F, -2F, 0F);
		Core1.setTextureSize(64, 64);
		Core1.mirror = true;
		setRotation(Core1, -0.7853982F, -1.570796F, -0.7853982F);
		Core1.mirror = false;

		LeftShoulder1 = new AM2ModelRenderer(this, 0, 31);
		LeftShoulder1.addBox(-1F, -1F, -4F, 8, 8, 8);
		LeftShoulder1.setRotationPoint(2.5F, -7F, 0F);
		LeftShoulder1.setTextureSize(64, 64);
		LeftShoulder1.mirror = true;
		setRotation(LeftShoulder1, 0F, 0F, -0.6108652F);
		LeftShoulder1.mirror = false;

		Shoulders = new AM2ModelRenderer(this, 0, 21);
		Shoulders.addBox(-5F, -3F, -3F, 10, 3, 6);
		Shoulders.setRotationPoint(0F, -7F, 0F);
		Shoulders.setTextureSize(64, 64);
		Shoulders.mirror = true;
		setRotation(Shoulders, 0F, 0F, 0F);
		Shoulders.mirror = false;

		RightArmUpper = new AM2ModelRenderer(this, 33, 18);
		RightArmUpper.addBox(-8.5F, 3F, -2F, 4, 8, 4);
		RightArmUpper.setRotationPoint(-2.5F, -7F, 0F);
		RightArmUpper.setTextureSize(64, 64);
		RightArmUpper.mirror = true;
		setRotation(RightArmUpper, 0F, 0F, 0F);
		RightArmUpper.mirror = false;

		LeftArm1 = new AM2ModelRenderer(this, 33, 18);
		LeftArm1.addBox(4.5F, 3F, -2F, 4, 8, 4);
		LeftArm1.setRotationPoint(2.5F, -7F, 0F);
		LeftArm1.setTextureSize(64, 64);
		LeftArm1.mirror = true;
		setRotation(LeftArm1, 0F, 0F, 0F);
		LeftArm1.mirror = false;

		RightArmLower = new AM2ModelRenderer(this, 50, 17);
		RightArmLower.addBox(-8F, 11F, -1.5F, 3, 10, 3);
		RightArmLower.setRotationPoint(-2.5F, -7F, 0F);
		RightArmLower.setTextureSize(64, 64);
		RightArmLower.mirror = true;
		setRotation(RightArmLower, 0F, 0F, 0F);
		RightArmLower.mirror = false;

		LeftArm2 = new AM2ModelRenderer(this, 50, 17);
		LeftArm2.addBox(5F, 11F, -1.5F, 3, 10, 3);
		LeftArm2.setRotationPoint(2.5F, -7F, 0F);
		LeftArm2.setTextureSize(64, 64);
		LeftArm2.mirror = true;
		setRotation(LeftArm2, 0F, 0F, 0F);
		LeftArm2.mirror = false;

		RodMain = new AM2ModelRenderer(this, 33, 31);
		RodMain.addBox(-1F, -7F, -1F, 2, 16, 2);
		RodMain.setRotationPoint(0F, 11F, 0F);
		RodMain.setTextureSize(64, 64);
		RodMain.mirror = true;
		setRotation(RodMain, 0F, 0F, 0F);
		RodMain.mirror = false;

		Neck = new AM2ModelRenderer(this, 0, 15);
		Neck.addBox(-2F, -1F, -2F, 4, 1, 4);
		Neck.setRotationPoint(0F, -10F, 0F);
		Neck.setTextureSize(64, 64);
		Neck.mirror = true;
		setRotation(Neck, 0F, 0F, 0F);
		Neck.mirror = false;

		Head = new AM2ModelRenderer(this, 0, 0);
		Head.addBox(-4F, -6F, -4F, 8, 6, 8);
		Head.setRotationPoint(0F, -11F, 0F);
		Head.setTextureSize(64, 64);
		Head.mirror = true;
		setRotation(Head, 0F, 0F, 0F);
		Head.mirror = false;

		LeftShoulder2 = new AM2ModelRenderer(this, 0, 48);
		LeftShoulder2.addBox(0F, 0F, -5F, 6, 6, 10);
		LeftShoulder2.setRotationPoint(2.5F, -7F, 0F);
		LeftShoulder2.setTextureSize(64, 64);
		LeftShoulder2.mirror = true;
		setRotation(LeftShoulder2, 0F, 0F, -0.6108652F);
		LeftShoulder2.mirror = false;

		RightShoulder2 = new AM2ModelRenderer(this, 0, 48);
		RightShoulder2.addBox(-6F, 0F, -5F, 6, 6, 10);
		RightShoulder2.setRotationPoint(-2.5F, -7F, 0F);
		RightShoulder2.setTextureSize(64, 64);
		RightShoulder2.mirror = true;
		setRotation(RightShoulder2, 0F, 0F, 0.6108652F);
		RightShoulder2.mirror = false;

		RightShoulder1 = new AM2ModelRenderer(this, 0, 31);
		RightShoulder1.addBox(-7F, -1F, -4F, 8, 8, 8);
		RightShoulder1.setRotationPoint(-2.5F, -7F, 0F);
		RightShoulder1.setTextureSize(64, 64);
		RightShoulder1.mirror = true;
		setRotation(RightShoulder1, 0F, 0F, 0.6108652F);
		RightShoulder1.mirror = false;

		Rock1 = new AM2ModelRenderer(this, 0, 31);
		Rock1.addBox(-2F, 17.76F, -4F, 7, 8, 8);
		Rock1.setRotationPoint(2.5F, -7F, 0F);
		Rock1.setTextureSize(64, 64);
		Rock1.mirror = true;
		setRotation(Rock1, 0F, 0F, 0F);
		Rock2 = new AM2ModelRenderer(this, 1, 32);
		Rock2.addBox(-10F, 18.76F, -4F, 8, 6, 7);
		Rock2.setRotationPoint(2.5F, -7F, 0F);
		Rock2.setTextureSize(64, 64);
		Rock2.mirror = true;
		setRotation(Rock2, 0F, 0F, 0F);
		Rock3 = new AM2ModelRenderer(this, 1, 32);
		Rock3.addBox(-6F, 16.76F, -2F, 8, 6, 7);
		Rock3.setRotationPoint(2.5F, -7F, 0F);
		Rock3.setTextureSize(64, 64);
		Rock3.mirror = true;
		setRotation(Rock3, 0F, 0F, 0F);
		Rock3.mirror = false;

		RightShoulder1.storeRestRotations();
		RightShoulder2.storeRestRotations();
		RightArmUpper.storeRestRotations();
		RightArmLower.storeRestRotations();

		LeftShoulder1.storeRestRotations();
		LeftShoulder2.storeRestRotations();
		LeftArm1.storeRestRotations();
		LeftArm2.storeRestRotations();

		Rod1.storeRestRotations();
		Rod2.storeRestRotations();
		Rod3.storeRestRotations();
		Rod4.storeRestRotations();
		RodMain.storeRestRotations();

		Rock1.storeRestRotations();
		Rock2.storeRestRotations();
		Rock3.storeRestRotations();
	}

	private void setRotation(AM2ModelRenderer model, float x, float y, float z){
		model.rotateAngleX = x;
		model.rotateAngleY = y;
		model.rotateAngleZ = z;
	}

}
