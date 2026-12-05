# Sound

Every sound should be a mod-owned event in `registry/ModSounds`, named for the
moment it belongs to. `src/main/resources/assets/elementalwands/sounds.json`
decides what each event plays, so audio is replaced there without touching
gameplay code. Some code still plays vanilla `SoundEvents` directly and must move
to events before its audio can be replaced: the Pyre King's fight
(`PyreKingCombat`, `PyreKingFireBlock`), the Burned Gate (`PyreGate`,
`PyreGateVeilBlock`), the First Wizard's fight, spells and Ink Bloom, the End's
intro (`EndIntro`) and the Storm Roc's landings (`StormRocLandingEffects`).

## Current state

All five wand elements play generated audio from `sounds/spell/<element>/`.
The developer has listened to every set outside the game and accepted all five
for use and wants to revisit Wind. Their in-game balance still awaits a listening pass.
The Fractured Guardian and Pyre King intros have original audio under
`sounds/cinematic/guardian_intro/` and `sounds/cinematic/pyre_king_intro/`.
The zombie in the Guardian intro uses Minecraft's regular footsteps, idle calls and hurt sound.
Other boss, mob and world sounds use Minecraft audio. Mod-owned events that redirect
through a `"type": "event"` entry generally keep the vanilla subtitle.

## Generated sounds

`tools/sound/synth.py` provides the shared synthesis functions. Each element has a
recipe module in `tools/sound/`. The cinematic recipes live alongside them in
`guardian_intro.py` and `pyre_king_intro.py`. Each module describes its sound palette
and lists its output files. Register new modules in `recipes()` in `tools/build_sounds.py`.

```sh
python3 tools/build_sounds.py meteor --wav /tmp/listen   # rebuild matching sounds, with WAV copies
python3 tools/build_sounds.py --check                    # events, files and subtitles agree
```

Building needs `numpy` and `soundfile`. The Guardian's high-quality Vorbis output
uses the compression control in `soundfile` 0.13 or newer. An Ogg file differs byte-for-byte on
every encode, so rebuild only the sounds whose recipe changed. Recipes are
written for pitch 1.0 at the call site. The exception is a sound passed to an
explosion, which Minecraft plays near 0.7 pitch; pre-shift it with `repitch`.

Keep sparse high clicks, such as sparks, inside the loud part of a sound. Once
the body has faded they are heard as stray ticks on the tail.

## Cinematic sound

The two cinematic mixes use `client/IntroSoundPlayer`. Each watcher hears the cues on
their camera clock at the listener's position. Minecraft clamps cue volume at 1.
Adjust the recipe if a file needs more
level. Long beds use `"stream": true` in `sounds.json`. Skipping fades that player's
active sounds and silences their remaining cues. A cue with `gain` and `pitch` lists in the
Guardian's score is shaped: the player sets that sound's volume (times its cue volume) and
pitch from the lists on each tick it plays, holding the last values, and the game applies
them to the playing source. Pitch also changes the take's speed, and the game clamps it
to 0.5–2.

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

The zombie's footsteps, idle calls and grip hurt sound use vanilla events at normal
pitch. For each step or call, the score's `echo_of` points to the original tick.
The client plays the same game-selected take twice more at falling volume. For a laugh,
the thrown half groans as it flies past the players: a vanilla groan shaped by
`flyby_shape` in `build_intro.py`. It grows with the half's closeness to the camera and
falls away after the pass. Its pitch follows an exaggerated Doppler shift, about 19% sharp
on the approach and 15% flat going away. The flyby whoosh sits under it, and it has no
echoes. The preview renders the shape the same way. The
preview centers mono files and preserves the stereo room on the mod's Oggs. It
uses the Lunar shared asset cache by default. Pass `--minecraft-assets`
to select another 1.21.10 assets folder containing `indexes/27.json` and `objects/`.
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

What the developer asked for in it: heavy blows with a low-mid body and the
hall's echo, not "a small thud" (`cavern`, `slam` and `rubble` in the module);
distant chains and iron that ring like bells; and few sounds where the screen is
busy, where small foley reads as noise rather than menace.

## Event names

| Pattern | Used for |
| --- | --- |
| `spell.<element>.<spell>.<moment>` | Player spells, including spell projectiles and managers |
| `entity.<mob>.<action>.<moment>` | Boss and mob attacks; `entity.<mob>.voice.<kind>` for calls shared across attacks; `ambient`, `hurt`, `death`, `step` for the standard slots |
| `cinematic.<scene>.<cue>` | Intro and transformation cutscenes |
| `world.<place>.<moment>` | Arena, church, crypt and aerie lifecycle sounds |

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
   "spell.fire.inferno_wave.cast_ignite": {
     "subtitle": "subtitles.elementalwands.spell.fire.inferno_wave.cast",
     "sounds": ["elementalwands:spell/fire/inferno_wave_cast"]
   }
   ```

   List several files to get random variation. Stereo files play at full volume
   everywhere instead of from a position, so use mono for anything in the world.
3. Add the subtitle text to the language file when the subtitle key changes.
4. When one custom file replaces several layered events, point the main layer
   at the file and remove the other layers' play calls and events.

Explosions take a registry entry: use `ModSounds.entry(...)`.

Block place and break sounds on mod blocks still use vanilla `BlockSoundGroup`
values in `ModBlocks` and `ModSpellBlocks`.
