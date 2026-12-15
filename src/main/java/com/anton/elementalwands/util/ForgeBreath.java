package com.anton.elementalwands.util;

import com.anton.elementalwands.world.ReadyTerrain;
import com.anton.elementalwands.registry.ModSounds;
import com.anton.elementalwands.mixin.ForgeDropAccessor;
import net.fabricmc.fabric.api.event.player.PlayerBlockBreakEvents;
import net.minecraft.block.CampfireBlock;
import net.minecraft.block.CandleBlock;
import net.minecraft.block.CandleCakeBlock;
import net.minecraft.entity.ItemEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.particle.ParticleTypes;
import net.minecraft.recipe.RecipeType;
import net.minecraft.recipe.input.SingleStackRecipeInput;
import net.minecraft.registry.tag.ItemTags;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.sound.SoundCategory;
import net.minecraft.util.hit.HitResult;
import net.minecraft.util.math.BlockPos;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.RaycastContext;
import net.minecraft.world.event.GameEvent;

/** Uses the same ten-tick damage pulse and targeting cone as Flamethrower. */
final class ForgeBreath {
    private ForgeBreath() {}

    static void pulse(ServerPlayerEntity p, Vec3d eye, Vec3d aim) {
        if (!VanillaSpellReactions.canReact(p.getEntityWorld(), p)) return;
        var world = p.getEntityWorld();
        var search = p.getBoundingBox().expand(FireBuildRules.RANGE + 1);
        for (var drop : world.getEntitiesByClass(ItemEntity.class, search, ItemEntity::isAlive)) {
            var point = drop.getBoundingBox().getCenter();
            if (!FireBuildRules.inCone(eye, aim, point) || !FireTricks.canEdit(p, drop.getBlockPos())
                    || !FireTricks.clear(p, eye, point)) continue;
            var rights = (ForgeDropAccessor) drop;
            if (rights.ew$pickupOwner() != null && !p.getUuid().equals(rights.ew$pickupOwner())
                    || rights.ew$thrower() != null && !rights.ew$thrower().uuidEquals(p)) continue;
            var raw = drop.getStack();
            if (raw.isEmpty() || !raw.getComponentChanges().isEmpty()) continue;
            var input = new SingleStackRecipeInput(raw.copyWithCount(1));
            var recipes = world.getServer().getRecipeManager();
            var result = ore(raw)
                    ? recipes.getFirstMatch(RecipeType.BLASTING, input, world).map(r -> r.value().craft(input, world.getRegistryManager()))
                    : recipes.getFirstMatch(RecipeType.SMOKING, input, world).map(r -> r.value().craft(input, world.getRegistryManager()));
            if (result.isEmpty()) continue;
            var cooked = result.get();
            if (cooked.getCount() != 1 || raw.getCount() > cooked.getMaxCount() || cooked.isOf(raw.getItem())) continue;
            // Mutate the existing drop once. Retain pickup delay, owner, thrower, age and position.
            drop.setStack(cooked.copyWithCount(raw.getCount()));
            world.spawnParticles(ParticleTypes.SMOKE, point.x, point.y, point.z, 5, .1, .1, .1, .02);
            world.playSound(null, drop.getBlockPos(), ModSounds.SPELL_FIRE_FORGE_BREATH_SMELT, SoundCategory.PLAYERS, .65f, 1f);
        }
        // Only the centre ray reaches a candle. Leave campfires to the full cone below so each
        // interaction checks protection exactly once and retains the Forge Breath sound.
        Vec3d tip = eye.add(aim.multiply(FireBuildRules.RANGE));
        if (ReadyTerrain.along(world, eye, tip)) {
            var contact = world.raycast(new RaycastContext(eye, tip,
                    RaycastContext.ShapeType.OUTLINE, RaycastContext.FluidHandling.ANY, p));
            if (contact.getType() == HitResult.Type.BLOCK) {
                var state = world.getBlockState(contact.getBlockPos());
                if ((CandleBlock.canBeLit(state) || CandleCakeBlock.canBeLit(state))
                        && VanillaSpellReactions.visibleBlock(world, p, eye, contact.getPos(), contact.getBlockPos()))
                    VanillaSpellReactions.ignite(world, p, contact.getBlockPos());
            }
        }
        // Include the low, wide rim of the cone, where the centre ray may miss a campfire.
        for (var pos : BlockPos.iterate(search)) {
            var point = Vec3d.ofBottomCenter(pos).add(0, .35, 0);
            if (!FireBuildRules.inCone(eye, aim, point) || !ReadyTerrain.at(world, pos)) continue;
            var state = world.getBlockState(pos);
            if (!CampfireBlock.canBeLit(state) || !FireTricks.canEdit(p, pos)
                    || !VanillaSpellReactions.visibleBlock(world, p, eye, point, pos)) continue;
            if (!PlayerBlockBreakEvents.BEFORE.invoker().beforeBlockBreak(world, p, pos, state, world.getBlockEntity(pos))) continue;
            if (world.setBlockState(pos, state.with(CampfireBlock.LIT, true))) {
                world.emitGameEvent(p, GameEvent.BLOCK_CHANGE, pos);
                world.playSound(null, pos, ModSounds.SPELL_FIRE_FORGE_BREATH_IGNITE, SoundCategory.PLAYERS, .6f, 1f);
            }
        }
    }

    private static boolean ore(ItemStack stack) {
        return stack.isOf(Items.RAW_IRON) || stack.isOf(Items.RAW_GOLD) || stack.isOf(Items.RAW_COPPER)
                || stack.isIn(ItemTags.IRON_ORES) || stack.isIn(ItemTags.GOLD_ORES) || stack.isIn(ItemTags.COPPER_ORES)
                || stack.isIn(ItemTags.DIAMOND_ORES) || stack.isIn(ItemTags.COAL_ORES) || stack.isIn(ItemTags.EMERALD_ORES)
                || stack.isIn(ItemTags.LAPIS_ORES) || stack.isIn(ItemTags.REDSTONE_ORES) || stack.isOf(Items.NETHER_QUARTZ_ORE);
    }
}
