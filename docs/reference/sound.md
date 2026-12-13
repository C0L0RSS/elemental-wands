# Sound

Every explicit mod cue goes through `registry/ModSounds`. The entries in
`src/main/resources/assets/elementalwands/sounds.json` resolve directly to the mod's
Ogg Vorbis files. Captions live in the mod's `lang/en_us.json`. Leave Minecraft's
namespace, sound groups, controls and volume settings alone. The church ritual has
its own score. A regular zombie outside still sounds like a Minecraft zombie.

## The sound palette

- **Wands.** The cracked starter wand gives a short splintering note. Fire starts with
  flint and a pressure wave, Wind with feather wakes and thin blades, Stone with
  shifting grit and large contacts, Nature with wood, leaves and sap, and Space with
  bent pitches and reversed swells. `tools/sound/wands.py` mixes the attacks and
  releases, using the individual school modules for quieter textures. Listen to a
  whole spell, including its misses, catches and cooldowns.
- **Enemies.** `tools/sound/encounters.py` scores the Guardian, Hollow undead,
  Necromancer, Storm Roc and Pyre King. The Fire Spirit and Stone Zombie still have
  spawn eggs and use their own calls and impacts too.
  `tools/sound/greed.py` puts the First Wizard's copies of player spells in a lower
  register with wet ink and breath under the windups.
- **World and interface.** `tools/sound/world.py` holds the rituals, gate and gong,
  footsteps and block contacts, menu presses, page turns, direction ticks and level-up.
  The groups in `ModSounds` apply only to the blocks registered in `ModBlocks` and
  `ModSpellBlocks`. The wand screens choose their own button sounds.
- **Scenes.** `tools/sound/cinematics.py` has the crypt, summit and End scores,
  the Necromancer and First Wizard transformations and the Guardian's zombie. The
  nave and the Pyre King's hall have dedicated modules.

## Generated sounds

`tools/sound/instruments.py` combines the project's recorded stone and fabric with
synthesized voices, resonators, air and percussion. `tools/sound/score.py` places
these instruments in time and adds reflections. `synth.py` supplies the common
signal processing, stable random seeds and file writers. Register a new bank in
`recipes()` in `tools/build_sounds.py`.

```sh
python3 tools/build_sounds.py spell/fire/meteor --wav /tmp/listen
python3 tools/build_sounds.py --check
python3 tools/build_sounds.py --audit
./gradlew -I tools/audio_client_smoke.init.gradle runClient
```

`--check` needs NumPy. It checks the registry, direct references, files, recipe
outputs, English subtitles and Guardian cue shapes. `--audit` also decodes the
files and checks the format, sample peaks and channel counts. Rendering and
auditing need NumPy and soundfile 0.13 or newer. Rebuild only the names that
changed because a fresh Vorbis encode has different bytes even with the same
audio. A bare build without a name regenerates every recipe, including the Pyre intro.

The muted client check resolves the loaded event sets and subtitles, decodes
the Oggs in Minecraft and writes the listener cue sheets for the crypt, summit
and both End edits to `build/audio-client-smoke/`. It checks the loaded block
sound groups for unused events or sounds crossing between the mod and Minecraft.
It also presses each wand button style and checks for a single local click in
the UI category. The scene fixtures in
[Testing](testing.md#selecting-a-fixture) compare the ordered listener cues
with the camera schedules. The Fire expansion, Gale Daggers, Stone technique,
Nature expansion and Gravity Well fixtures also listen for key spell events
on the client. They check the selected file's namespace, positive volume and
pitch, spatial attenuation and the Players category while master volume is zero.

The [First Wizard fight test](first-wizard.md#the-fight) listens for the three
rising Sky Shear releases, Faultline's launch, Sweep's charge and the full
sweep after the transformation. It checks that these positional cues reach the
camera in the Hostile Creatures category. The test player jumps in response
to the sounds. For the full turn, the client reads the direction of the ring
to time the jump. Timed jumps should clear Sky Shear and both sweeps without
moving sideways. Faultline should still catch the player in the air.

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
come from its spires and have to cover the entire summit.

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
Recordings of stone striking stone give the fists distinct contacts, over a falling sub and
a low-mid burst for their weight. A recorded cliff fall supplies the debris. These sounds
keep a centered attack and carry stereo reflections from the side walls into a longer,
darker echo from the vault. Under the whole scene, `nave_air` carries the church's hum:
narrow bands of noise on D and A, in the title's key. It grows as the Guardian falls, cuts
out just before the fists, builds again through the lift and grab, and drops away for the
rip. The Guardian reaches in silence. The cloth strains with a tightening creak while it
braces (the cue starts 14 ticks before the tear), a slowed copy of the rip starts the tear
low, and the full rip and a weighted pop land as the halves fly apart, echoing off the walls. A low organ fifth swells under the pointing hand. On the title a deep stone toll
lands, and the minor chord rises out of its echo and dies away as the camera returns.
The editable recordings and CC0 credits are in `art/fractured_guardian/intro/foley/`.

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

For the Pyre King's intro, `client/PyreKingIntroSounds` holds the schedule and
`tools/sound/preview_pyre_king_intro.py` mirrors it to render the mix for review:

```sh
py -3 tools/sound/preview_pyre_king_intro.py OUT.wav --video SILENT.mp4 --out OUT.mp4
```

`SILENT.mp4` is a recording of the intro at one frame per tick. Change the
schedule in both places together. The files are timed to the scene's baked
beats, so retiming a beat means rebuilding them and hearing the mix again.

Keep this mix sparse. Its heavy blows get their low-mid body and the hall's
echo from `cavern`, `slam` and `rubble`. Leave space for the distant chains and
bell-like iron, especially when the screen is busy.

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

One event means one moment. Give a new moment its own event even when it reuses
audio; several events may point at the same file.

## Adding or replacing a sound

1. For a new moment, add a constant to `ModSounds` and an entry to `sounds.json`.
2. To replace audio, put a mono Ogg Vorbis file under
   `assets/elementalwands/sounds/` and point the event at it:

   ```json
   "spell.fire.inferno_wave.cast": {
     "subtitle": "subtitles.elementalwands.spell.fire.inferno_wave.cast",
     "sounds": ["elementalwands:spell/fire/inferno_wave_cast"]
   }
   ```

   List several files to get random variation. Stereo files play at full volume
   everywhere instead of from a position, so use mono for anything in the world.
3. Add the subtitle text to the language file when the subtitle key changes.
   Give simultaneous layers of the same action a shared key so one caption appears.
4. When one custom file replaces several layered events, point the main layer
   at the file and remove the other layers' play calls and events.

Pass `ModSounds.entry(...)` to explosion APIs that take a registry entry.
