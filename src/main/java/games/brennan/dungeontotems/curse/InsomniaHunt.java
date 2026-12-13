package games.brennan.dungeontotems.curse;

import games.brennan.dungeontotems.DungeonTotems;
import games.brennan.dungeontotems.api.DungeonTotemsApi;
import games.brennan.dungeontotems.mixin.PhantomAccessor;
import net.minecraft.core.BlockPos;
import net.minecraft.nbt.CompoundTag;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.sounds.SoundEvents;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.LivingEntity;
import net.minecraft.world.entity.monster.Phantom;
import net.minecraft.world.entity.player.Player;
import net.minecraft.world.phys.AABB;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.EntityTickEvent;

import javax.annotation.Nullable;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Insomnia's phantoms hunt the one who called them. Each keeps circling over its quarry, so it keeps pace with
 * someone on the move (a rider on Dungeon Train), waits while the quarry is under cover, screeching now and then
 * so they know, and swoops once the quarry steps into the open ({@link InsomniaHuntRules}). Under cover is
 * {@link DungeonTotemsApi#shelteredFromPhantoms}.
 *
 * <p>A quarry that is gone (dead, away, more than {@link #QUARRY_RANGE} blocks off, another dimension, or a
 * creative or spectating player) leaves the phantom to vanilla.</p>
 */
@EventBusSubscriber(modid = DungeonTotems.MOD_ID)
public final class InsomniaHunt {

    /** Tags every phantom an Insomnia curse calls. */
    public static final String TAG = "dungeontotems_insomnia";
    /** Persistent-data key of the quarry's UUID. */
    public static final String QUARRY_KEY = "dungeontotems:insomnia_quarry";
    private static final String STATE_KEY = "dungeontotems:insomnia_hunt";

    /** Past this the hunt lets go (vanilla despawns a phantom at 128 blocks anyway). */
    public static final double QUARRY_RANGE = 128.0;
    /** At most this many phantoms hunt one quarry; a try finding as many near it spawns none. */
    public static final int CAP = 6;
    public static final double CAP_RADIUS = 64.0;
    /** Circling height over the quarry: vanilla's 20, plus up to 9. */
    private static final int CIRCLE_HEIGHT = 20;
    private static final int CIRCLE_HEIGHT_SPREAD = 10;
    private static final int FOLLOW_EVERY_TICKS = 20;
    /** Seconds between screeches while waiting, per quarry: 15 to 25. */
    private static final int SCREECH_MIN_TICKS = 300;
    private static final int SCREECH_SPREAD_TICKS = 200;
    /** Four times vanilla's: heard about 64 blocks off, so from under a roof with the phantoms 30 blocks up. */
    public static final float SCREECH_VOLUME = 4.0F;

    private static final Map<UUID, Long> NEXT_SCREECH = new ConcurrentHashMap<>();

    private InsomniaHunt() {}

    /** Marks {@code phantom} as called by {@code quarry}'s curse. */
    public static void mark(Phantom phantom, LivingEntity quarry) {
        phantom.addTag(TAG);
        phantom.getPersistentData().putUUID(QUARRY_KEY, quarry.getUUID());
    }

    @Nullable
    public static UUID quarryOf(Entity entity) {
        CompoundTag data = entity.getPersistentData();
        return data.hasUUID(QUARRY_KEY) ? data.getUUID(QUARRY_KEY) : null;
    }

    /** Insomnia phantoms within {@link #CAP_RADIUS} of {@code quarry} that hunt it. */
    public static int hunting(ServerLevel level, LivingEntity quarry) {
        UUID id = quarry.getUUID();
        AABB around = quarry.getBoundingBox().inflate(CAP_RADIUS);
        return level.getEntitiesOfClass(Phantom.class, around, p -> p.getTags().contains(TAG) && id.equals(quarryOf(p))).size();
    }

    /** A loud screech from {@code phantom}, heard by everyone near (silent phantoms stay silent). */
    public static void screech(Phantom phantom) {
        phantom.playSound(SoundEvents.PHANTOM_AMBIENT, SCREECH_VOLUME, 0.9F + phantom.getRandom().nextFloat() * 0.2F);
    }

    @SubscribeEvent
    public static void onTick(EntityTickEvent.Pre event) {
        if (event.getEntity() instanceof Phantom phantom && phantom.level() instanceof ServerLevel level
                && phantom.isAlive() && phantom.getTags().contains(TAG)) {
            tick(level, phantom);
        }
    }

    @SubscribeEvent
    public static void onServerStopped(ServerStoppedEvent event) {
        NEXT_SCREECH.clear();
    }

    static void tick(ServerLevel level, Phantom phantom) {
        LivingEntity quarry = quarry(level, phantom);
        if (quarry == null) return;
        LivingEntity target = phantom.getTarget();
        boolean targetsQuarry = target == quarry;
        boolean targetsOther = target != null && !targetsQuarry;
        boolean sheltered = DungeonTotemsApi.shelteredFromPhantoms(quarry);
        int freshCooldown = InsomniaHuntRules.COOLDOWN_MIN_TICKS
                + phantom.getRandom().nextInt(InsomniaHuntRules.COOLDOWN_SPREAD_TICKS);

        InsomniaHuntRules.Step step = InsomniaHuntRules.step(readState(phantom), sheltered, targetsQuarry, targetsOther, freshCooldown);
        writeState(phantom, step.next());
        switch (step.action()) {
            case CALL_OFF -> phantom.setTarget(null);
            case STRIKE -> phantom.setTarget(quarry);
            case NONE -> { }
        }

        if (phantom.getTarget() == null) {
            if (phantom.tickCount % FOLLOW_EVERY_TICKS == 0) follow(level, phantom, quarry);
            if (sheltered) maybeScreech(level, phantom, quarry);
        }
    }

    @Nullable
    private static LivingEntity quarry(ServerLevel level, Phantom phantom) {
        UUID id = quarryOf(phantom);
        if (id == null) return null;
        if (!(level.getEntity(id) instanceof LivingEntity quarry) || !quarry.isAlive()) return null;
        if (quarry instanceof Player player && (player.isSpectator() || player.isCreative())) return null;
        if (quarry.distanceToSqr(phantom) > QUARRY_RANGE * QUARRY_RANGE) return null;
        return quarry;
    }

    /** Circle over where the quarry is now, never below sea level (as vanilla's anchor). */
    private static void follow(ServerLevel level, Phantom phantom, LivingEntity quarry) {
        BlockPos anchor = quarry.blockPosition().above(CIRCLE_HEIGHT + phantom.getRandom().nextInt(CIRCLE_HEIGHT_SPREAD));
        if (anchor.getY() < level.getSeaLevel()) anchor = new BlockPos(anchor.getX(), level.getSeaLevel() + 1, anchor.getZ());
        ((PhantomAccessor) phantom).dungeontotems$setAnchorPoint(anchor);
    }

    /** One screech per quarry every 15 to 25 seconds, from whichever waiting phantom's turn comes first. */
    private static void maybeScreech(ServerLevel level, Phantom phantom, LivingEntity quarry) {
        long now = level.getGameTime();
        Long next = NEXT_SCREECH.get(quarry.getUUID());
        if (next != null && now < next) return;
        NEXT_SCREECH.put(quarry.getUUID(), now + SCREECH_MIN_TICKS + phantom.getRandom().nextInt(SCREECH_SPREAD_TICKS));
        if (next != null) screech(phantom);
    }

    private static InsomniaHuntRules.State readState(Phantom phantom) {
        CompoundTag data = phantom.getPersistentData();
        if (!data.contains(STATE_KEY)) return InsomniaHuntRules.State.START;
        CompoundTag s = data.getCompound(STATE_KEY);
        return new InsomniaHuntRules.State(s.getInt("exposed"), s.getInt("cooldown"), s.getBoolean("hadTarget"));
    }

    private static void writeState(Phantom phantom, InsomniaHuntRules.State state) {
        CompoundTag s = new CompoundTag();
        s.putInt("exposed", state.exposedTicks());
        s.putInt("cooldown", state.cooldown());
        s.putBoolean("hadTarget", state.hadTarget());
        phantom.getPersistentData().put(STATE_KEY, s);
    }
}
