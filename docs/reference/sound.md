# Sound

Every explicit mod cue goes through `registry/ModSounds`. The entries in
`src/main/resources/assets/elementalwands/sounds.json` resolve directly to the mod's
Ogg Vorbis files. Captions live in the mod's `lang/en_us.json`. Leave Minecraft's
namespace, sound groups, controls and volume settings alone. The church ritual has
its own score. A regular zombie outside still sounds like a Minecraft zombie.

## The sound palette

Most recipes in `tools/sound/` start with recorded performances. Each group has
its own cuts in `art/sound/` and a matching Python module. The
[recording credits](../../art/sound/CREDITS.md) link each excerpt to its source.

| Module | What to listen for |
| --- | --- |
| `counting_house.py` | The [Counting House](counting-house.md#watching-the-rebuild) plays an original four-bar chiptune. Synthesized mallets and a pulse wave climb to the hanging lanterns, then two notes answer at the counter. The score uses the Music slider. |
| `grove.py` | Seed pods in flight, stems breaking under tension and birds answering Full Bloom. A direct Seed hit opens a wet pod, a miss scatters dry fragments and a flower's smaller shot has its own launch. Vine Swing releases at the rider. Also bark, ash and bloom blocks. |
| `hearth.py` | Fire, the [Tithe Collector](burned-court.md), the Burned Gate and the Pyre King. Listen for wood popping as it catches and the different weights of the King's side cut, overhead blow and chain throw. |
| `summit.py` | Wind, clouds, the aerie and Storm Roc. The blades turn in the air. Moving fabric and wings give the larger gusts a pulse. |
| `quarry.py` | Stone, the Guardian, the Stone Zombie and hard block materials. Listen for loose pieces landing after the heavy contact. |
| `beyond.py` | Fractured Beam, Space and the wand screens. A shutter and a clock mark Déjà Vu, a bouncing marble marks Gravity Well. Paper, wood and a seal give the book its controls. |
| `catacombs.py` | The church, crypt, Necromancer and Hollow undead. Clothing, bones, animal voices and human performances follow the actors through the rituals and fights. |
| `midnight.py` | The End, Ink Bloom and the First Wizard. The intro's low toll and distant voices return as the ink takes the player's shape. The Wizard casts his own versions of the schools' spells. |

The sound groups in `ModSounds` apply only to blocks in `ModBlocks` and
`ModSpellBlocks`. The wand screens choose their own button sounds.

## Generated sounds

`tools/sound/foley.py` edits recordings in floating point at 44.1 kHz. A
`Bank` holds the cues for a group. Each `take` places one recording on the
timeline, with optional edits to speed, direction, filter, envelope and pan.
A tuple of names rotates through performances. A numeric pair varies a
parameter within limits. Each event and take index gets its own stable seed.
The room return uses a measured impulse response. Leave the direct strike
clear enough to localize, and listen through the release before adding layers.

```sh
python3 -m pip install numpy scipy 'soundfile>=0.13'
python3 tools/build_sounds.py spell/fire/meteor --wav .local-previews/listen
python3 tools/build_sounds.py --check
python3 tools/build_sounds.py --audit
./gradlew -I tools/audio_client_smoke.init.gradle runClient
```

`--check` needs NumPy. It checks the recording manifests, registry, direct
references, take order, recipe coverage, English subtitles and Guardian cue
shapes. `--audit` adds soundfile, decodes the sources and game files, and
checks formats, channel counts, silence, game peaks and duplicate decoded
takes. Rendering needs SciPy and soundfile 0.13 or newer. A build with no
filter regenerates the whole bank.
Limit builds to changed names since each Vorbis encode has a new stream
serial number. Compare decoded samples when checking reproducibility.

The muted client check resolves the loaded event sets and subtitles, decodes
the Oggs in Minecraft and writes the listener cue sheets for the crypt, summit
and both End edits to `build/audio-client-smoke/`. It checks the loaded block
sound groups for unused events or sounds crossing between the mod and Minecraft.
It also presses each wand button style and checks for a single local click in
the UI category, with silence for a repeat click on the selected bookmark.
The scene fixtures in
[Testing](testing.md#selecting-a-fixture) compare the ordered listener cues
with the camera schedules. The Fire expansion, Gale Daggers, Stone technique,
Nature expansion and Gravity Well fixtures also listen for key spell events
on the client. They check the selected file's namespace, positive volume and
pitch and spatial attenuation while master volume is zero. Spell cues use
Players. The client plays the Meteor explosion packet on Blocks, alongside
the separate local boom on Players.

The [First Wizard fight test](first-wizard.md#the-fight) listens for the three
rising Sky Shear releases, Faultline's charge and launch, Sweep's charge and the full
sweep after the transformation. It checks that these positional cues reach the
camera in the Hostile Creatures category. The test player jumps in response
to the sounds. For the full turn, the client reads the direction of the ring
to time the jump. Timed jumps should clear Sky Shear and both sweeps without
moving sideways. Faultline should still catch the player in the air. Its charge
plays at a pitch that puts the heavy beat on the aim lock. The sidestep case
checks that pitch and starts sprinting four ticks after the client sees the lock.

In Gravity Well, the player sprint jumps from the calm centre and spends one
Waylay Dash charge. The listener should receive one positional dash in the
Players category. The test checks the time to clear the burst and leave the pull.

```sh
./gradlew -I tools/first_wizard_fight_smoke.init.gradle runClient -PwizardCases=shear,faultline,sweep,phase-change,phase-jump,gravity-dash
```

After the muted client check, render the sheets as stereo WAVs with the installed Oggs.

```sh
python3 tools/sound/preview_scenes.py .local-previews/audio
python3 tools/sound/preview_scenes.py .local-previews/audio --scene summitwind --take 1
```

The Roc preview uses each shot's initial distance and pan and the midpoint of random
pitch ranges. A live listener moves with the camera. The preview omits the variable
wait inside the cloud and world sounds such as the fading gong and the crypt's braziers.

Use mono 44.1 kHz audio for positional events. Stereo is reserved for sounds at
the listener. Tune at the pitch and cadence of the call site. In particular,
Minecraft plays an explosion around 0.7 pitch, so the two wand explosion mixes
are sped up before encoding. For a repeating texture, keep a steady middle and
give the takes enough overlap for the fastest retrigger. Check the quietest
point between starts and the sum of the overlapping peaks. Keep sharp sparks
inside the body, where they won't be heard as stray clicks after it trails off.

The [Pyre King fight test](pyre-king.md#the-fight) checks the overlapping
fire sounds. Unbound ignites six lanes together. At the centre the same
take can play six times in sync. Check the mix at head height a few blocks
away as well as from the wide camera. Keep enough headroom for the blast
and the roar that is still ringing out.

## Hearing a ranged attack

A warning at the caster has to reach the player the attack can hit. For the
Guardian's throw, for example, that can be 48 blocks away. Pass the attack's reach
to `ModSounds.warningVolume`. Each extra unit of volume above one adds
16 blocks of linear falloff. At the far end of the targeting range the warning
keeps about 38% of its level. Leave local contacts, ground markers under the player
and impact sounds at their own levels. The [Roc's calls](storm-summit.md#phase-one)
come from its spires and have to cover the entire summit. Meteor's warning
accounts for its height above the target. The drop to the predicted landing
surface controls the pitch. Below 20 blocks, a short crack replaces the long
build so it can die away before the impact. Boomerang Blade's whistle starts
at the turning point and must reach the caster across a full 16-block throw.
Shorter returns get quieter. An immediate catch plays the glove alone.

Listen for repeated sounds in a crowd. One Guardian volley needs one launch
per tick even when several players are targeted. Déjà Vu uses a quiet, high tick
as the crystal leaves the hand and a lower tick when it opens. A pulse plays each
crack pitch once per trap per tick. A group rewinding together shares one
snap at the trap centre, even from opposite tips of the diamond. Distant
targets that could not return still get a local sound.

## Cinematic sound

`client/IntroSoundPlayer` schedules cues at each watcher's ears on that player's
camera clock. It uses the Hostile Creatures category. The game clamps listener
volume at 1. Use `"stream": true` on long beds. Skipping fades active listener
cues and silences future ones for that player. A new take stops any earlier mix.

`client/IntroScores` uses the crypt's animation constants, the summit track for
the selected landing, and the full or short End track. The short edit starts
with the hanging pool and omits the dragon. The Roc's wingbeats, calls and
landings stay in the scene at their source, including the five schools' spell
sounds. For wide shots the distance from camera to source sets a minimum
playback range, so even distant thunder carries across the arena. The Roc's cloud
wind loops while the camera clock waits for the world to load. It starts again if
the world changes during the wait, then fades into the summit shot. A skip fades
the wind, positioned effects and music together.

**GREED.** On portal entry the sustained opening of either cut can start
up to 30 ticks into the first shot. `IntroSoundPlayer` still drops other cues
that arrive ten ticks late, so a joining ally hears only the current beat.
In `tools/sound/midnight.py`, `island` carries the bowed bass under the
opening fight. On the full cut, `IntroScores.end` starts `whip` 28 ticks
before `miss` so the crack lands as the dragon ducks. The floor impact
uses `lash`. The wing catches on `wound` and tears loose 13 ticks into
the cry. `spit` and `repel` follow the launch and impact of the short
firebolt. `strain` starts 34 ticks before `turn` and follows the pulse up
the wing. The wing buckles four ticks before the cut. `skim` scrapes
across the stone between the braking wingbeats.

A low toll returns in `pool`, which can open the retry on its own.
Start the three breaths in `spread` at 6.05, 7.15 and 8.25 seconds after
touchdown to follow the folds in `SkyPour`. Keep room for the wet impacts in
`form`. The last breath in `raise` leaves a pause before the low chord. Five
small sounds follow the lost letters on the title card. Rebuild the End cues
with `python3 tools/build_sounds.py cinematic/end_intro/`.

The crypt's braziers light outwards in the world. The rest of the crypt score
follows the camera. The mid-fight transformations use positional sounds.
The server sends them to players within 128 blocks of the source, so a watcher
whose body is on the other side of the arena still receives them. The listener's
camera determines the distance and direction heard.

The Guardian's camera and sound share one score. `sound_cues` in
`art/fractured_guardian/intro/build_intro.py` times footsteps from the zombie's
stride, the slam from fist contact, and the flyby from the instant the thrown half
passes the players. Rebuild the track with that script's `--install` after retiming. On the
Windows PC that bake is not byte-identical (see [status](../STATUS.md)), so a change to cue
volumes alone is written into the `sounds` list of both track files instead.
The nave starts with distant bells, faint voices and pebbles skipping across
stone. The fists hit before the floor gives way. Leave space for the zombie
as the Guardian reaches. The cloth starts to strain 14 ticks before the rip.
The pointing gesture brings back the distant voices. The mallet, bell and
crowd in the title chord arrive as the name appears.

The zombie's four footfalls, three groans and two hurt takes are mod audio.
For each step or call the score's `echo_of` points to its original tick. Each
echo must use the same take as the direct sound. For the thrown half,
`flyby_shape` in `build_intro.py` gives the groan a gain and pitch at each tick.
The player applies those lists, holding the final values. Pitch also changes
the take's speed. It rises to about 19% sharp on approach and falls to 15% flat
going away, inside the game's 0.5–2 range. The flyby has no echoes.

The listening preview uses only the mod's Oggs. It applies the same curves,
centers the mono files and preserves the stereo room on the others.
For a recorded run, the muted nave fixture's cue log supplies the exact files and frames.

```sh
python3 tools/build_sounds.py cinematic/guardian_intro/
python3 tools/sound/preview_guardian_intro.py .local-previews/guardian-intro-sound/guardian-intro.wav
python3 tools/sound/preview_guardian_intro.py .local-previews/guardian-intro-sound/guardian-native-mix.wav --capture build/nave-client-smoke/guardian-intro-cues.tsv --video SILENT.mp4 --out .local-previews/guardian-intro-sound/guardian-intro.mp4
```

For the Pyre King's intro, `client/PyreKingIntroSounds` holds the schedule.
`tools/sound/preview_pyre_king_intro.py` mirrors it. Keep both in sync.
The default preview cycles through performances. Add `--take 1` to shift
the selection. For an exact playback of the captured takes, use the cue
sheet written by the muted video fixture. Encode one frame per tick at
20 fps or one every two ticks at 10 fps.

```sh
./gradlew -I tools/pyre_king_intro_smoke.init.gradle runClient -PpyreIntroEvery=1
python3 tools/sound/preview_pyre_king_intro.py OUT.wav --capture build/pyre-king-intro-smoke/pyre-king-intro-cues.tsv --video SILENT.mp4 --out OUT.mp4
```

A gong without its attack hangs in the empty hall. It comes back in full
under the title. The sword lands 28 ticks into its drop. The wrist chain
lifts in the hall track. The mask lights on the grip, 25 ticks before the
blade catches. Check these beats and the shard pulse against the picture
if the track moves. Keep the last haul sparse so the throw, taut chain and
landing carry across the hall.
Both video preview tools need PyAV to mux the mix with a recording.

## Event names

| Pattern | Used for |
| --- | --- |
| `spell.<element>.<spell>.<moment>` | Player spells, including spell projectiles and managers |
| `entity.<mob>.<action>.<moment>` | Boss and mob attacks, `entity.<mob>.voice.<kind>` for calls shared across attacks, `ambient`, `hurt`, `death`, `step` for the standard slots |
| `cinematic.<scene>.<cue>` | Intro and transformation cutscenes |
| `world.<place>.<moment>` | Arena, church, crypt, gate and aerie cues |
| `block.<material>.<moment>` | Break, step, place, hit and fall on mod blocks |
| `ui.wand.<moment>` | Wand screens, directions and level-up |

`<spell>` is the player-facing spell name. Sounds layered at one moment carry a
layer word, for example `impact_boom` and `impact_crack`. The Java constant is
the id in upper case with dots as underscores.

Give each moment a distinct event. Use a shared subtitle key for simultaneous
layers of one action so a single caption appears.

## Adding or replacing a sound

1. Register a new event in `ModSounds`, add its subtitle in `lang/en_us.json`
   and list its takes in `sounds.json`. Keep the family and group as folders.
   Join the remaining words with underscores. Use a bare filename for one
   take or number all the takes from `_1` in order. For example,
   `spell.nature.seed.hit` starts at `elementalwands:spell/nature/seed_hit_1`.
2. Credit new recordings in the group's `sources.json`. Put the edited
   mono FLAC cuts next to it. To trace an existing cue, find its
   `bank.cue` or `bank.custom` in the module, then look up its layer names
   in `excerpts` and follow the IDs to `recordings`.
3. Score the cue at game speed. `bank.cue(event, seconds, peak, *layers)`
   takes the variant count from `sounds.json`. For a custom mix, register a
   function of `(rng, index)` returning mono samples or a listener stereo
   array with two columns. Register new groups in `tools/build_sounds.py`.
4. Rebuild the affected names, remove any retired takes and run the checks
   above. Listen to a whole cast and its repeats, including misses and
   recoveries, at the volume and pitch from the Java call site.

Pass `ModSounds.entry(...)` to explosion APIs that take a registry entry.
