from pathlib import Path
def write(name,code):
 p=Path('mocks/'+name.replace('.','/')+'.java')
 p.parent.mkdir(parents=True,exist_ok=True)
 p.write_text('package '+name.rsplit('.',1)[0]+';\n'+code)
def mc(name,code):
 write('net.minecraft.'+name,code)
write('cpw.mods.fml.relauncher.Side','public enum Side {CLIENT,SERVER}')
write('cpw.mods.fml.relauncher.SideOnly','public @interface SideOnly{Side value();}')
write('am2.api.items.armor.ArmorTextureEvent','public class ArmorTextureEvent {public String texture;public ArmorTextureEvent(int i,int j){}}')
write('am2.armor.infusions.GenericImbuement','public class GenericImbuement{public static String thaumcraftNodeReveal;}')
write('am2.armor.ArmorHelper','public class ArmorHelper{public static boolean isInfusionPreset(net.minecraft.item.ItemStack s,String name){return false;}}')
write('am2.playerextensions.AffinityData','''import am2.api.spell.enums.Affinity;
public class AffinityData{
 public static AffinityData For(net.minecraft.entity.EntityLivingBase p){return p.data;}
 public Affinity[] pair=new Affinity[2]; public Affinity[] getHighestAffinities(){return pair;}
}''')
for path in ['am2.items.ItemSpellBook','am2.items.ItemSpellStaff','am2.api.spell.ItemSpellBase']:
 write(path,'public class '+path.split('.')[-1]+' extends net.minecraft.item.Item{}')
mc('entity.Entity','public class Entity{public int ticksExisted; public boolean sneak,riding; public boolean isSneaking(){return sneak;}public boolean isRiding(){return riding;}}')
mc('entity.EntityLivingBase','''public class EntityLivingBase extends Entity {
 public am2.playerextensions.AffinityData data;
 public net.minecraft.item.ItemStack held;public net.minecraft.item.ItemStack getHeldItem(){return held;}}''')
mc('entity.player.EntityPlayer','''import net.minecraft.item.*;
public class EntityPlayer extends net.minecraft.entity.EntityLivingBase{
 public EntityPlayer inventory=this;public ItemStack[] armorInventory=new ItemStack[4];
 public ItemStack using;public boolean eat;
 public ItemStack getItemInUse(){return using;} public int getItemInUseCount(){return using!=null?2:0;} public boolean isEating(){return eat;}}''')
mc('item.EnumAction','public enum EnumAction {none,block,bow}')
mc('item.Item','public class Item{}')
mc('item.ItemArmor','''import net.minecraft.entity.*;import net.minecraft.client.model.ModelBiped;
public class ItemArmor extends Item{
 public static enum ArmorMaterial {GOLD,IRON}
 public int maxStackSize,renderIndex;
 public void addInformation(ItemStack s,net.minecraft.entity.player.EntityPlayer p,java.util.List lines,boolean advanced){}
 public ItemArmor(ArmorMaterial m,int i,int j){renderIndex=i;}
 public void setTextureName(String n){} public void setUnlocalizedName(String n){} public void setMaxDamage(int d){}
 public int getItemEnchantability(){return 0;}public String getArmorTexture(ItemStack s,Entity e,int a,String b){return "";}
 public boolean hasEffect(ItemStack s,int pass){return false;} public ModelBiped getArmorModel(EntityLivingBase e,ItemStack s,int i){return null;}
}''')
mc('item.ItemStack','''public class ItemStack{public net.minecraft.nbt.NBTTagCompound stackTagCompound;
 public Item item;public ItemStack(Item i){item=i;}public Item getItem(){return item;} public EnumAction getItemUseAction(){return EnumAction.none;}
 public void damageItem(int n,net.minecraft.entity.EntityLivingBase e){}
 public boolean hasTagCompound(){return stackTagCompound!=null;}}''')
mc('nbt.NBTTagCompound','public class NBTTagCompound {public boolean hasKey(String s){return false;}public Object getTag(String s){return null;}public String getString(String s){return s;}}')
mc('util.DamageSource','public class DamageSource{public static DamageSource onFire,fall,inWall,drown,starve,outOfWorld,magic;}')
mc('util.MathHelper','public class MathHelper{public static float clamp_float(float x,float a,float b){return Math.max(a,Math.min(b,x));}}')
write('net.minecraftforge.common.ISpecialArmor','''import net.minecraft.item.*;import net.minecraft.entity.*;import net.minecraft.util.*;
public interface ISpecialArmor{
 public static class ArmorProperties{public ArmorProperties(int i,double d,int m){}}
 int getArmorDisplay(net.minecraft.entity.player.EntityPlayer p,ItemStack s,int a);
 ArmorProperties getProperties(EntityLivingBase l, ItemStack s,DamageSource src,double d,int a);
 void damageArmor(EntityLivingBase l,ItemStack s,DamageSource src,int d,int a);}''')
write('net.minecraftforge.common.MinecraftForge','public class MinecraftForge {public static MinecraftForge EVENT_BUS; public void post(Object o){}}')
mc('client.Minecraft','''public class Minecraft{static Minecraft instance=new Minecraft();
 public static Minecraft getMinecraft(){return instance;}public net.minecraft.entity.player.EntityPlayer thePlayer;
 public Object currentScreen;public boolean inGameHasFocus;public Minecraft gameSettings=this,keyBindUseItem=this;
 public boolean getIsKeyPressed(){return false;}}''')
mc('client.model.ModelRenderer','''public class ModelRenderer{public float rotationPointX,rotationPointY,rotationPointZ,rotateAngleX,rotateAngleY,rotateAngleZ;}''')
mc('client.model.ModelBiped','''import net.minecraft.entity.Entity;
public class ModelBiped{public boolean isSneak,isRiding,aimedBow; public int heldItemRight,heldItemLeft;
public ModelRenderer bipedHead=new ModelRenderer(),bipedBody=new ModelRenderer(),bipedRightArm=new ModelRenderer(),bipedLeftArm=new ModelRenderer(),bipedRightLeg=new ModelRenderer(),bipedLeftLeg=new ModelRenderer();
public void setRotationAngles(float f,float g,float h,float y,float p,float u,Entity e){
 bipedHead.rotateAngleY=y; bipedHead.rotateAngleX=p; bipedBody.rotateAngleX=isSneak?.5f:0;
 bipedRightLeg.rotateAngleX=g; bipedLeftLeg.rotateAngleX=-g;bipedRightArm.rotateAngleX=-g;bipedLeftArm.rotateAngleX=g;
 bipedLeftLeg.rotationPointY=bipedRightLeg.rotationPointY=12;
 bipedLeftArm.rotationPointX=5;bipedRightArm.rotationPointX=-5;
}public void render(Entity e,float f,float g,float h,float y,float p,float u){}}
''')
mc('client.renderer.Tessellator','''public class Tessellator{public static Tessellator instance=new Tessellator();
 public static int count,colors,uv,draws;public static long sum;public boolean open;
 public void startDrawingQuads(){assert !open;open=true;}
 public void draw(){assert open;open=false;draws++;}
 public void setColorOpaque(int r,int g,int b){assert (r|g|b)<256&&(r|g|b)>=0;colors++;sum+=r*65536L+g*256+b;}
 public void addVertex(double x,double y,double z){assert open&&Double.isFinite(x+y+z);count++;}
 public void addVertexWithUV(double x,double y,double z,double u,double v){addVertex(x,y,z);uv++;}}
''')
mc('client.renderer.OpenGlHelper','''public class OpenGlHelper{public static float lastBrightnessX=18,lastBrightnessY=32,max;public static int lightmapTexUnit=1;
 public static void setLightmapTextureCoords(int i,float x,float y){lastBrightnessX=x;lastBrightnessY=y; max=Math.max(max,x);}}''')
write('org.lwjgl.opengl.GL11','''public class GL11{public static int depth,mode;
 public static final int GL_DEPTH_FUNC=1,GL_EQUAL=2,GL_CURRENT_BIT=4,GL_ENABLE_BIT=8,GL_LIGHTING_BIT=16,GL_TEXTURE_2D=32,GL_LIGHTING=64;
 public static void glPushMatrix(){depth++;}public static void glPushAttrib(int x){depth++;}
 public static void glPopMatrix(){depth--;}public static void glPopAttrib(){depth--;}
 public static int glGetInteger(int i){return mode;}public static void glDisable(int i){}
 public static void glScalef(float a,float b,float c){}
}''')
mc('util.StatCollector','''import java.util.*;
public class StatCollector{
 public static Map<String,String> lang=new HashMap<String,String>();
 public static String translateToLocal(String k){if(!lang.containsKey(k))throw new AssertionError(k);return lang.get(k);}
 public static String translateToLocalFormatted(String k,Object...args){return String.format(Locale.ROOT,translateToLocal(k),args);}
}''')
