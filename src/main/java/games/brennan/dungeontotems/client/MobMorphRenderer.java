package games.brennan.dungeontotems.client;

import com.mojang.blaze3d.vertex.PoseStack;
import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.morph.MorphFlight;
import games.brennan.dungeontotems.morph.Morphs;
import net.minecraft.client.Minecraft;
import net.minecraft.client.multiplayer.ClientLevel;
import net.minecraft.client.renderer.entity.EntityRenderer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.EntityType;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.ambient.Bat;
import net.minecraft.world.entity.player.Player;
import net.neoforged.api.distmarker.Dist;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.client.event.ClientTickEvent;
import net.neoforged.neoforge.client.event.RenderLivingEvent;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Draws a morphed mob (a mob that uses totems, Morphing or Zombified) as its form, the way
 * {@link MorphRenderer} does a player: its own model is cancelled and a client-only dummy of the form
 * is drawn in its place, following the mob's position, turn and walk. A mob has none of a player's
 * form moves, so the dummy only walks.
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID, value = Dist.CLIENT)
public final class MobMorphRenderer {

    /** One dummy per morphed mob, by entity id, rebuilt when its form changes. */
    private static final Map<Integer, LivingEntity> DUMMIES = new ConcurrentHashMap<>();

    private MobMorphRenderer() {}

    /** The mob's form changed (or ended): its dummy is rebuilt on the next frame. */
    static void forget(LivingEntity mob) {
        DUMMIES.remove(mob.getId());
    }

    @SubscribeEvent
    @SuppressWarnings("unchecked")
    public static void onRenderLiving(RenderLivingEvent.Pre<?, ?> event) {
        LivingEntity mob = event.getEntity();
        if (mob instanceof Player) return; // MorphRenderer draws players
        LivingEntity dummy = dummyFor(mob);
        if (dummy == null) return;

        event.setCanceled(true);
        poseLike(dummy, mob);
        EntityRenderer<Entity> renderer =
            (EntityRenderer<Entity>) Minecraft.getInstance().getEntityRenderDispatcher().getRenderer(dummy);
        float yaw = mob.getYRot();
        renderer.render(dummy, yaw, event.getPartialTick(), event.getPoseStack(), event.getMultiBufferSource(), event.getPackedLight());
    }

    /** Each tick the dummy walks as far as its mob did; dummies of mobs gone from the level are dropped. */
    @SubscribeEvent
    public static void onClientTick(ClientTickEvent.Post event) {
        ClientLevel level = Minecraft.getInstance().level;
        if (level == null) {
            DUMMIES.clear();
            return;
        }
        DUMMIES.entrySet().removeIf(entry -> {
            if (!(level.getEntity(entry.getKey()) instanceof LivingEntity mob) || mob.isRemoved()) return true;
            LivingEntity dummy = entry.getValue();
            dummy.setOldPosAndRot();
            dummy.setPos(mob.getX(), mob.getY(), mob.getZ());
            dummy.tickCount++;
            dummy.calculateEntityAnimation(MorphFlight.flies(dummy.getType()));
            return false;
        });
    }

    @Nullable
    private static LivingEntity dummyFor(LivingEntity mob) {
        EntityType<?> form = Morphs.formOf(mob).orElse(null);
        if (form == null) {
            DUMMIES.remove(mob.getId());
            return null;
        }
        LivingEntity existing = DUMMIES.get(mob.getId());
        if (existing != null && existing.getType() == form) return existing;
        if (!(form.create(mob.level()) instanceof LivingEntity created)) return null;
        if (created instanceof Bat bat) bat.setResting(false); // a new bat hangs upside down
        created.setSilent(true);
        created.setPos(mob.getX(), mob.getY(), mob.getZ());
        created.setOldPosAndRot();
        DUMMIES.put(mob.getId(), created);
        return created;
    }

    /** Copies body and head turn, look, motion state and worn items from the mob. */
    private static void poseLike(LivingEntity dummy, LivingEntity mob) {
        dummy.setYRot(mob.getYRot());
        dummy.yRotO = mob.yRotO;
        dummy.setXRot(mob.getXRot());
        dummy.xRotO = mob.xRotO;
        dummy.yBodyRot = mob.yBodyRot;
        dummy.yBodyRotO = mob.yBodyRotO;
        dummy.yHeadRot = mob.yHeadRot;
        dummy.yHeadRotO = mob.yHeadRotO;
        dummy.setOnGround(mob.onGround());
        dummy.setInvisible(mob.isInvisible());
        dummy.hurtTime = mob.hurtTime;
        dummy.deathTime = mob.deathTime;
        for (EquipmentSlot slot : EquipmentSlot.values()) {
            if (slot.getType() == EquipmentSlot.Type.ANIMAL_ARMOR) continue;
            dummy.setItemSlot(slot, mob.getItemBySlot(slot));
        }
    }
}
