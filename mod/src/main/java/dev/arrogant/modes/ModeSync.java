package dev.arrogant.modes;

import net.minecraft.network.RegistryFriendlyByteBuf;
import net.minecraft.network.codec.StreamCodec;
import net.minecraft.network.protocol.common.custom.CustomPacketPayload;
import net.minecraft.resources.ResourceLocation;
import net.neoforged.neoforge.network.event.RegisterPayloadHandlersEvent;

/** The only packet flows from server to client. Selection always goes through server commands. */
record ModeSync(PackMode mode) implements CustomPacketPayload {
    private static final Type<ModeSync> TYPE =
            new Type<>(ResourceLocation.fromNamespaceAndPath(ArrogantModes.ID, "mode"));
    private static final StreamCodec<RegistryFriendlyByteBuf, ModeSync> CODEC =
            StreamCodec.of((buffer, packet) -> buffer.writeEnum(packet.mode()),
                    buffer -> new ModeSync(buffer.readEnum(PackMode.class)));

    static void register(RegisterPayloadHandlersEvent event) {
        event.registrar("1").playToClient(TYPE, CODEC, (packet, context) -> {
            // Local connections share the integrated server's static state already.
            if (!context.connection().isMemoryConnection()) PackMode.publish(packet.mode());
        });
    }

    @Override
    public Type<ModeSync> type() {
        return TYPE;
    }
}
