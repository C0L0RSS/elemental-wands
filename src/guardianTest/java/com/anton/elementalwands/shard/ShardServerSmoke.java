package com.anton.elementalwands.shard;

import com.anton.elementalwands.arena.GuardianNaveSmokeMod;
import com.anton.elementalwands.church.GuardianChurchLoot;
import com.anton.elementalwands.counting.CountingHouseContent;
import com.anton.elementalwands.data.EWAttachments;
import com.anton.elementalwands.data.WandSpells;
import com.anton.elementalwands.data.WizardAffinity;
import com.anton.elementalwands.entity.InfernoWaveEntity;
import com.anton.elementalwands.entity.SingularityBoltEntity;
import com.anton.elementalwands.entity.VacuumBladeEntity;
import com.anton.elementalwands.entity.necromancer.NecromancerMinion;
import com.anton.elementalwands.entity.stone.StoneFactionContent;
import com.anton.elementalwands.entity.undead.MournerContent;
import com.anton.elementalwands.greed.GreedMobs;
import com.anton.elementalwands.greed.GreedRules;
import com.anton.elementalwands.item.AbstractWandItem;
import com.anton.elementalwands.party.PartyManager;
import com.anton.elementalwands.registry.ModEntities;
import com.anton.elementalwands.registry.ModItems;
import com.anton.elementalwands.registry.ModParticles;
import com.anton.elementalwands.util.SpellCombat;
import com.anton.elementalwands.util.WandLoadouts;
import com.anton.elementalwands.util.WandProgression;
import com.anton.elementalwands.world.FieldDiscovery;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Locale;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;
import net.fabricmc.api.ModInitializer;
import net.fabricmc.fabric.api.entity.event.v1.ServerLivingEntityEvents;
import net.fabricmc.fabric.api.event.lifecycle.v1.ServerTickEvents;
import net.minecraft.entity.Entity;
import net.minecraft.entity.EntityType;
import net.minecraft.entity.ItemEntity;
import net.minecraft.entity.SpawnReason;
import net.minecraft.entity.attribute.EntityAttributes;
import net.minecraft.entity.passive.CowEntity;
import net.minecraft.entity.projectile.ProjectileEntity;
import net.minecraft.item.ItemStack;
import net.minecraft.item.Items;
import net.minecraft.loot.LootTable;
import net.minecraft.loot.LootTables;
import net.minecraft.loot.context.LootContextParameters;
import net.minecraft.loot.context.LootContextTypes;
import net.minecraft.loot.context.LootWorldContext;
import net.minecraft.network.packet.s2c.play.ParticleS2CPacket;
import net.minecraft.server.MinecraftServer;
import net.minecraft.server.network.ServerPlayerEntity;
import net.minecraft.server.world.ServerWorld;
import net.minecraft.util.Hand;
import net.minecraft.util.hit.EntityHitResult;
import net.minecraft.util.math.Box;
import net.minecraft.util.math.Vec3d;
import net.minecraft.world.GameRules;

/** A real projectile launched through the loadout, with and without a shard. */
public final class ShardServerSmoke implements ModInitializer {
    private int tick;
    private ServerPlayerEntity caster, waiting;
    private final AtomicInteger casterStars = new AtomicInteger(), nearbyStars = new AtomicInteger();
    private int burstSize;
    private CowEntity target;
    private float normalDamage;
    private long normalFlux;
    private int normalCharge;
    private Entity early, powered;

    @Override
    public void onInitialize() {
        ServerTickEvents.END_SERVER_TICK.register(server -> {
            try {
                run(server);
            } catch (Throwable failure) {
                failure.printStackTrace();
                try {
                    Files.writeString(Path.of("SHARDS_FAILED.txt"), failure.toString());
                } catch (java.io.IOException ignored) {}
                server.stop(false);
            }
        });
    }

    /** Roll the actual loaded tables. Missing IDs and a loot hook attached to the wrong source both fail here. */
    private static void checkVanillaLoot(ServerWorld world) {
        var registries = world.getServer().getReloadableRegistries();
        var context = new LootWorldContext.Builder(world).add(LootContextParameters.ORIGIN, Vec3d.ZERO)
                .build(LootContextTypes.CHEST);
        var chests = List.of(LootTables.SIMPLE_DUNGEON_CHEST, LootTables.ABANDONED_MINESHAFT_CHEST,
                LootTables.DESERT_PYRAMID_CHEST, LootTables.JUNGLE_TEMPLE_CHEST, LootTables.STRONGHOLD_CORRIDOR_CHEST,
                LootTables.STRONGHOLD_CROSSING_CHEST, LootTables.STRONGHOLD_LIBRARY_CHEST, LootTables.ANCIENT_CITY_CHEST,
                LootTables.BASTION_TREASURE_CHEST, LootTables.BASTION_OTHER_CHEST, LootTables.BASTION_BRIDGE_CHEST,
                LootTables.BASTION_HOGLIN_STABLE_CHEST, LootTables.NETHER_BRIDGE_CHEST, LootTables.WOODLAND_MANSION_CHEST,
                LootTables.END_CITY_TREASURE_CHEST, LootTables.SHIPWRECK_TREASURE_CHEST, LootTables.RUINED_PORTAL_CHEST);
        for (var key : chests) {
            var table = registries.getLootTable(key);
            require(table != LootTable.EMPTY, "Missing chest " + key);
            boolean found = false, missed = false;
            for (long i = 1; i <= 1024 && !(found && missed); i++) {
                int count = table.generateLoot(context, i * 0x9e3779b97f4a7c15L).stream()
                        .filter(item -> item.isOf(ModItems.SHARD)).mapToInt(ItemStack::getCount).sum();
                require(count < 2, "Multiple shards in " + key);
                found |= count == 1;
                missed |= count == 0;
            }
            require(found && missed, "Missing one shard outcome for " + key);
        }
        var untargeted = registries.getLootTable(LootTables.SPAWN_BONUS_CHEST);
        for (long i = 1; i <= 256; i++)
            require(untargeted.generateLoot(context, i * 0x9e3779b97f4a7c15L).stream().noneMatch(s -> s.isOf(ModItems.SHARD)),
                    "A starter chest received a shard");
    }

    /** Reproduce the route from a fresh character to every boosted spell through the normal command and hub paths. */
    private static void checkLoadouts(MinecraftServer server) throws Exception {
        var wizard = player(server, "ShardReview", 20.5);
        wizard.getInventory().clear();
        var source = wizard.getCommandSource().withLevel(2).withSilent();
        var commands = server.getCommandManager().getDispatcher();
        long pendingFlux = 90L;
        wizard.setAttached(EWAttachments.ARCANE_FLUX, pendingFlux);
        commands.execute("ew admin unlockall @s", source);
        require(EWAttachments.getAffinity(wizard) == WizardAffinity.NONE && wizard.getInventory().isEmpty(),
                "Unlock all chose an element or issued a wand");
        int tested = 0;
        for (var affinity : WizardAffinity.values()) {
            if (affinity == WizardAffinity.NONE) continue;
            commands.execute("ew affinity " + affinity.name().toLowerCase(Locale.ROOT), source);
            require(EWAttachments.getAffinity(wizard) == affinity && wizard.getMainHandStack().isOf(ModItems.FRACTURED_WAND),
                    "Cannot start as a " + affinity + " wizard");
            require(WandProgression.flux(wizard) == pendingFlux, "Pending Flux migrated incorrectly");
            pendingFlux = 0;
            for (var spell : WandSpells.forAffinity(affinity)) {
                require(WandProgression.owns(wizard, spell), "Unlock missed " + spell.id());
                if (!ShardRules.empowers(spell.id(), affinity)) continue;
                WandLoadouts.equip(wizard, affinity.name(), 0, spell.id());
                require(WandLoadouts.get(wizard).getFirst().equals(spell.id()), "Could not equip " + spell.id());
                tested++;
            }
        }
        require(tested == 27, "Unexpected eligible loadout count " + tested);
        commands.execute("give @s elementalwands:shard 8", source);
        require(wizard.getInventory().count(ModItems.SHARD) == 8, "Shard item did not reach the test player");
        server.getPlayerManager().remove(wizard);
    }

    private static void checkTrailLoot(ServerWorld world) {
        for (int i = 0; i < 4; i++) {
            int bells = 0;
            var anchor = new net.minecraft.util.math.BlockPos(i * 32, 72, 0);
            for (int side : new int[] {-1, 1}) {
                var shared = GuardianChurchLoot.rollTrail(world, anchor, side);
                var sanctuary = GuardianChurchLoot.roll(world, anchor, side);
                for (int slot = 0; slot < shared.size(); slot++) {
                    var stack = shared.get(slot);
                    require(!stack.isOf(StoneFactionContent.CRACKED_BELL_ITEM), "A bell leaked into other trail rewards");
                    if (sanctuary.get(slot).isOf(StoneFactionContent.CRACKED_BELL_ITEM)) {
                        require(stack.isEmpty(), "Bell replaced treasure");
                        bells++;
                    }
                    if (stack.isOf(ModItems.SHARD)) {
                        require(sanctuary.get(slot).isOf(ModItems.SHARD), "Shard roll changed between landmarks");
                    }
                }
            }
            require(bells == 1, "Wrong number of sanctuary bells");
        }
        var enchants = world.getRegistryManager().getOrThrow(net.minecraft.registry.RegistryKeys.ENCHANTMENT);
        int shards = 0;
        for (long i = 0; i < 64; i++) {
            long seed = i * 0x9e3779b97f4a7c15L;
            long count = GuardianChurchLoot.roll(enchants, seed).stream().filter(item -> item.isOf(ModItems.SHARD)).count();
            require(count == (ShardLoot.trailChest(seed) ? 1 : 0), "Wrong number of trail shards");
            shards += (int) count;
        }
        require(shards > 0 && shards < 64, "Fixed test seeds missed a trail roll outcome");
    }

    private static void encounterLoot(ServerWorld world, ServerPlayerEntity player) {
        for (var type : List.of(ModEntities.HOLLOW_CRAWLER, ModEntities.HOLLOW_ARCHER, ModEntities.HOLLOW_BRUTE,
                MournerContent.MOURNER, ModEntities.STONE_ZOMBIE, ModEntities.FIRE_SPIRIT, ModEntities.FRACTURED_GUARDIAN,
                ModEntities.HOLLOW_NECROMANCER, ModEntities.STORM_ROC, ModEntities.PYRE_KING, ModEntities.FIRST_WIZARD)) {
            require(ShardLoot.encounter(type.create(world, SpawnReason.COMMAND)), "No roll for " + type);
        }
        require(!ShardLoot.encounter(StoneFactionContent.BELLBACK.create(world, SpawnReason.COMMAND))
                && !ShardLoot.encounter(CountingHouseContent.KEEPER.create(world, SpawnReason.COMMAND))
                && !ShardLoot.encounter(EntityType.ZOMBIE.create(world, SpawnReason.COMMAND)), "Unrelated mob got a roll");
        var collector = ModEntities.FIRE_SPIRIT.create(world, SpawnReason.COMMAND);
        collector.refreshPositionAndAngles(player.getX(), player.getY(), player.getZ() + 1.5, 0, 0);
        var held = player.getMainHandStack();
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(Items.GOLD_INGOT));
        try {
            require(collector.interact(player, Hand.MAIN_HAND).isAccepted() && collector.isSated()
                    && !ShardLoot.encounter(collector), "Paid Collector got a roll");
        } finally {
            player.setStackInHand(Hand.MAIN_HAND, held);
        }
        var crawler = ModEntities.HOLLOW_CRAWLER.create(world, SpawnReason.COMMAND);
        crawler.setAnswered(true);
        require(!ShardLoot.encounter(crawler), "Mourner's horde can be farmed");
        crawler.setAnswered(false);
        NecromancerMinion.bind(crawler, ModEntities.HOLLOW_NECROMANCER.create(world, SpawnReason.COMMAND));
        require(!ShardLoot.encounter(crawler), "Bound minion can be farmed");

        // Use the same winning seed for all paths through the registered death listeners.
        var mob = ModEntities.STONE_ZOMBIE.create(world, SpawnReason.COMMAND);
        mob.refreshPositionAndAngles(6.5, 101, 6.5, 0, 0);
        var area = mob.getBoundingBox().expand(2);
        var roll = net.minecraft.util.math.random.Random.create();
        long seed = 0;
        do {
            require(++seed < 100_000, "No deterministic winning roll");
            roll.setSeed(seed);
        } while (roll.nextFloat() >= .03f);
        var death = ServerLivingEntityEvents.AFTER_DEATH.invoker();
        var hit = world.getDamageSources().playerAttack(player);
        var loot = world.getGameRules().get(GameRules.DO_MOB_LOOT);
        boolean before = loot.get();
        try {
            loot.set(false, world.getServer());
            mob.getRandom().setSeed(seed);
            death.afterDeath(mob, hit);
            loot.set(true, world.getServer());
            mob.getRandom().setSeed(seed);
            death.afterDeath(mob, world.getDamageSources().generic());
            mob.getRandom().setSeed(0);
            death.afterDeath(mob, hit);
            require(shardsIn(world, area) == 0, "Loot disabled, environmental death or missed roll paid a shard");
            mob.getRandom().setSeed(seed);
            death.afterDeath(mob, hit);
            require(ShardLoot.ENCOUNTER_CHANCE == .03f && shardsIn(world, area) == 1, "Expected one bonus shard");

            var infected = EntityType.ZOMBIE.create(world, SpawnReason.COMMAND);
            infected.refreshPositionAndAngles(6.5, 101, 6.5, 0, 0);
            GreedMobs.setLevel(infected, GreedRules.TOUCHED);
            loot.set(false, world.getServer());
            infected.getRandom().setSeed(seed);
            death.afterDeath(infected, hit);
            require(shardsIn(world, area) == 1, "Greed ignored disabled mob loot");
            loot.set(true, world.getServer());
            infected.getRandom().setSeed(seed);
            death.afterDeath(infected, hit);
            require(shardsIn(world, area) == 2, "A world encounter disabled the separate Greed drop");
            infected.getRandom().setSeed(seed);
            death.afterDeath(infected, hit);
            require(shardsIn(world, area) == 2, "Greed paid again before its rest ended");
        } finally {
            loot.set(before, world.getServer());
        }
    }

    private static int shardsIn(ServerWorld world, Box area) {
        return world.getEntitiesByClass(ItemEntity.class, area, item -> item.getStack().isOf(ModItems.SHARD))
                .stream().mapToInt(item -> item.getStack().getCount()).sum();
    }

    private void run(MinecraftServer server) throws Exception {
        var world = server.getOverworld();
        // These fixture players have no ticking connection, so advance their item cooldowns as a real player's tick would.
        if (caster != null) caster.getItemCooldownManager().update();
        if (waiting != null) waiting.getItemCooldownManager().update();
        switch (++tick) {
            case 25 -> {
                world.setChunkForced(0, 0, true);
                checkTrailLoot(world);
                caster = player(server, "ShardCaster", 0.5, casterStars);
                waiting = player(server, "ShardWaiting", 8.5, nearbyStars);
                require(!use(caster) && caster.getOffHandStack().getCount() == 3, "Unattuned player spent a shard");
                caster.setAttached(EWAttachments.AFFINITY, "FIRE");
                waiting.setAttached(EWAttachments.AFFINITY, "FIRE");
                waiting.setSneaking(true);
                require(!use(waiting) && waiting.getOffHandStack().getCount() == 3 && !ShardContent.waiting(waiting),
                        "Missed offhand scale payment spent a shard");
                waiting.setSneaking(false);
                checkStars(0, "a rejected use");
                require(use(waiting), "Second caster could not arm independently");
                burstSize = nearbyStars.get();
                require(burstSize > 0, "The caster saw no activation sparkles");
                checkStars(burstSize, "the first activation");
                require(ShardContent.remainingTicks(waiting) == ShardRules.DURATION_TICKS, "HUD did not start full");
            }
            case 35 -> {
                target = target(world);
                WandLoadouts.cast(caster, 0);
                early = fireball(world);
                require(use(caster) && caster.getOffHandStack().getCount() == 2, "Use must consume one shard");
                checkStars(2 * burstSize, "the second activation");
                require(caster.getItemCooldownManager().isCoolingDown(new ItemStack(ModItems.SHARD)), "Cooldown missed another stack");
                require(!use(caster) && caster.getOffHandStack().getCount() == 2, "Second use spent a shard");
                WandLoadouts.cast(caster, 0);
                WandLoadouts.cast(caster, 4);
                require(ShardContent.waiting(caster), "Rejected slot press consumed empowerment");
                checkStars(2 * burstSize, "cooldown and a rejected cast");
                var notes = caster.getAttachedOrCreate(EWAttachments.ATLAS).getCompoundOrEmpty("fieldNotes");
                require(FieldDiscovery.recorded(notes).contains(FieldDiscovery.SHARD), "First shard did not add a field note");
            }
            case 36 -> strike(early, target);
            case 43 -> {
                normalDamage = 40 - target.getHealth();
                require(normalDamage == 6 && ShardContent.waiting(caster), "Earlier projectile borrowed the boost: damage "
                        + normalDamage + ", still waiting " + ShardContent.waiting(caster));
                normalFlux = WandProgression.flux(caster);
                normalCharge = AbstractWandItem.getUltimateCharge(caster.getMainHandStack());
                target.discard();
            }
            case 68 -> {
                target = target(world);
                WandLoadouts.cast(caster, 0);
                require(!ShardContent.waiting(caster), "Valid cast did not take the waiting shard");
                checkStars(2 * burstSize, "spending the charge");
                require(ShardContent.remainingTicks(caster) == 0, "Spent shard still on HUD");
                powered = fireball(world);
                require(ShardContent.powered(powered) && !ShardContent.powered(early), "The boost went to the wrong cast");
            }
            case 69 -> strike(powered, target);
            case 76 -> {
                float damage = 40 - target.getHealth();
                require(damage == normalDamage * 2, "Powered projectile did " + damage + " damage");
                require(WandProgression.flux(caster) - normalFlux == Math.round(damage), "Flux stopped following actual damage");
                require(AbstractWandItem.getUltimateCharge(caster.getMainHandStack()) == normalCharge * 2,
                        "Shard changed the charge award per hit");
                target.discard();
            }
            case 135 -> afterLogout(server, world, waiting);
            case 224 -> require(ShardContent.remainingTicks(waiting) == 1, "Last tick of HUD warning missing");
            case 227 -> {
                require(ShardContent.remainingTicks(waiting) == 0, "Expired shard still on HUD");
                require(!ShardContent.waiting(waiting), "Unused empowerment did not expire");
                require(!use(waiting), "Shard cooldown ended with its empowerment");
            }
            case 250 -> checkLoadouts(server);
            case 300 -> checkVanillaLoot(world);
            case 325 -> encounterLoot(world, waiting);
            case 350 -> {
                require(use(waiting), "Shard could not be used after cooldown");
                Files.writeString(Path.of("SHARDS_PASSED.txt"), "Encounter and Greed drops, rest period, summons and paid Collector exclusions, mob loot rule, 17 loaded vanilla loot tables, trail rewards, starter wand, all 27 loadouts, activation sparkles for both viewers, shared cooldown, field note, expiry, "
                        + "missed scale payment, failed casts, delayed hits, owner logout, late party protection against burn ticks, ally safety, Flux and charge passed.\n");
                server.stop(false);
            }
            default -> {}
        }
    }

    /** Remove the actual simulated caster, leaving the projectiles' owner UUID references intact. */
    private static void afterLogout(MinecraftServer server, ServerWorld world, ServerPlayerEntity ally) throws Exception {
        var owner = player(server, "ShardGone", 12.5);
        owner.setAttached(EWAttachments.AFFINITY, "FIRE");
        var parties = PartyManager.get(server);
        parties.create(owner);
        parties.invite(owner, ally);
        parties.accept(ally, owner.getName().getString());
        var joiner = player(server, "LateAlly", 15.5);
        parties.transfer(owner, ally.getName().getString());
        parties.invite(ally, joiner);
        require(use(owner), "Could not arm before logout");
        WandLoadouts.cast(owner, 0);
        var launched = (InfernoWaveEntity) fireball(world);
        require(ShardContent.powered(launched), "Departing player's Fireball was not powered");
        ProjectileEntity[][] pairs = {
                {new InfernoWaveEntity(world, owner), launched},
                {new VacuumBladeEntity(world, owner, owner.getRotationVec(1), false, new java.util.HashSet<>()),
                 new VacuumBladeEntity(world, owner, owner.getRotationVec(1), false, new java.util.HashSet<>())},
                {new SingularityBoltEntity(world, owner), new SingularityBoltEntity(world, owner)}
        };
        for (var pair : pairs) if (pair[1] != launched) ShardContent.power(pair[1], true);
        server.getPlayerManager().remove(owner);
        float health = ally.getHealth();
        var onHit = InfernoWaveEntity.class.getDeclaredMethod("onEntityHit", EntityHitResult.class);
        onHit.setAccessible(true);
        onHit.invoke(launched, new EntityHitResult(ally));
        require(ally.getHealth() == health && !ally.isOnFire(), "An offline caster hit a party member");
        onHit.invoke(launched, new EntityHitResult(joiner));
        var burn = world.getDamageSources().onFire();
        require(joiner.isOnFire() && !SpellCombat.protectedBurn(world, joiner, burn), "Missing hostile ignition");
        parties.accept(joiner, ally.getName().getString());
        joiner.timeUntilRegen = 0;
        require(SpellCombat.protectedBurn(world, joiner, burn) && !joiner.damage(world, burn, 1),
                "A player joining the caster's party still took offline burn damage");
        for (var pair : pairs) {
            float[] damage = new float[2];
            for (int i = 0; i < pair.length; i++) {
                require(pair[i].getOwner() == null, "Test caster was still present");
                CowEntity cow = target(world);
                strike(pair[i], cow);
                damage[i] = 40 - cow.getHealth();
                cow.discard();
            }
            require(damage[0] > 0 && Math.abs(damage[1] - 2 * damage[0]) < .001,
                    pair[0].getClass().getSimpleName() + " lost power after logout: " + damage[0] + " / " + damage[1]);
        }
    }

    private void checkStars(int expected, String action) {
        require(casterStars.get() == expected && nearbyStars.get() == expected,
                "Expected " + expected + " stars per viewer after " + action + ", got " + casterStars + " and " + nearbyStars);
    }

    private static ServerPlayerEntity player(MinecraftServer server, String name, double x) throws Exception {
        return player(server, name, x, new AtomicInteger());
    }

    private static ServerPlayerEntity player(MinecraftServer server, String name, double x, AtomicInteger stars) throws Exception {
        var player = GuardianNaveSmokeMod.player(server, server.getOverworld(), UUID.randomUUID(), name, x, 100.0, .5,
                packet -> {
                    if (packet instanceof ParticleS2CPacket fx && fx.getParameters() == ModParticles.SHARD_SPARK)
                        stars.addAndGet(Math.max(1, fx.getCount()));
                });
        player.setLoaded(true);
        player.onTeleportationDone();
        player.setNoGravity(true);
        player.setYaw(0);
        player.setPitch(0);
        player.setStackInHand(Hand.MAIN_HAND, new ItemStack(ModItems.FRACTURED_WAND));
        player.setStackInHand(Hand.OFF_HAND, new ItemStack(ModItems.SHARD, 3));
        return player;
    }

    /** The fireball this tick's cast launched. */
    private static Entity fireball(ServerWorld world) {
        var balls = world.getEntitiesByClass(InfernoWaveEntity.class, new Box(-20, 80, -20, 20, 120, 30), e -> e.age == 0);
        require(balls.size() == 1, "Expected one new fireball, found " + balls.size());
        return balls.getFirst();
    }

    /**
     * Delivers the projectile's own hit, as the Nature fixtures do for seeds: projectile collision with a
     * fixture's fake caster is not dependable, and the damage path is what is under test.
     */
    private static void strike(Entity ball, CowEntity cow) throws Exception {
        var hit = ball.getClass().getDeclaredMethod("onEntityHit", EntityHitResult.class);
        hit.setAccessible(true);
        hit.invoke(ball, new EntityHitResult(cow));
        ball.discard();
    }

    private static CowEntity target(ServerWorld world) {
        var cow = EntityType.COW.create(world, SpawnReason.COMMAND);
        cow.setPosition(4.5, 100.6, -3.5);
        cow.setNoGravity(true);
        cow.setAiDisabled(true);
        cow.getAttributeInstance(EntityAttributes.MAX_HEALTH).setBaseValue(40);
        cow.setHealth(40);
        require(world.spawnEntity(cow), "Could not spawn a target");
        return cow;
    }

    private static boolean use(ServerPlayerEntity player) {
        return ModItems.SHARD.use(player.getEntityWorld(), player, Hand.OFF_HAND).isAccepted();
    }

    private static void require(boolean condition, String message) {
        if (!condition) throw new AssertionError(message);
    }
}
