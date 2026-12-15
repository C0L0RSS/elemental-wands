package com.anton.elementalwands.util;

import java.util.List;
import net.minecraft.util.Identifier;

/** The crop allowlist bounds growth to one cell of vanilla terrain. */
public final class VanillaSpellReactionsContractTest {
    public static void main(String[] args) {
        for (String crop : List.of("wheat", "carrots", "potatoes", "beetroots", "sweet_berry_bush", "cocoa")) {
            if (!VanillaSpellReactions.isCrop(Identifier.ofVanilla(crop))) throw new AssertionError("Excluded crop: " + crop);
        }
        for (String excluded : List.of("oak_sapling", "mangrove_propagule", "bamboo_sapling", "pitcher_crop",
                "pumpkin_stem", "melon_stem", "moss_block", "grass_block", "sunflower", "poppy", "nether_wart")) {
            if (VanillaSpellReactions.isCrop(Identifier.ofVanilla(excluded))) throw new AssertionError("Allowed plant: " + excluded);
        }
        if (VanillaSpellReactions.isCrop(Identifier.of("other_mod", "wheat"))) throw new AssertionError("Allowed modded wheat");
    }
}
