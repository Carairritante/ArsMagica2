package am2.spell;

import am2.LogHelper;
import am2.texture.ResourceManager;
import cpw.mods.fml.relauncher.Side;
import cpw.mods.fml.relauncher.SideOnly;
import net.minecraft.client.renderer.texture.IIconRegister;
import net.minecraft.init.Items;
import net.minecraft.util.IIcon;

import java.io.BufferedReader;
import java.io.FileNotFoundException;
import java.io.IOException;
import java.io.InputStream;
import java.io.InputStreamReader;
import java.nio.charset.StandardCharsets;
import java.util.ArrayList;
import java.util.List;

@SideOnly(Side.CLIENT)
public class SpellTextureHelper{
	public static final SpellTextureHelper instance = new SpellTextureHelper();

	private IIcon[] icons;
	private static final String iconsList = "/assets/arsmagica2/spell_icons.txt";

	private SpellTextureHelper(){
	}

	public void loadAllIcons(IIconRegister register){
		List<String> resources;
		try{
			resources = getResourceListing();
			if (resources.size() == 0){
				LogHelper.error("No spell IIcons found?!?");
			}else{
				LogHelper.info("Located %d spell IIcons", resources.size());
			}
			icons = new IIcon[resources.size()];
			int count = 0;
			for (String s : resources){
				icons[count++] = ResourceManager.RegisterTexture(s, register);
			}
		}catch (Throwable e){
			if (icons == null)
				icons = new IIcon[0];
			e.printStackTrace();
		}

	}

	/**
	 * The icons in the order of spell_icons.txt. A spell keeps only its icon's place in this list,
	 * so new icons go at the end. A line "name=other" is an icon that shows the picture of another.
	 */
	public static List<String> getResourceListing() throws IOException{
		InputStream in = SpellTextureHelper.class.getResourceAsStream(iconsList);
		if (in == null) throw new FileNotFoundException(iconsList);
		List<String> toReturn = new ArrayList<String>();
		try (BufferedReader reader = new BufferedReader(new InputStreamReader(in, StandardCharsets.UTF_8))){
			String line;
			while ((line = reader.readLine()) != null){
				if (!line.isEmpty()) toReturn.add("spells/icons/" + line.substring(line.indexOf('=') + 1));
			}
		}
		return toReturn;
	}

	public IIcon getIcon(int index){
		if (icons.length == 0)
			return Items.diamond_sword.getIconFromDamage(0);
		if (index < 0 || index >= icons.length) index = 0;
		return icons[index];
	}

	public IIcon[] getAllIcons(){
		return icons;
	}
}
