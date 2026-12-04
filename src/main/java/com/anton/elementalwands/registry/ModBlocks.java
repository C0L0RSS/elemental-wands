package com.anton.elementalwands.registry;

public class ModBlocks {
    public static final net.minecraft.block.Block GUARDIAN_SOCKET=socket();
    private static net.minecraft.block.Block socket() {
        var id=net.minecraft.util.Identifier.of("elementalwands","guardian_socket");
        var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BLOCK,id);
        return net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,id,
            new com.anton.elementalwands.church.GuardianSocketBlock(net.minecraft.block.AbstractBlock.Settings.create()
                .registryKey(key).strength(-1,3600000).nonOpaque().luminance(s -> s.get(com.anton.elementalwands.church.GuardianSocketBlock.PEDESTAL)?(s.get(com.anton.elementalwands.church.GuardianSocketBlock.RITUAL)==0?2:7):0)
                .dropsNothing().pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
    }

    public static final net.minecraft.block.Block GUARDIAN_PEDESTAL=ritual("guardian_pedestal");
    public static final net.minecraft.block.Block GUARDIAN_CHEST_RUNE=ritual("guardian_chest_rune");
    private static net.minecraft.block.Block ritual(String name) {
        var id=net.minecraft.util.Identifier.of("elementalwands",name);
        var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BLOCK,id);
        return net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,id,
                new com.anton.elementalwands.church.GuardianRitualBlock(net.minecraft.block.AbstractBlock.Settings.create()
                        .registryKey(key).strength(3.5f,6).nonOpaque().dropsNothing()
                        .luminance(s -> s.get(net.minecraft.state.property.Properties.LIT)?5:0)
                        .pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
    }


    // The graveyard mausoleum: its carved doorway, the veil that starts the Necromancer's ritual,
    // the void windows, and unbreakable look-alikes of the vanilla stone it is built from.
    public static final net.minecraft.block.Block GUARDIAN_PORTAL=mausoleum("guardian_portal",
            settings -> new com.anton.elementalwands.church.GuardianPortalBlock(settings.luminance(s -> 8)));
    public static final net.minecraft.block.Block MAUSOLEUM_ARCH=mausoleum("mausoleum_arch",
            settings -> new com.anton.elementalwands.crypt.MausoleumArchBlock(settings.nonOpaque().sounds(net.minecraft.sound.BlockSoundGroup.DEEPSLATE_BRICKS)));
    public static final net.minecraft.block.Block MAUSOLEUM_VEIL=mausoleum("mausoleum_veil",
            settings -> new com.anton.elementalwands.crypt.MausoleumVeilBlock(settings.noCollision().nonOpaque().luminance(s -> 6)));
    public static final net.minecraft.block.Block MAUSOLEUM_WINDOW=mausoleum("mausoleum_window",
            settings -> new com.anton.elementalwands.crypt.MausoleumWindowBlock(settings.nonOpaque().luminance(s -> 2)
                    .sounds(net.minecraft.sound.BlockSoundGroup.DEEPSLATE_BRICKS)));
    /** Same blocks, same order, as SEALED in art/hollow_crypt/build_layout.py, which writes their block states. */
    public static final java.util.List<net.minecraft.block.Block> SEALED=java.util.List.of(
            sealed(net.minecraft.block.Blocks.COBBLED_DEEPSLATE), sealed(net.minecraft.block.Blocks.POLISHED_DEEPSLATE),
            sealed(net.minecraft.block.Blocks.DEEPSLATE_TILES), sealed(net.minecraft.block.Blocks.DEEPSLATE_BRICKS),
            sealed(net.minecraft.block.Blocks.CRACKED_DEEPSLATE_BRICKS), sealed(net.minecraft.block.Blocks.CHISELED_DEEPSLATE),
            sealed(net.minecraft.block.Blocks.POLISHED_BLACKSTONE_BRICKS), sealed(net.minecraft.block.Blocks.CHISELED_POLISHED_BLACKSTONE),
            sealed(net.minecraft.block.Blocks.DEEPSLATE_BRICK_STAIRS), sealed(net.minecraft.block.Blocks.DEEPSLATE_TILE_STAIRS),
            sealed(net.minecraft.block.Blocks.DEEPSLATE_BRICK_SLAB), sealed(net.minecraft.block.Blocks.POLISHED_DEEPSLATE_WALL));

    private static net.minecraft.block.Block mausoleum(String name,
            java.util.function.Function<net.minecraft.block.AbstractBlock.Settings,net.minecraft.block.Block> factory) {
        var id=net.minecraft.util.Identifier.of("elementalwands",name);
        var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BLOCK,id);
        return net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,id,
                factory.apply(net.minecraft.block.AbstractBlock.Settings.create().registryKey(key).strength(-1,3600000)
                        .mapColor(net.minecraft.block.MapColor.DEEPSLATE_GRAY).dropsNothing()
                        .allowsSpawning((state,world,pos,type) -> false).pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
    }

    /** Looks, sounds and shapes like the vanilla block, but can't be mined, blown up or pushed. */
    private static net.minecraft.block.Block sealed(net.minecraft.block.Block vanilla) {
        String name="sealed_"+net.minecraft.registry.Registries.BLOCK.getId(vanilla).getPath();
        var id=net.minecraft.util.Identifier.of("elementalwands",name);
        var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BLOCK,id);
        var settings=net.minecraft.block.AbstractBlock.Settings.copy(vanilla).registryKey(key).strength(-1,3600000).dropsNothing()
                .allowsSpawning((state,world,pos,type) -> false).pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK);
        net.minecraft.block.Block block=switch(vanilla){
            case net.minecraft.block.StairsBlock stairs -> new com.anton.elementalwands.crypt.SealedStairsBlock(
                    vanilla==net.minecraft.block.Blocks.DEEPSLATE_TILE_STAIRS?net.minecraft.block.Blocks.DEEPSLATE_TILES.getDefaultState()
                            :net.minecraft.block.Blocks.DEEPSLATE_BRICKS.getDefaultState(),settings);
            case net.minecraft.block.SlabBlock slab -> new net.minecraft.block.SlabBlock(settings);
            case net.minecraft.block.WallBlock wall -> new net.minecraft.block.WallBlock(settings);
            default -> new net.minecraft.block.Block(settings);
        };
        return net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,id,block);
    }

    // Remains on the Storm Summit; art/storm_summit/build_layout.py writes their models and block states.
    public static final net.minecraft.block.Block ROC_FEATHER=relic("roc_feather",com.anton.elementalwands.summit.SummitRelicBlock.Feather::new);
    public static final java.util.List<net.minecraft.block.Block> SUMMIT_RELICS=java.util.List.of(ROC_FEATHER,
            relic("rusted_helm",com.anton.elementalwands.summit.SummitRelicBlock::new),
            relic("broken_sword",com.anton.elementalwands.summit.SummitRelicBlock::new),
            relic("sword_tip",com.anton.elementalwands.summit.SummitRelicBlock::new),
            relic("old_bones",com.anton.elementalwands.summit.SummitRelicBlock::new),
            relic("old_ribcage",com.anton.elementalwands.summit.SummitRelicBlock::new));

    private static net.minecraft.block.Block relic(String name,
            java.util.function.Function<net.minecraft.block.AbstractBlock.Settings,net.minecraft.block.Block> factory) {
        var id=net.minecraft.util.Identifier.of("elementalwands",name);
        var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BLOCK,id);
        return net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,id,
                factory.apply(net.minecraft.block.AbstractBlock.Settings.create().registryKey(key).strength(-1,3600000)
                        .noCollision().nonOpaque().dropsNothing().sounds(net.minecraft.sound.BlockSoundGroup.BONE)
                        .allowsSpawning((state,world,pos,type) -> false).pistonBehavior(net.minecraft.block.piston.PistonBehavior.DESTROY)));
    }

    // The aerie's summoning gong: an anchor at its foot whose block entity draws the GeckoLib model, and
    // click targets across its face. art/storm_aerie writes their (empty) block states and the model.
    public static final net.minecraft.block.Block STORM_GONG=stormGong("storm_gong",com.anton.elementalwands.summit.StormGongBlock.Anchor::new);
    public static final net.minecraft.block.Block STORM_GONG_PART=stormGong("storm_gong_part",com.anton.elementalwands.summit.StormGongBlock.Part::new);
    public static final net.minecraft.block.entity.BlockEntityType<com.anton.elementalwands.summit.StormGongBlockEntity> STORM_GONG_ENTITY=
            net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK_ENTITY_TYPE,net.minecraft.util.Identifier.of("elementalwands","storm_gong"),
                    net.fabricmc.fabric.api.object.builder.v1.block.entity.FabricBlockEntityTypeBuilder.create(com.anton.elementalwands.summit.StormGongBlockEntity::new,STORM_GONG).build());
    private static net.minecraft.block.Block stormGong(String name,
            java.util.function.Function<net.minecraft.block.AbstractBlock.Settings,net.minecraft.block.Block> factory) {
        var id=net.minecraft.util.Identifier.of("elementalwands",name);
        var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BLOCK,id);
        return net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,id,
                factory.apply(net.minecraft.block.AbstractBlock.Settings.create().registryKey(key)
                        .strength(-1,3600000).mapColor(net.minecraft.block.MapColor.ORANGE).sounds(net.minecraft.sound.BlockSoundGroup.COPPER)
                        .nonOpaque().dropsNothing().allowsSpawning((state,world,pos,type) -> false)
                        .pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK)));
    }

    // The Burned Gate: the king's crest and the fire that fills its arch. art/pyre_gate writes their
    // block states, models and textures.
    public static final net.minecraft.block.Block PYRE_SEAL=pyreGate("pyre_seal",com.anton.elementalwands.hall.PyreSealBlock::new,
            settings -> settings.mapColor(net.minecraft.block.MapColor.GOLD).sounds(net.minecraft.sound.BlockSoundGroup.CHAIN)
                    .luminance(s -> s.get(com.anton.elementalwands.hall.PyreSealBlock.LIT)?12:3));
    public static final net.minecraft.block.Block PYRE_GATE_VEIL=pyreGate("pyre_gate_veil",com.anton.elementalwands.hall.PyreGateVeilBlock::new,
            settings -> settings.mapColor(net.minecraft.block.MapColor.ORANGE).sounds(net.minecraft.sound.BlockSoundGroup.INTENTIONALLY_EMPTY)
                    .luminance(s -> s.get(com.anton.elementalwands.hall.PyreGateVeilBlock.LIT)?15:7));
    private static net.minecraft.block.Block pyreGate(String name,
            java.util.function.Function<net.minecraft.block.AbstractBlock.Settings,net.minecraft.block.Block> factory,
            java.util.function.UnaryOperator<net.minecraft.block.AbstractBlock.Settings> more) {
        var id=net.minecraft.util.Identifier.of("elementalwands",name);
        var key=net.minecraft.registry.RegistryKey.of(net.minecraft.registry.RegistryKeys.BLOCK,id);
        return net.minecraft.registry.Registry.register(net.minecraft.registry.Registries.BLOCK,id,
                factory.apply(more.apply(net.minecraft.block.AbstractBlock.Settings.create().registryKey(key)
                        .strength(-1,3600000).noCollision().nonOpaque().dropsNothing().allowsSpawning((state,world,pos,type) -> false)
                        .suffocates((state,world,pos) -> false).blockVision((state,world,pos) -> false)
                        .pistonBehavior(net.minecraft.block.piston.PistonBehavior.BLOCK))));
    }

    public static void registerAll() {
        // Internal encounter blocks; no items or recipes. Crystal ores remain removed.
    }
}
