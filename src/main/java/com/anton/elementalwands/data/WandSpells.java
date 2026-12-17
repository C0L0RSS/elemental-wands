package com.anton.elementalwands.data;

import java.util.List;
import com.anton.elementalwands.item.AbstractWandItem.Ability;

/** Stable spell IDs are independent of the slot or physical input used to cast. */
public final class WandSpells {
    public enum Category {
        BASIC("Basic", 0), TECHNIQUE("Technique", 1), ULTIMATE("Ultimate", 2);
        private final String label; private final int slot;
        Category(String label, int slot) { this.label = label; this.slot = slot; }
        public String label() { return label; }
        public int slot() { return slot; }
        public static Category forSlot(int slot) { return values()[slot]; }
    }
    /**
     * A description says what the spell does for the player in a sentence or two. It may name the Spell alternate
     * key as {alt}; the hub writes the player's own key in its place.
     */
    public record Spell(String id, WizardAffinity affinity, Ability ability, String name, String description, long price) {
        public Category category() { return switch (ability) {
            case PRIMARY -> Category.BASIC; case SECONDARY -> Category.TECHNIQUE; default -> Category.ULTIMATE;
        }; }
        public boolean ultimate() { return ability == Ability.ULTIMATE; }
        /** Each spell has its own 16-pixel icon, named by its ID (tools/prepare_spell_icons.py). */
        public String iconPath() { return "textures/gui/ability/" + id + ".png"; }
        /**
         * The hub card's two short facts: how often the spell can be cast, then its reach or strength. Each is one
         * line on the card at every paper scale, so the hub fixture holds them to 110 font pixels.
         */
        public String timing() {
            if (id.equals("powder_trail") || id.equals("hot_potato")) return "Cooldown: 12s";
            if (id.equals("orbiting_blades") || id.equals("cloud_nine") || id.equals("starlings")) return "Cooldown: 14s";
            if (id.equals("boomerang_blade")) return "Cooldown: 10s";
            if (id.equals("skipping_stone") || id.equals("shoulder_bloom") || id.equals("vine_swing")) return "Cooldown: 8s";
            if (id.equals("earthdive") || id.equals("deja_vu")) return "Cooldown: 16s";
            if (id.equals("overripe")) return "Cooldown: 6s";
            if (id.equals("gravity_well")) return "Cooldown: 16s";
            if (id.equals("astral_double")) return "Cooldown: 15s";
            if (id.equals("updraft")) return "Cooldown: 8s";
            if (id.equals("gale_daggers")) return "Cooldown: 12s";
            if (id.equals("faultline")) return "Cooldown: 9s";
            if (id.equals("stone_charge")) return "Cooldown: 8s";
            if (id.equals("springbloom")) return "Cooldown: 6s";
            if (id.equals("thorn_lash")) return "Cooldown: 1s";
            if (id.equals("flamethrower")) return "Overheats after 4s";
            if (id.equals("flashover")) return "3 bombs, 6s each";
            if (id.equals("fire_hop")) return "Cooldown: 6s";
            if (ultimate()) return "Needs 100 charge";
            if (ability == Ability.PRIMARY) return switch (affinity) {
                case STONE -> "Cooldown: 1.5-2.5s";
                case SPACE -> "Cooldown: " + seconds(com.anton.elementalwands.item.SpaceAbilityHandler.getPrimaryCooldownTicks());
                case NATURE -> "Cooldown: " + seconds(com.anton.elementalwands.item.NatureAbilityHandler.getPrimaryCooldownTicks());
                default -> "Cooldown: 1s";
            };
            return switch (affinity) {
                case FIRE -> "Cooldown: 10s"; case WIND -> "2 charges, 5s each";
                case SPACE -> "Cooldown: " + seconds(com.anton.elementalwands.item.SpaceAbilityHandler.getSecondaryCooldownTicks());
                case NATURE -> "Cooldown: " + seconds(com.anton.elementalwands.item.NatureAbilityHandler.getSecondaryCooldownTicks());
                default -> "Cooldown: " + seconds(com.anton.elementalwands.item.AbstractWandItem.DEFAULT_SECONDARY_COOLDOWN_TICKS);
            };
        }
        public String reach() {
            return switch(id) {
                case "powder_trail" -> "Length: 24 blocks";
                case "hot_potato" -> "Up to 4 pops";
                case "orbiting_blades" -> "3 blades, 8s";
                case "boomerang_blade" -> "Damage: 6 each way";
                case "cloud_nine" -> "Platform lasts 5s";
                case "skipping_stone" -> "Up to 5 skips";
                case "earthdive" -> "Burrow up to 5s";
                case "shoulder_bloom" -> "Indestructible";
                case "overripe" -> "Radius: 4 blocks";
                case "vine_swing" -> "Reach: 22 blocks";
                case "starlings" -> "Burst: 4 damage";
                case "deja_vu" -> "Shatter: 3-10";
                case "gravity_well" -> "Pull radius: 4 blocks";
                case "astral_double" -> "Lasts 45s";
                case "updraft" -> "Rise: ~10 blocks";
                case "gale_daggers" -> "Damage: 3 x 5";
                case "sky_shear" -> "Range: 20 blocks";
                case "faultline" -> "Range: 20 blocks";
                case "stone_charge" -> "Runs up to 5s";
                case "seed" -> "Damage: 4";
                case "tendril_bloom" -> "3 flowers, 24s each";
                case "overgrowth" -> "Lasts 12s, radius 10";
                case "springbloom" -> "Pad lasts 8s";
                case "thorn_lash" -> "Heals 1.5 hearts";
                case "flamethrower" -> "Range: 6 blocks";
                case "flashover" -> "Blast: 4 blocks";
                case "fire_hop" -> "Range: 22 blocks";
                default -> "";
            };
        }
        public boolean unlocked(int skills) {
            return ability == Ability.PRIMARY || (skills & (ultimate() ? EWAttachments.SKILL_ULTIMATE : EWAttachments.SKILL_SECONDARY)) != 0;
        }
    }
    /** Seconds as the hub writes them: "1s", "1.5s", never "1.0s". */
    static String seconds(int ticks) {
        return ticks % 20 == 0 ? ticks / 20 + "s" : ticks / 20.0 + "s";
    }
    private static Spell spell(WizardAffinity affinity, Ability ability, String id, String name, String description) {
        return new Spell(id, affinity, ability, name, description, ability == Ability.PRIMARY ? 0 : ability == Ability.ULTIMATE ? 1500 : 500);
    }
    public static final List<Spell> ALL = List.of(
        spell(WizardAffinity.NONE, Ability.PRIMARY, "fractured_beam", "Fractured Beam", "A weak beam. Choose an element for real spells."),
        spell(WizardAffinity.FIRE, Ability.PRIMARY, "inferno_wave", "Fireball", "A fireball that pierces enemies and sets them on fire."),
        spell(WizardAffinity.FIRE, Ability.SECONDARY, "dragons_pyre", "Dragon's Pyre", "A wall of fire rolls forward. Stand in its flames for Speed and Regeneration."),
        spell(WizardAffinity.FIRE, Ability.ULTIMATE, "meteor", "Meteor", "Drop a huge meteor where you aim. Big blast damage."),
        new Spell("flamethrower", WizardAffinity.FIRE, Ability.PRIMARY, "Flamethrower",
                "Hold for rising damage. Cook drops, smelt raw ore and light campfires.", 500),
        new Spell("fire_hop", WizardAffinity.FIRE, Ability.SECONDARY, "Fire Leap",
                "Hold to aim, release to leap. Your landing blasts nearby enemies.", 500),
        new Spell("flashover", WizardAffinity.FIRE, Ability.SECONDARY, "Flashover",
                "Throw sticky bombs, then press {alt} to blow them up.", 500),
        spell(WizardAffinity.WIND, Ability.PRIMARY, "sky_shear", "Sky Shear", "Fan three blades. A dash or Updraft removes damage falloff for 2s."),
        spell(WizardAffinity.WIND, Ability.SECONDARY, "waylay_dash", "Waylay Dash", "Dash where you look. A second dash right after goes farther."),
        spell(WizardAffinity.WIND, Ability.ULTIMATE, "zephyr_strike", "Zephyr Strike", "Launch into the air with wings. Your landing slams nearby enemies."),
        new Spell("gale_daggers", WizardAffinity.WIND, Ability.SECONDARY, "Gale Daggers",
                "Ready three daggers, then press again to throw them.", 500),
        new Spell("updraft", WizardAffinity.WIND, Ability.SECONDARY, "Updraft",
                "Launch straight up, even in midair. You take no fall damage on landing.", 500),
        spell(WizardAffinity.STONE, Ability.PRIMARY, "gathered_mass", "Gathered Mass", "Aim down to gather, forward to throw. More mass adds damage and charge."),
        spell(WizardAffinity.STONE, Ability.SECONDARY, "stone_wall", "Stone Wall", "Raise a wall that blocks attacks. Cast again near it to blast it forward."),
        spell(WizardAffinity.STONE, Ability.ULTIMATE, "titan_dome", "Titan Dome", "Trap enemies in a stone dome. You get Titan armor, a sword and Resistance."),
        new Spell("faultline", WizardAffinity.STONE, Ability.SECONDARY, "Faultline",
                "Spikes launch foes. Hit them with Gathered Mass within 3s for +4 damage.", 500),
        new Spell("stone_charge", WizardAffinity.STONE, Ability.SECONDARY, "Juggernaut",
                "Hold to charge forward. The longer you run, the harder you hit.", 500),
        spell(WizardAffinity.NATURE, Ability.PRIMARY, "seed", "Seed", "Shoot a seed. Your flowers attack whatever it hits."),
        new Spell("thorn_lash", WizardAffinity.NATURE, Ability.PRIMARY, "Thornbite",
                "A short flytrap bite that heals you. Your flowers attack what it bites.", 500),
        spell(WizardAffinity.NATURE, Ability.SECONDARY, "tendril_bloom", "Sentry Bloom", "Plant a flower that shoots monsters. It stores health: use it up close to heal."),
        spell(WizardAffinity.NATURE, Ability.SECONDARY, "springbloom", "Springbloom",
                "Throw a jump pad. Land on it or run into it to launch high."),
        spell(WizardAffinity.NATURE, Ability.ULTIMATE, "overgrowth", "Full Bloom", "Heals and shields you and nearby allies. Your flowers grow a second head."),
        spell(WizardAffinity.SPACE, Ability.PRIMARY, "singularity_bolt", "Singularity Bolt", "A bolt that curves slightly toward enemies and bursts on hit."),
        spell(WizardAffinity.SPACE, Ability.SECONDARY, "blink_rift", "Blink Rift", "Teleport up to 10 blocks where you aim."),
        new Spell("astral_double", WizardAffinity.SPACE, Ability.SECONDARY, "Astral Double",
                "Leave a copy that repeats your bolts. Cast again to teleport to it.", 500),
        new Spell("gravity_well", WizardAffinity.SPACE, Ability.SECONDARY, "Gravity Well",
                "Throw a bomb that pulls enemies in, then bursts. Cast again to burst it early.", 500),
        spell(WizardAffinity.SPACE, Ability.ULTIMATE, "hollow_purple", "Hollow Purple", "Stand still to charge a huge orb that hits enemies through walls."),
        new Spell("powder_trail", WizardAffinity.FIRE, Ability.SECONDARY, "Powder Trail",
                "Run to lay a fuse. Recast to light your bombs and any permitted TNT.", 500),
        new Spell("hot_potato", WizardAffinity.FIRE, Ability.SECONDARY, "Hot Potato",
                "Hops between foes. They can shoot it mid-hop. Bat it back with Fireball.", 500),
        new Spell("orbiting_blades", WizardAffinity.WIND, Ability.SECONDARY, "Orbiting Blades",
                "Repel foes with three blades. Dash to burst all at once.", 500),
        new Spell("boomerang_blade", WizardAffinity.WIND, Ability.SECONDARY, "Boomerang Blade",
                "Strike both ways. Catch the blade for half cooldown.", 500),
        new Spell("cloud_nine", WizardAffinity.WIND, Ability.SECONDARY, "Cloud Nine",
                "Stand on rain in midair. Water crops and douse fires.", 500),
        new Spell("skipping_stone", WizardAffinity.STONE, Ability.SECONDARY, "Skipping Stone",
                "Bank a stone off foes and terrain. Your wall counts twice.", 500),
        new Spell("earthdive", WizardAffinity.STONE, Ability.SECONDARY, "Earthdive",
                "Burrow past blows. Jump to burst out. Ground attacks hit.", 500),
        new Spell("shoulder_bloom", WizardAffinity.NATURE, Ability.SECONDARY, "Shoulder Bloom",
                "Shoots marked foes. Recast to heal the wearer. Sneak and recast to dismiss.", 500),
        new Spell("overripe", WizardAffinity.NATURE, Ability.SECONDARY, "Overripe",
                "Turn stored healing into thorns. Aim at a bloom or use yours.", 500),
        new Spell("vine_swing", WizardAffinity.NATURE, Ability.SECONDARY, "Vine Swing",
                "Swing from a block. Recast to let go. Pull a sneaking ally.", 500),
        // Keep the purchased spell, equipped slot, and recovery from Starlings.
        new Spell("starlings", WizardAffinity.SPACE, Ability.SECONDARY, "Shell Game",
                "Hide among four stars for 4s. Recast to burst out.", 500),
        new Spell("deja_vu", WizardAffinity.SPACE, Ability.SECONDARY, "Déjà Vu",
                "Throw a trap. Mix spells on marked foes. Recast to rewind.", 500)
    );
    public static Spell find(String id) { return ALL.stream().filter(s -> s.id().equals(id)).findFirst().orElse(null); }
    public static List<Spell> forAffinity(WizardAffinity affinity) { return ALL.stream().filter(s -> s.affinity() == affinity).toList(); }
    public static List<String> defaults(WizardAffinity affinity) {
        if (affinity == WizardAffinity.NONE) return List.of("fractured_beam");
        var spells = forAffinity(affinity);
        var result = new java.util.ArrayList<String>();
        for (var category : Category.values()) spells.stream().filter(s -> s.category() == category).findFirst().ifPresent(s -> result.add(s.id()));
        return List.copyOf(result);
    }
    /** Five numbered slots. Any owned spell may sit in any slot; categories are store metadata only. */
    public static final int SLOT_COUNT=5;
    public static boolean fits(Spell spell,int slot) { return spell!=null && slot>=0 && slot<SLOT_COUNT; }
    public static String slotLabel(int slot) { return "Slot "+(slot+1); }
    public static boolean slotOpen(List<String> owned,int slot) { return slot>=0 && slot<SLOT_COUNT; }
    public static List<Integer> visibleSlots(List<String> owned) { return List.of(0,1,2,3,4); }
    public static boolean valid(WizardAffinity affinity,List<String> ids) {
        if(affinity==WizardAffinity.NONE) return ids.equals(defaults(affinity));
        if(ids.size()!=SLOT_COUNT) return false;
        var seen=new java.util.HashSet<String>();
        for(int i=0;i<ids.size();i++) {if(ids.get(i).isEmpty())continue;var spell=find(ids.get(i));
            if(spell==null||spell.affinity()!=affinity||!fits(spell,i)||!seen.add(spell.id()))return false;}
        return true;
    }
    /** Preserves old selections by index, with blank added slots. */
    public static List<String> normalize(WizardAffinity affinity,List<String> ids) {
        if(affinity==WizardAffinity.NONE)return defaults(affinity);
        var result=new java.util.ArrayList<>(java.util.Collections.nCopies(SLOT_COUNT,""));
        if(ids!=null) for(int i=0;i<ids.size();i++) {
            var spell=find(ids.get(i));if(spell==null||spell.affinity()!=affinity||result.contains(spell.id()))continue;
            int target=i<SLOT_COUNT?i:result.indexOf("");
            if(target>=0&&result.get(target).isEmpty())result.set(target,spell.id());
        }
        return List.copyOf(result);
    }
    public static List<String> reconcile(WizardAffinity affinity,List<String> current,List<String> owned) {
        if(affinity==WizardAffinity.NONE)return defaults(affinity);
        // Seed an element's first loadout, including owned spells migrated from older saves.
        var result=new java.util.ArrayList<>(normalize(affinity,current == null ? owned : current));
        for(int i=0;i<SLOT_COUNT;i++)if(!slotOpen(owned,i)||!owned.contains(result.get(i)))result.set(i,"");
        return List.copyOf(result);
    }
    public static List<String> equip(WizardAffinity affinity,List<String> current,int slot,String id) {
        var spell=find(id);
        if(!valid(affinity,current)||slot<0||slot>=current.size()||spell==null||spell.affinity()!=affinity||!fits(spell,slot))return current;
        var next=new java.util.ArrayList<>(current);int oldSlot=next.indexOf(id);
        if(oldSlot>=0&&oldSlot!=slot){String displaced=next.get(slot);next.set(oldSlot,fits(find(displaced),oldSlot)?displaced:"");}
        next.set(slot,id);return valid(affinity,next)?List.copyOf(next):current;
    }
    private WandSpells() {}
}
