package am2.client.armor;
import am2.armor.*;
import am2.api.spell.enums.Affinity;
import am2.playerextensions.AffinityData;
import net.minecraft.entity.player.EntityPlayer;
import net.minecraft.client.model.ModelBiped;
import net.minecraft.item.*;
import org.lwjgl.opengl.GL11;
import net.minecraft.client.renderer.OpenGlHelper;
import static net.minecraft.client.renderer.Tessellator.*;
public class Verify {
    static EntityPlayer player=new EntityPlayer();
    static ModelBiped[] set=new ModelBiped[4];
    static long render(int tick,int pieces,boolean overlay){
        count=colors=uv=draws=0;sum=0;
        GL11.mode=overlay?GL11.GL_EQUAL:0;
        player.ticksExisted=tick;player.sneak=tick%3==0;player.riding=tick%7==0;
        for(int i=0;i<4;i++) if((pieces & (1<<i))!=0){
            set[i].render(player,tick*.44f,(float)Math.sin(tick),tick+.5f,tick%6,tick%3,.0625f);
            assert GL11.depth==0 && !instance.open;
            assert OpenGlHelper.lastBrightnessX==18 && OpenGlHelper.lastBrightnessY==32;
        }
        assert draws==2*Integer.bitCount(pieces);
        assert count>0 && count%24==0;
        assert overlay?uv==count && colors==0:uv==0 && colors==count/4;
        return sum;
    }
    public static void main(String[] args){
        for(ArsMagicaArmorMaterial m:ArsMagicaArmorMaterial.values())for(int i=0;i<4;i++){
            AMArmor item=i==0?new ItemMageHood(ItemArmor.ArmorMaterial.GOLD,m,7,i):new AMArmor(ItemArmor.ArmorMaterial.GOLD,m,7,i);
            ModelBiped model=item.getArmorModel(player,new ItemStack(item),i);
            if(m==ArsMagicaArmorMaterial.MAGE){
                assert model!=null && model==MageVestments.forPiece(i);set[i]=model;
            }else assert model==null;
        }
        assert MageVestments.forPiece(-1)==null && MageVestments.forPiece(4)==null;
        long neutral=render(0,15,false);
        player.data=new AffinityData();
        assert render(1,15,false)==neutral;
        player.data.pair[1]=Affinity.FIRE;
        long fire=render(2,15,false);assert fire!=neutral;
        player.data.pair[0]=Affinity.WATER;
        long water=render(3,15,false);assert water!=fire;
        player.held=new ItemStack(new am2.items.ItemSpellBook());
        assert render(4,15,false)==water;
        player.eat=true;
        for(int i=5;i<=10;i++)render(i,15,false);
        assert sum!=water && OpenGlHelper.max==240;
        player.eat=false;
        for(int i=11;i<=18;i++)render(i,15,false);
        assert sum==water;
        for(int i=1;i<=15;i++)for(int j=0;j<40;j++)render(19+i*40+j,i,j%3==0);
        System.out.println("PASS material isolation, 15 combinations x 40 poses, overlay, affinity and casting, lightmap restore");
    }
}
