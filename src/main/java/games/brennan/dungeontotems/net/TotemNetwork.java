package games.brennan.dungeontotems.net;

import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.neoforged.neoforge.network.PacketDistributor;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;
import net.neoforged.neoforge.network.registration.PayloadRegistrar;

/**
 * Registers every payload. Handlers reach the client code only inside the lambda body, so a
 * dedicated server never loads a client class.
 */
public final class TotemNetwork {

    private static final String PROTOCOL_VERSION = "6";

    private TotemNetwork() {}

    /** Mod-bus listener, added in {@link games.brennan.dungeontotems.DungeonTotems}. */
    public static void register(RegisterPayloadHandlersEvent event) {
        PayloadRegistrar registrar = event.registrar(PROTOCOL_VERSION);
        registrar.playToClient(TotemPopPayload.TYPE, TotemPopPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(
                () -> games.brennan.dungeontotems.client.ClientPayloads.onTotemPop(payload)));
        registrar.playToClient(MorphSyncPayload.TYPE, MorphSyncPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(
                () -> games.brennan.dungeontotems.client.ClientPayloads.onMorphSync(payload)));
        registrar.playToClient(CurseTimerPayload.TYPE, CurseTimerPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(
                () -> games.brennan.dungeontotems.client.ClientPayloads.onCurseTimer(payload)));
        registrar.playToServer(FormUsePayload.TYPE, FormUsePayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                    games.brennan.dungeontotems.morph.FormUse.use(player);
                }
            }));
        registrar.playToServer(FormAttackPayload.TYPE, FormAttackPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                    games.brennan.dungeontotems.morph.FormAttacks.attackAir(player);
                }
            }));
        registrar.playToServer(FormJumpPayload.TYPE, FormJumpPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(() -> {
                if (context.player() instanceof net.minecraft.server.level.ServerPlayer player) {
                    games.brennan.dungeontotems.morph.FormUse.jump(player);
                }
            }));
        registrar.playToClient(MorphActionPayload.TYPE, MorphActionPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(
                () -> games.brennan.dungeontotems.client.ClientPayloads.onMorphAction(payload)));
        registrar.playToClient(ZombieCarriedPayload.TYPE, ZombieCarriedPayload.STREAM_CODEC,
            (payload, context) -> context.enqueueWork(
                () -> games.brennan.dungeontotems.client.ClientPayloads.onZombieCarried(payload)));
    }

    /**
     * Sends to {@code entity} (when a player) and everyone who can see it, skipping any connection without our
     * channel (a vanilla client, or a GameTest mock player): NeoForge throws on those.
     */
    public static void sendToTrackingAndSelf(Entity entity, CustomPacketPayload payload) {
        if (!(entity.level() instanceof ServerLevel level)) return;
        if (entity instanceof ServerPlayer player) sendTo(player, payload);
        for (ServerPlayer watcher : level.getChunkSource().chunkMap.getPlayersWatching(entity)) {
            if (watcher != entity) sendTo(watcher, payload);
        }
    }

    public static void sendTo(ServerPlayer player, CustomPacketPayload payload) {
        if (player.connection != null && player.connection.hasChannel(payload)) {
            PacketDistributor.sendToPlayer(player, payload);
        }
    }
}
