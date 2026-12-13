package com.anton.elementalwands.entity.roc;

/**
 * Starting values for both phases, to tune in playtests. Damage is raw: against vanilla full
 * diamond (20 armor, 8 toughness) FEATHER_DAMAGE is about 4 hearts on Normal. World difficulty
 * scales it like the other bosses (Easy about halves it, Hard is x1.5); Normal is the intended fight.
 */
public final class StormRocRules {
    private StormRocRules() {}

    // Stage timing, in ticks. A sky stretch lasts as long as the attacks it makes there; see
    // StormRocBrain.skyMoves.
    public static final int DIVE_TICKS = 60, STUCK_TICKS = 120;
    /**
     * Its takeoff as the brawl ends: crouched, it turns onto its way out, and its feet leave the rock
     * at TAKEOFF_PUSH as its downbeat blasts everyone back. Its first beats lift it slowly, then it
     * flies out past its spire and banks round onto it (see RocApproach); LAND_LEAD before it arrives
     * it flares into its landing, or, bound for the phase change, flies on in the flight loop. Its
     * clip lasts TAKEOFF_TICKS - LAND_LEAD.
     */
    public static final int TAKEOFF_TICKS = 112, TAKEOFF_PUSH = 24;
    /**
     * The dive, and the chain smash's first slam, hold it on its spire for DIVE_PUSH while it crouches,
     * as every attack from the air does, then launch it; the impact stays at DIVE_TICKS. Stuck, it gathers
     * itself to rip free from STUCK_GATHER, crackling, and its bill comes loose at tick 100.
     */
    public static final int DIVE_PUSH = 8, STUCK_GATHER = 88;

    /** Harmless distant bolts, for the storm's look: nothing falls on the summit from the sky. */
    public static final int DISTANT_EVERY = 100;

    /**
     * An aerial call stays at the bird. Every perch is over 90 blocks from a listener at
     * centre. Minecraft's linear falloff spans 16 blocks per unit above volume one, so
     * 256 blocks leaves at least a third of the gain even on the opposite rim.
     */
    public static final float SPIRE_CALL_VOLUME = 16f;

    // The sky stretch: between brawls it attacks from the air, where spells can reach it, then dives.
    /**
     * It touches down on a spire LAND_LEAD after it flares into its landing, and acts SKY_AT later,
     * when the landing's clip (LAND_LEAD + SKY_AT) ends: its next attack from the air, or its dive. It
     * crouches on its spire for SPIRE_PUSH before it leaves it, and its legs start reaching for a
     * spire LAND_REACH before its landing begins.
     */
    public static final int SKY_AT = 34, SPIRE_PUSH = 8, LAND_LEAD = 16, LAND_REACH = 9;
    /**
     * The flyby. Crouched on its spire it turns onto a line through a challenger, then flies it:
     * down to PASS_HEIGHT blocks over the rock by the rim, across the summit at PASS_SPEED blocks a
     * tick (after gathering speed for PASS_RAMP ticks) and up onto the spire beyond. Lightning from
     * its bill walks the line PASS_FRONT blocks ahead of it. The whole line is marked, thinly, as it
     * leaves its spire and never moves; it strikes LANE_RADIUS either side, in steps of LANE_SPACING,
     * the first never sooner than LANE_WARNING. Each player is hit once, on the rock or jumping, and
     * its body stays within spell reach the whole way across.
     */
    public static final double PASS_HEIGHT = 13, PASS_SPEED = 1.7, PASS_FRONT = 10, LANE_RADIUS = 3.5, LANE_SPACING = 4;
    public static final int PASS_RAMP = 24, LANE_WARNING = 30;
    /** The flyby's line and the swoop's aim go through a challenger no further than this from the centre. */
    public static final double AIM_WITHIN = 50;
    /** How sharply it slows on its way up onto a spire: higher brakes earlier and takes longer. */
    public static final double PASS_BRAKE = 1.6;
    /**
     * The talon swoop. From its spire it glides down at one challenger, gathering speed over
     * SWOOP_RAMP ticks to SWOOP_SPEED blocks a tick and turning after where they are heading at up
     * to SWOOP_TURN degrees a tick. SWOOP_STRIKE ticks out its aim locks and its swoop clip begins
     * (art/storm_roc/build_runtime.py: SWOOP_STRIKE, SWOOP_TICKS): it flies straight, its talons
     * skim the rock for SWOOP_RAKE blocks either side of its aim, and anyone within SWOOP_RADIUS of
     * them is raked and thrown aside. Then it climbs onto the spire beyond.
     */
    public static final double SWOOP_SPEED = 1.25, SWOOP_RADIUS = 3, SWOOP_RAKE = 6, SWOOP_PUSH = 1.1;
    public static final int SWOOP_STRIKE = 24, SWOOP_TICKS = 48, SWOOP_RAMP = 20;
    public static final float SWOOP_TURN = 2.5f, SWOOP_DAMAGE = 31.25f;
    /**
     * The wing gale. It glides down from its spire over GALE_IN ticks to hover GALE_HEIGHT blocks over
     * the rock, GALE_INSIDE blocks inside the rim, turning slowly (GALE_TURN degrees a tick) toward
     * its challengers. Its hover clip beats once every GALE_BEAT ticks, the downstroke at GALE_GUST
     * (build_runtime.py: GALE, GALE_GUST): each one shoves everyone within GALE_HALF degrees of its
     * facing away from it (GALE_PUSH; less for a player who is sneaking, more for one in the air),
     * never off the edge. It beats GALE_BEATS times (GALE_BEATS_TWO in phase two), then flies back.
     */
    public static final int GALE_BEAT = 32, GALE_GUST = 20, GALE_BEATS = 3, GALE_BEATS_TWO = 4, GALE_IN = 36;
    public static final double GALE_HEIGHT = 12, GALE_INSIDE = 4, GALE_PUSH = .55, GALE_HALF = 70, GALE_BRACE = .35, GALE_AIRBORNE = 1.5;
    public static final float GALE_TURN = 1.5f;
    /**
     * The feather volley. It leaves its spire and circles in over VOLLEY_ARC ticks, VOLLEY_RADIUS
     * blocks from the centre and VOLLEY_HEIGHT over the rock, to the spire two round. On each of its
     * flight loop's two power strokes (VOLLEY_FANS, ticks of the flight clip) its wings fling a fan of
     * FEATHERS feathers (FEATHERS_TWO in phase two) at one challenger: the middle one where they are
     * heading, the rest FEATHER_LANE blocks apart either side, spreading from FEATHER_SPREAD apart
     * under it so that no two cross. A feather flies straight at
     * FEATHER_SPEED blocks a tick, hits the first challenger within FEATHER_RADIUS of it, and sticks
     * in the rock (or in the first rock in its way) for FEATHER_STICK ticks.
     */
    public static final int VOLLEY_ARC = 90, FEATHERS = 5, FEATHERS_TWO = 7, FEATHER_STICK = 40;
    public static final int[] VOLLEY_FANS = {31, 72};
    public static final double VOLLEY_RADIUS = 40, VOLLEY_HEIGHT = 16, VOLLEY_SWEEP = .8;
    public static final double FEATHER_SPEED = 1, FEATHER_SPEED_TWO = 1.15, FEATHER_LANE = 3.2, FEATHER_SPREAD = .8, FEATHER_RADIUS = .7;
    public static final float FEATHER_DAMAGE = 20;

    // Tornadoes, the dive and its blast.
    /**
     * The dive lands on its challengers, not on the summit's centre. From the middle of its circle
     * a sprint gets out with half a second to spare and a walk does not.
     */
    public static final double DIVE_RADIUS = 12, TORNADO_RADIUS = 5;
    /** A tornado catches anyone inside this share of its radius; its winds drag from this multiple of it. */
    public static final double TORNADO_CATCH = .45, TORNADO_REACH = 1.8;
    /**
     * Blocks a tornado moves per tick, a quarter of a walk. In the sky stretch it turns slowly toward
     * the nearest challenger on the rock; in the brawl it only wanders.
     */
    public static final double TORNADO_SPEED = .055;
    /** A caught player is whirled this high up the funnel (at phase one's radius). */
    public static final double TORNADO_LIFT = 10;
    public static final double SAFE_RADIUS = 32;
    /**
     * A landing sends no ring across the rock. Its blast shoves everyone within its reach away from
     * it at once, hardest beside it, without damage: the dive's, the chain smash's, the Raptor
     * Strike's and the Thunderclap's (WING_REACH), each as reach and strength.
     */
    public static final double DIVE_BLAST = 30, DIVE_BLAST_PUSH = .9, SMASH_BLAST = 20, SMASH_BLAST_PUSH = .6, POUNCE_BLAST = 14, POUNCE_BLAST_PUSH = .6;
    /**
     * The fight opens with its summon on its home spire (art/storm_roc/build_runtime.py: SUMMON,
     * SUMMON_CALL): it screams a bolt into the clouds at SUMMON_SCREAM, the storm strikes the first
     * tornado's spot at SUMMON_CALL as the funnel starts to form, and it is back on its perch at
     * SUMMON_TICKS; SKY_AT later it dives.
     */
    public static final int SUMMON_TICKS = 88, SUMMON_CALL = 34, SUMMON_SCREAM = 30;
    /** A new tornado touches down from the cloud over this long, harmless until it has formed. */
    public static final int TORNADO_FORM = 50;
    /** A caught player spins this long, then is thrown and can't be caught again for TORNADO_IMMUNITY. */
    public static final int TORNADO_HOLD = 36, TORNADO_IMMUNITY = 60, TORNADO_CHIP_EVERY = 30;

    // Damage.
    public static final float DIVE_DAMAGE = 50;
    public static final float SWING_DAMAGE = 23.2f, BITE_DAMAGE = 31.25f, SCREAM_DAMAGE = 31.25f, WING_DAMAGE = 31.25f;
    /** About 6.5 hearts through full diamond on Normal: at 35.9 (ten hearts) it killed a player at full health. */
    public static final float POUNCE_DAMAGE = 27.4f, TORNADO_DAMAGE = 16.5f;
    public static final float STAMPEDE_DAMAGE = 31.25f, TORNADO_CHIP = 8, FOOT_DAMAGE = 14, CAW_DAMAGE = 31.25f;
    public static final float LANE_DAMAGE = 31.25f, LANE_DAMAGE_TWO = 33.6f;
    /**
     * Roc hits skip vanilla's hurt cooldown. Inside this short window a new hit only adds its excess
     * over the largest recent one: two feathers, a crush and a foot, or a chip and a rake never stack.
     */
    public static final int STACK_TICKS = 8;
    /** Feet moving faster than this per tick are stepping and hurt anyone under them. */
    public static final double STOMP_MOTION = .1, FOOT_RADIUS = 2;
    public static final int FOOT_COOLDOWN = 20;

    // Brawl.
    /** Hit radii around the bill at each attack's impact, and the scream's half width. */
    public static final double BITE_RADIUS = 5, SWING_RADIUS = 5.5, SCREAM_HALF_WIDTH = 3;
    /** How hard the Storm Scream shoves everyone in its line back along it. */
    public static final double SCREAM_PUSH = 1.2;
    /**
     * The Storm Sweep: its bill scythes the front for SWING_SWEEP ticks from its impact, throwing
     * everyone it catches sideways (SWING_PUSH).
     */
    public static final int SWING_SWEEP = 8;
    public static final double SWING_PUSH = 1.4;
    /**
     * The Thunder Bite: how hard its burst throws everyone it catches away from the Roc, and how far
     * its lunge can leap forward to bite where its prey stood when the aim locked.
     */
    public static final double BITE_PUSH = 1.2, BITE_LUNGE = 10;
    /**
     * When its prey is out of reach at the aim lock it leaps instead (the bite_leap clip), slower as
     * befits its size: it pushes off at BITE_LEAP (2.15 s), lands at BITE_LAND (2.75 s), bites at
     * BITE_LEAP_IMPACT and is done at BITE_LEAP_DURATION, where the standing bite uses its Action's.
     */
    public static final int BITE_LEAP = 43, BITE_LAND = 55, BITE_LEAP_IMPACT = 56, BITE_LEAP_DURATION = 88;
    /**
     * It chooses between the standing bite and the leap at BITE_DECIDE, where the two clips part.
     * The leap's aim follows on through its crouch and locks at BITE_LEAP_LOCK, as long before its
     * bite as the standing bite's.
     */
    public static final int BITE_DECIDE = 24, BITE_LEAP_LOCK = 36;
    /** How far beyond the standing bite's reach its prey must be for it to leap. */
    public static final double BITE_LEAP_MIN = 2;
    /**
     * The Thunderclap's blast reaches WING_REACH; a player closer than WING_REACH - 2 can draw it.
     * Everyone it reaches is thrown away from the Roc (WING_PUSH), unhurt unless it landed on them.
     */
    public static final double WING_REACH = 16, WING_PUSH = 1.4;
    /**
     * The Thunderclap's leap: it leaves the rock at WING_LIFT, rises WING_HEIGHT blocks to its apex
     * at WING_APEX, hangs there to WING_DROP, then smashes down and lands on the Action's impact,
     * crushing anyone within WING_CRUSH of it under it as its blast throws the rest back.
     */
    public static final int WING_LIFT = 17, WING_APEX = 35, WING_DROP = 41;
    public static final double WING_HEIGHT = 9, WING_CRUSH = 7;
    /**
     * A player who hits it from beyond this distance, or stays beyond it for KEPT_AWAY ticks, is
     * keeping away, and draws the Thunder Charge and the Raptor Strike. The charge is offered from
     * CHARGE_MIN blocks.
     */
    public static final double RANGED_DISTANCE = 22, CHARGE_MIN = 16;
    public static final int RANGED_MEMORY = 160, STAMPEDE_COOLDOWN = 160, KEPT_AWAY = 100;
    /**
     * The Thunder Charge launches on the Action's impact and runs at STAMPEDE_SPEED blocks a tick,
     * its stride's pace, for as long as the charge lasts, trampling anyone within
     * STAMPEDE_HALF_WIDTH of its path. It steers toward its target at up to STAMPEDE_TURN degrees
     * a tick until it is within STAMPEDE_COMMIT blocks, then holds its line and runs on
     * STAMPEDE_PAST blocks beyond where its target stood (stopping short of the rim, and after
     * STAMPEDE_MAX_RUN ticks at most). It skids on the next stride boundary, STAMPEDE_SKID blocks
     * over STAMPEDE_SKID_TICKS, and is back in its guard STAMPEDE_AFTER ticks after the skid began.
     * Its clips match build_runtime.py: the windup hands over to the run loop at STAMPEDE_RUN_AT,
     * whose stride is STAMPEDE_STRIDE ticks, and the skid clip is STAMPEDE_AFTER ticks long.
     */
    public static final int STAMPEDE_RUN_AT = 53, STAMPEDE_STRIDE = 9, STAMPEDE_MAX_RUN = 90, STAMPEDE_SKID_TICKS = 16, STAMPEDE_AFTER = 38;
    public static final double STAMPEDE_HALF_WIDTH = 4.5, STAMPEDE_SKID = 5, STAMPEDE_SPEED = .77, STAMPEDE_COMMIT = 15, STAMPEDE_PAST = 8;
    public static final float STAMPEDE_TURN = 2;
    /** The Raptor Strike is likeliest at a target this far away, or after this many attacks in one spot. */
    public static final double POUNCE_FAR = 26;
    public static final int ACTIONS_BEFORE_POUNCE = 4;
    /**
     * The Raptor Strike's leap: it pushes off at POUNCE_LAUNCH and flies flat and fast on a low arc,
     * at most POUNCE_HEIGHT blocks up, onto where its prey stood when its aim locked; its talons
     * strike there on the Action's impact.
     */
    public static final int POUNCE_LAUNCH = 32;
    public static final double POUNCE_HEIGHT = 4, POUNCE_RADIUS = 5;
    /**
     * Degrees per tick its body turns on the rock, resting or winding up: 80 a second, so a player
     * who gets beside it is off its bill until it comes round, and only the Thunderclap answers
     * them. In flight it turns faster.
     */
    public static final float TURN_RATE = 4, FLIGHT_TURN_RATE = 10;
    /** Beyond this many degrees off its facing a player is beside or behind it. */
    public static final double FRONT = 55;
    /**
     * Its aims run ahead of a runner by how far they will have gone when the hit lands, at most
     * this many blocks, and stop following at the Action's lock: a straight line is hit, a sharp
     * turn after the lock is the dodge.
     */
    public static final double LEAD_CAP = 8;
    /** A player's damage counts half as much toward being targeted after this many ticks. */
    public static final int THREAT_HALF_LIFE = 100;
    /** Nobody goes this long without being attacked, whatever the threat says. */
    public static final int NEGLECT = 200;
    /** Targeting weights beside threat (damage points): eating, standing still, and each second unattacked. */
    public static final double HEALING_PRIORITY = 40, STILL_PRIORITY = 15, NEGLECT_PRIORITY = 4;
    /** A player counts as standing still after this many ticks slower than STILL_SPEED blocks a tick. */
    public static final int STILL_TICKS = 15;
    public static final double STILL_SPEED = .05;
    /** How long it remembers a spent dash. */
    public static final int DASH_MEMORY = 30;
    /**
     * Its rest after a string, solo on Normal (1.25 s, after the last clip's own recovery), and the
     * gap between two attacks of one string.
     */
    public static final int REST = 25, STRING_GAP = 4;

    public static final double LANDING_SHARE = .125, PHASE_GATE = .5;
    /**
     * 1,000 alone; each extra player adds {@link com.anton.elementalwands.entity.BossPartyHealth}'s share of
     * that. A landing's eighth is then 125, about twenty primary-fire hits (6 to 7 each, once a second).
     */
    public static int health(int players) { return com.anton.elementalwands.entity.BossPartyHealth.of(1000, players); }

    // Phase two: the storm is on its side. It attacks from the air twice as often and strings longer.
    /**
     * The storm gathers this long between the phase-one takeoff and phase two's first sky stretch.
     * From CHARGE_DESCENT it flies down onto the tallest spire, out past it and round (see RocApproach).
     */
    public static final int CHARGE_TICKS = 208, CHARGE_DESCENT = 120;
    /** Distant bolts come often in the storm. */
    public static final int DISTANT_EVERY_TWO = 24;
    /** Phase two's tornadoes are larger, and a third joins them. */
    public static final double TORNADO_RADIUS_TWO = 7;
    public static final int TORNADOES_TWO = 3;
    /**
     * The chain smash replaces the dive: SMASHES beak slams, each at a player. The first falls from
     * the sky after FIRST_SMASH_WARNING. Each later one's circle appears as the last slam lands; it
     * stays buried for SMASH_PAUSE, then rips free and hops at most SMASH_HOP blocks over
     * SMASH_WARNING, so a hop's circle warns for both: long enough to sprint out of from its middle.
     * Only the last leaves it stuck.
     */
    public static final int SMASHES = 4, FIRST_SMASH_WARNING = 40, SMASH_WARNING = 24, SMASH_PAUSE = 14;
    public static final double SMASH_RADIUS = 8, SMASH_HOP = 25;
    /** The first smash falls like the dive and is as deadly; the hops are about 6 hearts. */
    public static final float HOP_DAMAGE = 26.06f;

    public enum Stage { IDLE, SUMMON, AIR, DIVE, SMASH, STUCK, BRAWL, TAKEOFF, CHARGE, COMPLETE }

    /**
     * impact: the tick its hit lands. lock: the tick it stops turning to follow its aim, which runs
     * ahead of its target (sweeps aim once, when chosen). The bite's leap locks at BITE_LEAP_LOCK
     * and the Raptor Strike as it launches. duration includes recovery.
     */
    public enum Action {
        BITE("bite", 46, 26, 78),
        SWING_LEFT("swing_left", 25, 16, 52),
        SWING_RIGHT("swing_right", 25, 16, 52),
        SCREAM("scream", 32, 14, 58),
        WING("wing", 52, 0, 80),
        POUNCE("pounce", 52, 32, 80),
        // The Thunder Charge ends STAMPEDE_AFTER ticks after its skid starts; this is its longest run.
        STAMPEDE("stampede", 44, 36, STAMPEDE_RUN_AT + STAMPEDE_MAX_RUN + STAMPEDE_STRIDE + STAMPEDE_AFTER);

        public final String pose;
        public final int impact, lock, duration;
        Action(String pose, int impact, int lock, int duration) {
            this.pose = pose; this.impact = impact; this.lock = lock; this.duration = duration;
        }
        public boolean swing() { return this == SWING_LEFT || this == SWING_RIGHT; }
    }
}
