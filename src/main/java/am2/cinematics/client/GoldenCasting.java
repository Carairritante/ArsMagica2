package am2.cinematics.client;

import am2.cinematics.scene.Pose;
import am2.client.arsenal.ArsenalRenderer;
import am2.client.slash.SlashClient;
import am2.client.telekinesis.HandClient;
import net.minecraft.entity.player.EntityPlayer;

/** Read confirmed effects, never infer a cast from an equipped item. */
public final class GoldenCasting {
    private static final GoldenTimeline openings = new GoldenTimeline();

    private GoldenCasting() {}

    static void clear() { openings.clear(); }
    static void tick() { openings.tick(); }
    public static void tornado(int caster, int source, int age) { openings.tornado(caster, source, age); }
    public static void passage(int caster) { openings.passage(caster); }

    static boolean sample(EntityPlayer player, float partial, Pose.Key pose) {
        int id = player.getEntityId();
        return HandClient.colossusPose(player, partial, pose)
                || ArsenalRenderer.castingPose(id, player.dimension, partial, pose)
                || SlashClient.castingPose(id, pose)
                || openings.sample(id, partial, pose);
    }
}
