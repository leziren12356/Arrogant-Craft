package dev.arrogant.modes;

import java.util.List;
import net.minecraft.ChatFormatting;
import net.minecraft.core.Holder;
import net.minecraft.network.chat.Component;
import net.minecraft.resources.ResourceLocation;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeInstance;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import net.minecraft.world.entity.ai.attributes.Attributes;
import net.minecraft.world.item.Item;
import net.minecraft.world.item.ItemStack;
import net.minecraft.world.item.TooltipFlag;
import net.minecraft.world.item.crafting.RecipeManager;
import net.neoforged.bus.api.IEventBus;
import net.neoforged.neoforge.common.NeoForge;
import net.neoforged.neoforge.event.tick.PlayerTickEvent;
import net.neoforged.neoforge.registries.DeferredItem;
import net.neoforged.neoforge.registries.DeferredRegister;
import top.theillusivec4.curios.api.CuriosApi;
import top.theillusivec4.curios.api.SlotContext;
import top.theillusivec4.curios.api.type.capability.ICurioItem;

final class ModeItems {
    private static final DeferredRegister.Items ITEMS = DeferredRegister.createItems("arrogant_modes");
    private static final List<DeferredItem<Ring>> RINGS = List.of(
            ring("dawn_ring", "dawn_alloy", PackMode.CASUAL, attack(6, 3), speed(0.20)),
            ring("spring_ring", "spring_crystal", PackMode.CASUAL, health(16, 8), armor(6)),
            ring("singularity_ring", "singularity_alloy", PackMode.EXPERT, attack(80, 30), speed(0.70)),
            ring("chaos_ring", "chaos_crystal", PackMode.EXPERT, health(80, 32), armor(20),
                    new Bonus(Attributes.ARMOR_TOUGHNESS, 12, 0, AttributeModifier.Operation.ADD_VALUE)));

    private ModeItems() {}

    static void register(IEventBus modBus) {
        ITEMS.register(modBus);
        NeoForge.EVENT_BUS.addListener(ModeItems::updateRings);
    }

    private static DeferredItem<Ring> ring(String name, String ingredient, PackMode mode, Bonus... bonuses) {
        var material = ITEMS.register(ingredient, () -> new Material(mode));
        return ITEMS.register(name, () -> new Ring(mode, material, bonuses));
    }

    static void verifyRecipes(RecipeManager recipes, PackMode mode) {
        for (var entry : ITEMS.getEntries()) {
            if (entry.get() instanceof Material material &&
                    recipes.byKey(entry.getId()).isPresent() != (material.mode == mode)) {
                throw new IllegalStateException("Unexpected recipe state for " + entry.getId());
            }
        }
    }

    private static Bonus attack(double points, double held) {
        return new Bonus(Attributes.ATTACK_DAMAGE, points, held, AttributeModifier.Operation.ADD_VALUE);
    }

    private static Bonus speed(double factor) {
        return new Bonus(Attributes.ATTACK_SPEED, factor, 0, AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL);
    }

    private static Bonus health(double points, double held) {
        return new Bonus(Attributes.MAX_HEALTH, points, held, AttributeModifier.Operation.ADD_VALUE);
    }

    private static Bonus armor(double points) {
        return new Bonus(Attributes.ARMOR, points, 0, AttributeModifier.Operation.ADD_VALUE);
    }

    // Curios' equipment-change callbacks alone miss mode switches with a ring still worn.
    // The ring and its offhand material share one modifier ID, so only one can apply.
    private static void updateRings(PlayerTickEvent.Post event) {
        if (!(event.getEntity() instanceof ServerPlayer player)) return;
        PackMode mode = PackMode.current();
        var inventory = mode == PackMode.CLASSIC ? null : CuriosApi.getCuriosInventory(player).orElse(null);
        boolean removed = false;
        for (var entry : RINGS) {
            Ring ring = entry.get();
            boolean worn = ring.mode == mode && inventory != null && inventory.isEquipped(ring);
            boolean held = ring.mode == mode && player.getOffhandItem().is(ring.material.get());
            for (Bonus bonus : ring.bonuses) {
                AttributeInstance attribute = player.getAttribute(bonus.attribute());
                if (attribute == null) continue;
                ResourceLocation id = entry.getId();
                double amount = worn ? bonus.worn() : held ? bonus.held() : 0;
                AttributeModifier old = attribute.getModifier(id);
                if (old != null && old.amount() == amount) continue;
                if (old != null) {
                    attribute.removeModifier(id);
                    removed = true;
                }
                if (amount != 0) {
                    attribute.addTransientModifier(new AttributeModifier(id, amount, bonus.operation()));
                }
            }
        }
        if (removed && player.getHealth() > player.getMaxHealth()) player.setHealth(player.getMaxHealth());
    }

    private record Bonus(Holder<Attribute> attribute, double worn, double held, AttributeModifier.Operation operation) {}

    private static class Material extends Item {
        final PackMode mode;

        Material(PackMode mode) {
            this(mode, new Properties());
        }

        Material(PackMode mode, Properties properties) {
            super(properties);
            this.mode = mode;
        }

        @Override
        public void appendHoverText(ItemStack stack, TooltipContext context, List<Component> lines, TooltipFlag flag) {
            boolean active = mode == PackMode.current();
            lines.add(Component.translatable("tooltip.arrogant_modes." + mode.id())
                    .withStyle(active ? ChatFormatting.AQUA : ChatFormatting.DARK_GRAY));
            lines.add(Component.translatable(getDescriptionId() + ".description").withStyle(ChatFormatting.GOLD));
            if (!active) lines.add(Component.translatable("tooltip.arrogant_modes.inactive").withStyle(ChatFormatting.RED));
        }
    }

    private static final class Ring extends Material implements ICurioItem {
        private final DeferredItem<Material> material;
        private final Bonus[] bonuses;

        Ring(PackMode mode, DeferredItem<Material> material, Bonus[] bonuses) {
            super(mode, new Properties().stacksTo(1));
            this.material = material;
            this.bonuses = bonuses;
        }

        @Override
        public boolean canEquip(SlotContext context, ItemStack stack) {
            return PackMode.current() == mode;
        }
    }
}
