package dev.arrogant.modes.combat;

import dev.arrogant.modes.PackMode;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.Entity;
import net.minecraft.world.entity.Mob;
import net.minecraft.world.entity.MobCategory;
import net.minecraft.world.entity.OwnableEntity;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.neoforged.bus.api.SubscribeEvent;
import net.neoforged.fml.common.EventBusSubscriber;
import net.neoforged.neoforge.common.Tags;
import net.neoforged.neoforge.event.entity.EntityJoinLevelEvent;
import net.neoforged.neoforge.event.entity.living.LivingIncomingDamageEvent;
import net.neoforged.neoforge.event.server.ServerStoppedEvent;
import net.neoforged.neoforge.event.tick.ServerTickEvent;

/** A mode contributes a single relative modifier on top of progression and equipment. */
@EventBusSubscriber(modid = "arrogant_modes")
public final class ModeCombat {
    private static final ResourceLocation HEALTH =
            ResourceLocation.fromNamespaceAndPath("arrogant_modes", "difficulty_health");
    private static PackMode applied;

    private ModeCombat() {}

    private static boolean ordinaryEnemy(Mob mob) {
        return mob.getType().getCategory() == MobCategory.MONSTER
                && !mob.getType().is(Tags.EntityTypes.BOSSES)
                && !(mob instanceof OwnableEntity owned && owned.getOwnerUUID() != null);
    }

    @SubscribeEvent
    public static void onJoin(EntityJoinLevelEvent event) {
        if (event.getLevel() instanceof ServerLevel && event.getEntity() instanceof Mob mob) {
            scaleHealth(mob, PackMode.current());
        }
    }

    @SubscribeEvent
    public static void onServerTick(ServerTickEvent.Post event) {
        PackMode target = PackMode.current();
        if (target == applied) return;
        // One pass per switch. Unloaded mobs reconcile on their next join.
        for (ServerLevel level : event.getServer().getAllLevels()) {
            for (Entity entity : level.getAllEntities()) {
                if (entity instanceof Mob mob) scaleHealth(mob, target);
            }
        }
        applied = target;
    }

    @SubscribeEvent
    public static void onStop(ServerStoppedEvent event) {
        applied = null;
    }

    private static void scaleHealth(Mob mob, PackMode mode) {
        if (!mob.isAlive()) return;
        AttributeInstance hp = mob.getAttribute(Attributes.MAX_HEALTH);
        if (hp == null) return;
        AttributeModifier old = hp.getModifier(HEALTH);
        double delta = ordinaryEnemy(mob) ? switch (mode) {
            case CASUAL -> -0.25;
            case CLASSIC -> 0;
            case EXPERT -> 0.50;
        } : 0;
        if ((old == null ? 0 : old.amount()) == delta) return;
        float before = mob.getMaxHealth();
        if (before <= 0) return;
        float pct = mob.getHealth() / before;
        // Save with the mob so a chunk reload cannot clamp an expert mob to vanilla HP.
        if (delta == 0) {
            hp.removeModifier(HEALTH);
        } else {
            hp.addOrReplacePermanentModifier(new AttributeModifier(
                    HEALTH, delta, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL));
        }
        mob.setHealth(mob.getMaxHealth() * pct);
    }

    @SubscribeEvent
    public static void onHit(LivingIncomingDamageEvent event) {
        if (!(event.getEntity() instanceof ServerPlayer)
                || !(event.getSource().getEntity() instanceof Mob attacker)
                || !ordinaryEnemy(attacker)) return;
        // Resolve the causing entity once for both melee and projectiles.
        switch (PackMode.current()) {
            case CASUAL -> event.setAmount(event.getAmount() * 0.70f);
            case EXPERT -> event.setAmount(event.getAmount() * 1.30f);
            case CLASSIC -> { }
        }
    }
}
