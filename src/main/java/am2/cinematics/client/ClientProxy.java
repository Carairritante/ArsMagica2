package am2.cinematics.client;

import am2.cinematics.CommonProxy;
import am2.cinematics.network.CallMessage;
import am2.cinematics.network.EffortMessage;
import am2.cinematics.network.GameMessage;
import am2.cinematics.network.PlayMessage;
import am2.cinematics.network.RitualReportMessage;
import am2.cinematics.network.StopMessage;
import cpw.mods.fml.client.registry.ClientRegistry;
import cpw.mods.fml.common.FMLCommonHandler;
import net.minecraftforge.common.MinecraftForge;
import net.minecraftforge.client.ClientCommandHandler;

public class ClientProxy extends CommonProxy {
    private final ClientDirector director = new ClientDirector();
    private final RitualClient ritual = new RitualClient();
    private final CallClient calls = new CallClient();

    @Override
    public void init() {
        ClientCommandHandler.instance.registerCommand(new DirectorCommand(director));
        ClientRegistry.registerKeyBinding(director.skipKey);
        FMLCommonHandler.instance().bus().register(director);
        MinecraftForge.EVENT_BUS.register(director);
        FMLCommonHandler.instance().bus().register(ritual);
        MinecraftForge.EVENT_BUS.register(ritual);
        FMLCommonHandler.instance().bus().register(calls);
        MinecraftForge.EVENT_BUS.register(calls);
    }

    @Override
    public void report(RitualReportMessage message) {
        ritual.enqueue(message);
    }

    @Override
    public void game(GameMessage message) {
        director.enqueue(message);
    }

    @Override
    public void effort(EffortMessage message) {
        director.enqueue(message);
    }

    @Override
    public void call(CallMessage message) {
        calls.enqueue(message);
    }

    @Override
    public void play(PlayMessage message) {
        director.enqueue(message);
    }

    @Override
    public void stop(StopMessage message) {
        director.enqueue(message);
    }
}
