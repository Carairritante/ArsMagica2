package am2.models;

import am2.client.guardian.FireHelmBody;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityLivingBase;
import net.minecraft.item.ItemStack;

/** Where the game asks for the Fire Guardian's helm on someone's head. FireHelmBody draws it. */
public class ModelFireHelm extends ModelBiped{
	private ItemStack stack;

	/** The helm that is drawn next: the game asks for the model right before it draws it. */
	public ModelFireHelm wear(ItemStack stack){
		this.stack = stack;
		return this;
	}

	@Override
	public void render(Entity entity, float swing, float amount, float age, float yaw, float pitch, float scale){
		if (!(entity instanceof EntityLivingBase)) return;
		isSneak = entity.isSneaking();
		setRotationAngles(swing, amount, age, yaw, pitch, scale, entity);
		FireHelmBody.worn((EntityLivingBase)entity, stack, bipedHead, isChild, scale);
	}
}
