package com.anton.elementalwands.util;

import java.util.*;
import com.anton.elementalwands.data.*;
import net.minecraft.entity.player.PlayerEntity;
import net.minecraft.server.network.ServerPlayerEntity;

/** Server-owned purchases. Legacy fields are read once and never used as live balances. */
public final class WandProgression {
    public static final int ALL_SKILLS = EWAttachments.SKILL_SECONDARY | EWAttachments.SKILL_ULTIMATE;

    public static void migrate(PlayerEntity player) {
        if (player.getAttachedOrElse(EWAttachments.PROGRESSION_MIGRATED, false)) return;
        var affinity = EWAttachments.getAffinity(player);
        // A legacy unaffiliated player keeps pending progress until choosing an element.
        if (affinity == WizardAffinity.NONE) return;
        int skills = player.getAttachedOrElse(EWAttachments.UNLOCKED_SKILLS, 0);
        // An operator may have granted spells before this player's first element choice.
        var existing = saved(player, affinity);
        var owned = new LinkedHashSet<>(existing.spells());
        WandSpells.defaults(affinity).stream().map(WandSpells::find)
                .filter(s -> s.unlocked(skills)).map(WandSpells.Spell::id).forEach(owned::add);
        long legacy = player.getAttachedOrElse(EWAttachments.ARCANE_FLUX, 0L);
        long flux = existing.flux() + Math.clamp(legacy, 0L, Long.MAX_VALUE - existing.flux());
        put(player, affinity, new ElementProgress(flux, List.copyOf(owned), existing.xp()));
        player.setAttached(EWAttachments.PROGRESSION_MIGRATED, true);
    }
    public static ElementProgress get(PlayerEntity player, WizardAffinity affinity) {
        migrate(player);
        return saved(player, affinity);
    }
    private static ElementProgress saved(PlayerEntity player, WizardAffinity affinity) {
        return player.getAttachedOrElse(EWAttachments.ELEMENT_PROGRESS, Map.of()).getOrDefault(affinity.name(), ElementProgress.EMPTY);
    }
    public static long flux(PlayerEntity player) { return get(player, EWAttachments.getAffinity(player)).flux(); }
    public static List<String> owned(PlayerEntity player) {
        return owned(player, EWAttachments.getAffinity(player));
    }
    static List<String> owned(PlayerEntity player, WizardAffinity affinity) {
        var record = get(player, affinity);
        return WandSpells.forAffinity(affinity).stream().filter(s -> s.price() == 0 || record.spells().contains(s.id()))
                .map(WandSpells.Spell::id).toList();
    }
    public static boolean owns(PlayerEntity player, WandSpells.Spell spell) {
        return spell != null && (spell.price() == 0 || get(player, spell.affinity()).spells().contains(spell.id()));
    }
    /** Compatibility flags for current ability handlers; ownership itself uses spell IDs. */
    public static int skills(PlayerEntity player) {
        int bits = 0;
        for (var spell : WandSpells.forAffinity(EWAttachments.getAffinity(player))) if (owns(player, spell)) {
            if (spell.ultimate()) bits |= EWAttachments.SKILL_ULTIMATE;
            else if (spell.ability() == com.anton.elementalwands.item.AbstractWandItem.Ability.SECONDARY) bits |= EWAttachments.SKILL_SECONDARY;
        }
        return bits;
    }
    public static void earn(PlayerEntity player, WizardAffinity source, long amount) {
        if (source == WizardAffinity.NONE || amount <= 0) return;
        var old = get(player, source);
        put(player, source, new ElementProgress(old.flux() + Math.min(amount, Long.MAX_VALUE - old.flux()), old.spells(), old.xp()));
    }
    public static String purchase(ServerPlayerEntity player, String expectedAffinity, String id) {
        var affinity = EWAttachments.getAffinity(player);
        if (!affinity.name().equals(expectedAffinity)) return "Your element changed. Select the spell again.";
        if (!WandLoadouts.canEdit(player)) return "Buy spells outside combat.";
        var spell = WandSpells.find(id);
        if (spell == null || spell.affinity() != affinity || affinity == WizardAffinity.NONE) return "This spell belongs to another element.";
        if (owns(player, spell)) return "You already own this spell.";
        var old = get(player, affinity);
        int freeTier = SpellBooks.availableTier(player, spell);
        if (freeTier < 0 && old.flux() < spell.price()) return "Not enough " + affinity.name().toLowerCase(Locale.ROOT) + " Flux.";
        var ids = new ArrayList<>(old.spells()); ids.add(id);
        put(player, affinity, new ElementProgress(old.flux() - (freeTier>=0 ? 0 : spell.price()), ids, old.xp()));
        if (freeTier>=0) SpellBooks.spend(player, freeTier);
        WandLoadouts.equipNewSpells(player, affinity, List.of(id));
        return (freeTier>=0 ? "Learned for free: " : "Purchased ") + spell.name() + ".";
    }
    public static boolean grantAll(PlayerEntity player) {
        boolean changed = false;
        for (var affinity : WizardAffinity.values()) {
            if (affinity != WizardAffinity.NONE) changed |= grant(player, affinity, ALL_SKILLS);
        }
        return changed;
    }
    public static boolean grant(PlayerEntity player, int bits) {
        return grant(player, EWAttachments.getAffinity(player), bits);
    }
    private static boolean grant(PlayerEntity player, WizardAffinity affinity, int bits) {
        if (affinity == WizardAffinity.NONE) return false;
        var old = get(player, affinity);
        var learned = WandSpells.forAffinity(affinity).stream()
                .filter(s -> bits == ALL_SKILLS || (s.category() != WandSpells.Category.BASIC && s.unlocked(bits)))
                .filter(s -> !owns(player, s)).map(WandSpells.Spell::id).toList();
        if (learned.isEmpty()) return false;
        var ids = new HashSet<>(old.spells());
        ids.addAll(learned);
        put(player, affinity, new ElementProgress(old.flux(), ids.stream().sorted().toList(), old.xp()));
        WandLoadouts.equipNewSpells(player, affinity, learned);
        return true;
    }
    public static void experience(ServerPlayerEntity player, WizardAffinity source, double amount) {
        if (source==WizardAffinity.NONE || !Double.isFinite(amount) || amount<=0) return;
        var old=get(player,source); int before=ElementLevels.level(old.xp());
        var next=new ElementProgress(old.flux(),old.spells(),old.xp()+amount);
        if(next.xp()==old.xp()) return;
        put(player,source,next);
        int after=ElementLevels.level(next.xp());
        // The element the XP was credited to, which a delayed hit can make differ from the current one.
        if(after>before) levelUp(player,source,after);
        com.anton.elementalwands.network.ModNetworking.syncPlayerData(player);
    }
    /** The level-up notice: a chat line for everyone's log, and the banner on the levelling player's own screen. */
    private static void levelUp(ServerPlayerEntity player, WizardAffinity element, int level) {
        player.sendMessage(levelUpLine(element, level), false);
        net.fabricmc.fabric.api.networking.v1.ServerPlayNetworking.send(player,
                new com.anton.elementalwands.network.ModNetworking.LevelUpPayload(element.name(), level));
    }
    /** "Fire reached level 2. Fire spells now deal 10% more damage.", the element in its colour. */
    public static net.minecraft.text.Text levelUpLine(WizardAffinity element, int level) {
        return net.minecraft.text.Text.translatable("chat.elementalwands.level_up", ElementStyle.colouredName(element), level,
                ElementStyle.colouredName(element), damageBonusPercent(level));
    }
    /** The spell damage a level adds over level 1, in percent: 10 per level, as ElementLevels.multiplier. */
    public static int damageBonusPercent(int level) { return Math.max(0, level - 1) * 10; }
    /** Shares the current element's level with the clients that can see this player, for the line over their name. */
    public static void shareLevel(PlayerEntity player) {
        var affinity = EWAttachments.getAffinity(player);
        int level = affinity == WizardAffinity.NONE ? 0 : ElementLevels.level(get(player, affinity).xp());
        // Only a change is sent: this runs on every sync, and XP syncs on every hit.
        if (player.getAttachedOrElse(EWAttachments.WIZARD_LEVEL, 0) != level) player.setAttached(EWAttachments.WIZARD_LEVEL, level);
    }
    private static void put(PlayerEntity player, WizardAffinity affinity, ElementProgress progress) {
        var saved = new HashMap<>(player.getAttachedOrElse(EWAttachments.ELEMENT_PROGRESS, Map.of()));
        saved.put(affinity.name(), progress);
        player.setAttached(EWAttachments.ELEMENT_PROGRESS, Map.copyOf(saved));
    }
    private WandProgression() {}
}
