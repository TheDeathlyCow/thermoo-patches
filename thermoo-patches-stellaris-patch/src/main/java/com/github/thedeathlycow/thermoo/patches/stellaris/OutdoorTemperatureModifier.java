package com.github.thedeathlycow.thermoo.patches.stellaris;

import com.github.thedeathlycow.thermoo.api.entity.v1.ThermooAttributes;
import com.github.thedeathlycow.thermoo.patches.ThermooPatches;
import com.google.common.collect.HashMultimap;
import com.google.common.collect.Multimap;
import net.fabricmc.fabric.api.entity.event.v1.ServerEntityLevelChangeEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.core.BlockPos;
import net.minecraft.core.Holder;
import net.minecraft.server.level.ServerLevel;
import net.minecraft.server.level.ServerPlayer;
import net.minecraft.util.Mth;
import net.minecraft.util.Util;
import net.minecraft.world.entity.EquipmentSlot;
import net.minecraft.world.entity.ai.attributes.Attribute;
import net.minecraft.world.entity.ai.attributes.AttributeModifier;
import org.exodusstudio.stellaris.common.utils.OxygenUtils;

import java.util.Arrays;

public final class OutdoorTemperatureModifier {
    private static final EquipmentSlot[] ARMOR_SLOTS = Arrays.stream(EquipmentSlot.values())
            .filter(s -> s.getType() == EquipmentSlot.Type.HUMANOID_ARMOR)
            .toArray(EquipmentSlot[]::new);

    private static final Multimap<Holder<Attribute>, AttributeModifier> OUTDOOR_MODIFIERS = Util.make(
            HashMultimap.create(4, 1),
            map -> {
                map.put(
                        ThermooAttributes.HEAT_RESISTANCE,
                        new AttributeModifier(
                                StellarisPatch.id("outdoor_heat_resistance"),
                                -1000,
                                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                        )
                );

                map.put(
                        ThermooAttributes.ENVIRONMENT_HEAT_RESISTANCE,
                        new AttributeModifier(
                                StellarisPatch.id("outdoor_environment_heat_resistance"),
                                -1000,
                                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                        )
                );

                map.put(
                        ThermooAttributes.FROST_RESISTANCE,
                        new AttributeModifier(
                                StellarisPatch.id("outdoor_frost_resistance"),
                                -1000,
                                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                        )
                );

                map.put(
                        ThermooAttributes.ENVIRONMENT_FROST_RESISTANCE,
                        new AttributeModifier(
                                StellarisPatch.id("outdoor_environment_frost_resistance"),
                                -1000,
                                AttributeModifier.Operation.ADD_MULTIPLIED_TOTAL
                        )
                );
            }
    );

    public static void initialize() {
        ServerTickEvents.END_LEVEL_TICK.register(OutdoorTemperatureModifier::onEndTick);
        ServerEntityLevelChangeEvents.AFTER_PLAYER_CHANGE_LEVEL.register((player, _, _) -> {
            // ensure that modifiers dont persist after a level change
            if (player.getAttachedOrCreate(StellarisPatch.WAS_IN_OXYGENATED_ENVIRONMENT)) {
                player.getAttributes().removeAttributeModifiers(OUTDOOR_MODIFIERS);
                player.removeAttached(StellarisPatch.WAS_IN_OXYGENATED_ENVIRONMENT);
            }
        });
    }

    private static void onEndTick(ServerLevel serverLevel) {
        if (OxygenUtils.hasBreathableAtmosphere(serverLevel)) {
            return;
        }

        BlockPos.MutableBlockPos eyePos = new BlockPos.MutableBlockPos();

        for (ServerPlayer player : serverLevel.players()) {
            boolean inOxygenatedEnv = !isMissingAnySpaceSuitPiece(player) || OxygenUtils.isOxygenated(player.level(), setEyeBlockPos(player, eyePos));
            // this is true by default
            boolean wasInOxygenatedEnv = player.getAttachedOrCreate(StellarisPatch.WAS_IN_OXYGENATED_ENVIRONMENT);

            if (inOxygenatedEnv == wasInOxygenatedEnv) {
                continue;
            }

            if (!inOxygenatedEnv) {
                ThermooPatches.LOGGER.info("player moved outside");
                player.getAttributes().addTransientAttributeModifiers(OUTDOOR_MODIFIERS);
            } else {
                ThermooPatches.LOGGER.info("player moved inside");
                player.getAttributes().removeAttributeModifiers(OUTDOOR_MODIFIERS);
            }

            player.setAttached(StellarisPatch.WAS_IN_OXYGENATED_ENVIRONMENT, inOxygenatedEnv);
        }
    }

    private static boolean isMissingAnySpaceSuitPiece(ServerPlayer player) {
        for (EquipmentSlot slot : ARMOR_SLOTS) {
            if (!player.getItemBySlot(slot).is(StellarisPatch.SPACE_SUITS)) {
                return true;
            }
        }

        return false;
    }

    private static BlockPos setEyeBlockPos(ServerPlayer player, BlockPos.MutableBlockPos out) {
        out.set(player.getBlockX(), Mth.floor(player.getEyeY()), player.getBlockZ());
        return out;
    }

    private OutdoorTemperatureModifier() {

    }
}