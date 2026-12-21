package com.anton.elementalwands.registry;

import java.util.function.Function;

import com.anton.elementalwands.ElementalWandsMod;
import com.anton.elementalwands.block.InfernoFlameBlock;
import com.anton.elementalwands.block.PyreFlameBlock;
import com.anton.elementalwands.block.StoneSpikeBlock;
import com.anton.elementalwands.block.StoneWallBlock;

import net.minecraft.block.AbstractBlock;
import net.minecraft.block.Block;
import net.minecraft.block.MagmaBlock;
import net.minecraft.block.MapColor;
import net.minecraft.block.piston.PistonBehavior;
import net.minecraft.registry.Registries;
import net.minecraft.registry.Registry;
import net.minecraft.registry.RegistryKey;
import net.minecraft.registry.RegistryKeys;
import net.minecraft.sound.BlockSoundGroup;
import net.minecraft.util.Identifier;

/**
 * Internal-only blocks used to give temporary spell effects their own visuals.
 *
 * <p>No {@code BlockItem}s are registered for these blocks and all three use
 * {@link AbstractBlock.Settings#dropsNothing()}, so they cannot be obtained in
 * normal play and never create item drops when a spell or player removes them.
 */
public final class ModSpellBlocks {

    public static final Block CLOUD_NINE = register("cloud_nine", com.anton.elementalwands.block.CloudNineBlock::new,
            AbstractBlock.Settings.create().mapColor(MapColor.WHITE).nonOpaque().dynamicBounds().breakInstantly()
                    .suffocates((s,w,p) -> false).blockVision((s,w,p) -> false).allowsSpawning((s,w,p,e) -> false)
                    .sounds(ModSounds.CLOUD).dropsNothing().pistonBehavior(PistonBehavior.DESTROY));

    // Keep the cushion's collision without making vanilla paths and farmland turn into dirt.
    public static final Block SPRINGBLOOM=register("springbloom",
            com.anton.elementalwands.block.SpringbloomBlock::new,natureSettings().notSolid());
    public static final Block NATURE_SEEDLING=register("nature_seedling",
            com.anton.elementalwands.block.NatureSeedlingBlock::new,natureSettings().noCollision());
    public static final Block NATURE_ROOT_KNOT=register("nature_root_knot",
            com.anton.elementalwands.block.NatureRootKnotBlock::new,
            natureSettings().strength(.15f).noCollision().luminance(s->7));
    public static final Block NATURE_ROOTS=register("nature_roots",
            com.anton.elementalwands.block.NatureGrowthBlock::new,natureSettings().replaceable());
    // The Overgrowth oak: a solid trunk (cover, like any tree) under a walk-through canopy.
    public static final Block NATURE_HEARTWOOD=register("nature_heartwood",
            com.anton.elementalwands.block.NatureOakTrunkBlock::new,trunkSettings().luminance(s->7));
    public static final Block NATURE_FLOWERING_LEAVES=register("nature_flowering_leaves",
            com.anton.elementalwands.block.NatureOakBlock::new,oakSettings(MapColor.GREEN,ModSounds.BLOOM));
    public static final Block NATURE_OAK_LEAVES=register("nature_oak_leaves",
            com.anton.elementalwands.block.NatureOakBlock::new,oakSettings(MapColor.DARK_GREEN,ModSounds.BLOOM));
    public static final Block NATURE_OAK_LOG=register("nature_oak_log",
            com.anton.elementalwands.block.NatureOakLogBlock::new,trunkSettings());

    /** Solid and unbreakable for the tree's fifteen seconds; standing inside one never suffocates. */
    private static AbstractBlock.Settings trunkSettings(){
        return AbstractBlock.Settings.create().mapColor(MapColor.OAK_TAN).strength(-1,3600000)
                .suffocates((s,w,p)->false).blockVision((s,w,p)->false).allowsSpawning((s,w,p,e)->false)
                .sounds(ModSounds.BARK).dropsNothing().pistonBehavior(PistonBehavior.BLOCK);
    }

    private static AbstractBlock.Settings oakSettings(MapColor color,BlockSoundGroup sounds){
        return AbstractBlock.Settings.create().mapColor(color).noCollision().nonOpaque().strength(2,3)
                .suffocates((s,w,p)->false).blockVision((s,w,p)->false).allowsSpawning((s,w,p,e)->false)
                .sounds(sounds).dropsNothing().pistonBehavior(PistonBehavior.DESTROY);
    }

    private static AbstractBlock.Settings natureSettings(){
        return AbstractBlock.Settings.create().mapColor(MapColor.GREEN).nonOpaque().breakInstantly()
                .sounds(ModSounds.BLOOM).dropsNothing().pistonBehavior(PistonBehavior.DESTROY);
    }
    public static boolean isNatureGrowth(net.minecraft.block.BlockState state){
        return state.isOf(NATURE_ROOT_KNOT)||state.isOf(NATURE_SEEDLING)||state.isOf(NATURE_ROOTS);
    }

    public static final Block INFERNO_FLAME = register("inferno_flame", InfernoFlameBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.ORANGE)
                    .noCollision()
                    .nonOpaque()
                    .replaceable()
                    .breakInstantly()
                    .luminance(state -> 12)
                    .sounds(BlockSoundGroup.INTENTIONALLY_EMPTY)
                    .pistonBehavior(PistonBehavior.DESTROY)
                    .dropsNothing());

    public static final Block PYRE_FLAME = register("pyre_flame", PyreFlameBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.ORANGE)
                    .noCollision()
                    .nonOpaque()
                    .replaceable()
                    .breakInstantly()
                    .luminance(state -> 0)
                    .sounds(BlockSoundGroup.INTENTIONALLY_EMPTY)
                    .pistonBehavior(PistonBehavior.DESTROY)
                    .dropsNothing());

    /** The Pyre King's fire on the floor: vanilla fire to look at, burned by his own rules. No item; it clears itself. */
    public static final Block PYRE_KING_FIRE = register("pyre_king_fire", com.anton.elementalwands.block.PyreKingFireBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.BRIGHT_RED)
                    .noCollision()
                    .nonOpaque()
                    .replaceable()
                    .strength(-1.0f, 3600000.0f)
                    .luminance(state -> 15)
                    .suffocates((state, world, pos) -> false)
                    .blockVision((state, world, pos) -> false)
                    .allowsSpawning((state, world, pos, type) -> false)
                    .sounds(BlockSoundGroup.INTENTIONALLY_EMPTY)
                    .pistonBehavior(PistonBehavior.DESTROY)
                    .dropsNothing());

    public static final Block PYRE_COALS = register("pyre_coals", com.anton.elementalwands.block.PyreCoalsBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.DARK_RED)
                    .strength(1.5f, 6.0f)
                    .luminance(state -> 10)
                    .sounds(ModSounds.ASH)
                    .pistonBehavior(PistonBehavior.DESTROY)
                    .dropsNothing());

    public static final Block METEOR_CORE = register("meteor_core", settings -> new Block(settings),
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.BLACK)
                    .strength(4.0f, 30.0f)
                    .luminance(state -> 15)
                    .sounds(ModSounds.IRON)
                    .pistonBehavior(PistonBehavior.BLOCK)
                    .dropsNothing());

    public static final Block STONE_SPIKE = register("stone_spike", StoneSpikeBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.STONE_GRAY)
                    .nonOpaque()
                    .strength(1.5f, 6.0f)
                    .sounds(ModSounds.STONE)
                    .pistonBehavior(PistonBehavior.DESTROY)
                    .dropsNothing());

    public static final Block STONE_WALL = register("stone_wall", StoneWallBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.STONE_GRAY)
                    .strength(3.0f, 12.0f)
                    .sounds(ModSounds.STONE)
                    .pistonBehavior(PistonBehavior.BLOCK)
                    .dropsNothing());

    public static final Block TITAN_DOME = register("titan_dome", settings -> new Block(settings),
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.BLACK)
                    .strength(6.0f, 30.0f)
                    .sounds(ModSounds.STONE)
                    .pistonBehavior(PistonBehavior.BLOCK)
                    .dropsNothing());

    /** The First Wizard's Stone Wall: unbreakable and blast-proof while it stands; it clears itself after a crash. */
    public static final Block FIRST_WIZARD_WALL = register("first_wizard_wall", com.anton.elementalwands.block.FirstWizardWallBlock::new,
            AbstractBlock.Settings.create()
                    .mapColor(MapColor.STONE_GRAY)
                    .strength(-1.0f, 3600000.0f)
                    .allowsSpawning((state, world, pos, type) -> false)
                    .sounds(ModSounds.STONE)
                    .pistonBehavior(PistonBehavior.BLOCK)
                    .dropsNothing());

    /** Invisible, self-clearing light carried by the Necromancer's soul spells; see {@code SoulGlow}. */
    public static final Block SOUL_GLOW = register("soul_glow", com.anton.elementalwands.block.SoulGlowBlock::new,
            AbstractBlock.Settings.create()
                    .replaceable()
                    .noCollision()
                    .nonOpaque()
                    .strength(-1.0f, 3600000.0f)
                    .luminance(state -> state.get(com.anton.elementalwands.block.SoulGlowBlock.LEVEL))
                    .ticksRandomly()
                    .suffocates((state, world, pos) -> false)
                    .blockVision((state, world, pos) -> false)
                    .allowsSpawning((state, world, pos, type) -> false)
                    .sounds(BlockSoundGroup.INTENTIONALLY_EMPTY)
                    .pistonBehavior(PistonBehavior.DESTROY)
                    .dropsNothing());

    private ModSpellBlocks() {
    }

    /**
     * Loads this class during common initialization, which registers its static
     * block instances before Minecraft freezes the block registry.
     */
    public static void registerAll() {
        // Static field initialization performs registration.
    }

    private static Block register(String path, Function<AbstractBlock.Settings, Block> factory,
            AbstractBlock.Settings settings) {
        Identifier id = Identifier.of(ElementalWandsMod.MOD_ID, path);
        RegistryKey<Block> key = RegistryKey.of(RegistryKeys.BLOCK, id);
        Block block = factory.apply(settings.registryKey(key));
        return Registry.register(Registries.BLOCK, id, block);
    }
}
