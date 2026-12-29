package am2.client.armor;
import am2.armor.*;
import java.nio.file.*;
import java.nio.charset.StandardCharsets;
import java.util.*;
import net.minecraft.item.*;
import net.minecraft.util.StatCollector;
import net.minecraft.entity.player.EntityPlayer;

public final class TooltipTest {
    static ItemStack armor(int type,ArsMagicaArmorMaterial m){
        return new ItemStack(type==0?new ItemMageHood(ItemArmor.ArmorMaterial.GOLD,m,7,type):new AMArmor(ItemArmor.ArmorMaterial.GOLD,m,7,type));
    }

    static List<String> tooltip(ItemStack stack,EntityPlayer player,boolean advanced){
        List<String> lines=new ArrayList<>();
        ((AMArmor)stack.getItem()).addInformation(stack,player,lines,advanced);
        assert stack.stackTagCompound==null;
        return lines;
    }

    public static void main(String[] args) throws Exception {
        for(String lang:new String[]{"pt_BR","en_US"}){
            StatCollector.lang.clear();
            for(String line:Files.readAllLines(Paths.get(args[0],lang+".lang"),StandardCharsets.UTF_8)){
                if(!line.startsWith("am2.tooltip.mage."))continue;
                String[] parts=line.split("=",2);
                assert StatCollector.lang.put(parts[0],parts[1])==null;
            }
            assert StatCollector.lang.size()==9;
            EntityPlayer player=new EntityPlayer();
            for(int t=0;t<4;t++){
                ItemStack piece=armor(t,ArsMagicaArmorMaterial.MAGE);
                List<String> preview=tooltip(piece,null,false);
                assert preview.size()==7 && preview.get(2).contains("4 ") && !preview.get(2).contains("/4");
                assert preview.get(0).endsWith(new int[]{10,14,18,10}[t]+"%");
                assert preview.get(3).contains("+5%") && preview.get(4).contains("+25%");
                assert preview.get(5).contains("-20%") && preview.get(6).contains("-25%");
                for(int mask=0;mask<16;mask++){
                    for(int i=0;i<4;i++) player.armorInventory[i]=(mask&(1<<i))!=0?
                        armor(3-i,ArsMagicaArmorMaterial.MAGE):i==0?null:armor(3-i,ArsMagicaArmorMaterial.BATTLEMAGE);
                    List<String> inv=tooltip(piece,player,false);
                    assert tooltip(piece,player,true).equals(inv);
                    assert inv.size()==7 && inv.get(2).contains(Integer.bitCount(mask)+"/4");
                    for(int i=3;i<7;i++)assert inv.get(i).startsWith(mask==15?"§a":"§7");
                    if(t==1 && mask==15)System.out.println(lang+" "+inv);
                }
                for(ArsMagicaArmorMaterial m:ArsMagicaArmorMaterial.values())
                    if(m!=ArsMagicaArmorMaterial.MAGE)assert tooltip(armor(t,m),player,false).isEmpty();
            }
        }
        System.out.println("PASS tooltips, empty preview, mixed equipment, both languages and advanced flag");
    }
}
