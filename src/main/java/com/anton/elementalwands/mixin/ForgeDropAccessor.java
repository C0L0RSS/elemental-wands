package com.anton.elementalwands.mixin;

import java.util.UUID;
import net.minecraft.entity.Entity;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.LazyEntityReference;
import org.spongepowered.asm.mixin.Mixin;
import org.spongepowered.asm.mixin.gen.Accessor;

/** ItemEntity.getOwner() resolves the thrower, not the player with exclusive pickup rights. */
@Mixin(ItemEntity.class)
public interface ForgeDropAccessor {
    @Accessor("owner") UUID ew$pickupOwner();
    @Accessor("thrower") LazyEntityReference<Entity> ew$thrower();
}
