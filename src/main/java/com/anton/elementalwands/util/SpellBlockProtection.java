package com.anton.elementalwands.util;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.registry.ModSpellBlocks;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.fabricmc.fabric.api.gamerule.v1.CustomGameRuleCategory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleFactory;
import net.fabricmc.fabric.api.gamerule.v1.GameRuleRegistry;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.text.Text;
import net.minecraft.util.Identifier;
import net.minecraft.world.GameRules;

/** Check at the point of destruction so a rule change also covers spells in flight. */
public final class SpellBlockProtection {
    private static final CustomGameRuleCategory CATEGORY = new CustomGameRuleCategory(
            Identifier.of(ElementalWandsMod.MOD_ID, "spells"), Text.translatable("gamerule.category.elementalwands"));
    private static final GameRules.Key<GameRules.BooleanRule> ALL = register("ewProtectBlocks");

    public static final SpellBlockProtection HOLLOW_PURPLE = new SpellBlockProtection("ewProtectBlocksFromHollowPurple");
    public static final SpellBlockProtection JUGGERNAUT = new SpellBlockProtection("ewProtectBlocksFromJuggernaut");
    public static final SpellBlockProtection METEOR = new SpellBlockProtection("ewProtectBlocksFromMeteor");
    public static final SpellBlockProtection POWDER_TRAIL = new SpellBlockProtection("ewProtectBlocksFromPowderTrail");

    private final GameRules.Key<GameRules.BooleanRule> rule;

    private SpellBlockProtection(String name) {
        rule = register(name);
    }

    private static GameRules.Key<GameRules.BooleanRule> register(String name) {
        return GameRuleRegistry.register(name, CATEGORY, GameRuleFactory.createBooleanRule(false));
    }

    public static void init() {
        // Mining a temporary coal would erase the original block without ever mining it.
        // Only protect the active overlay. Normal mining resumes with the original block.
        PlayerBlockBreakEvents.BEFORE.register((world, player, pos, state, blockEntity) ->
                !state.isOf(ModSpellBlocks.PYRE_COALS) || !(world instanceof ServerWorld server)
                        || !server.getGameRules().getBoolean(ALL) || !TemporaryBlockManager.isTracked(server, pos));
    }

    public boolean enabled(ServerWorld world) {
        GameRules rules = world.getGameRules();
        return rules.getBoolean(ALL) || rules.getBoolean(rule);
    }
}
