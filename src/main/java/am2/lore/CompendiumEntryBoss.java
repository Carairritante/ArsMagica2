package am2.lore;

import am2.guis.GuiArcaneCompendium;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.Minecraft;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityList;
import net.minecraft.item.ItemStack;
import net.minecraft.world.World;
import org.w3c.dom.Node;

import java.lang.reflect.Constructor;
import java.lang.reflect.InvocationTargetException;

public class CompendiumEntryBoss extends CompendiumEntry{

	public CompendiumEntryBoss(){
		super(CompendiumEntryTypes.instance.BOSS);
	}

	private String picture;

	@Override
	protected void parseEx(Node node){
		for (Node child = node.getFirstChild(); child != null; child = child.getNextSibling()){
			if (child.getNodeName().equals("picture")) picture = child.getTextContent().trim();
		}
	}

	/** Name of the picture in textures/guis/compendium shown instead of the creature, or null. */
	public String getPicture(){
		return picture;
	}

	@Override
	@SideOnly(Side.CLIENT)
	protected GuiArcaneCompendium getCompendiumGui(String searchID, int meta){
		String modEntityID = "arsmagica2." + searchID;
		Class entityClass = (Class)EntityList.stringToClassMapping.get(modEntityID);
		if (entityClass != null){
			try{
				Constructor ctor = entityClass.getConstructor(World.class);
				return new GuiArcaneCompendium((Entity)ctor.newInstance(Minecraft.getMinecraft().theWorld));
			}catch (InstantiationException e){
				e.printStackTrace();
			}catch (IllegalAccessException e){
				e.printStackTrace();
			}catch (NoSuchMethodException e){
				e.printStackTrace();
			}catch (SecurityException e){
				e.printStackTrace();
			}catch (IllegalArgumentException e){
				e.printStackTrace();
			}catch (InvocationTargetException e){
				e.printStackTrace();
			}
		}
		return new GuiArcaneCompendium(searchID);
	}


	@Override
	public ItemStack getRepresentItemStack(String searchID, int meta){
		return null;
	}

}
