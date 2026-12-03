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
for use; Wind is the one they want to revisit. None of it has been heard in
game yet. The Pyre King's intro plays generated audio from
`sounds/cinematic/pyre_king_intro/` (see [cinematic sound](#cinematic-sound)).
Every other boss, mob, cutscene and world event still redirects to the vanilla
sound it used before, through a `"type": "event"` entry, and keeps that vanilla
sound's subtitle. Volume, pitch, category and position stay at the call site.

## Generated sounds

Generated audio is synthesized, not sampled. `tools/sound/synth.py` holds the
shared building blocks. One module per element (`tools/sound/fire.py`, `wind.py`,
`stone.py`, `nature.py`, `space.py`) and one per cinematic
(`tools/sound/pyre_king_intro.py`) holds the recipes and the list of files they
produce. Each module's opening comment describes its voice and what the developer
has rejected. List a new module in `recipes()` in `tools/build_sounds.py`.

```sh
python3 tools/build_sounds.py meteor --wav /tmp/listen   # rebuild matching sounds, with WAV copies
python3 tools/build_sounds.py --check                    # events, files and subtitles agree
```

Building needs `numpy` and `soundfile`. An Ogg file differs byte-for-byte on
every encode, so rebuild only the sounds whose recipe changed. Recipes are
written for pitch 1.0 at the call site. The exception is a sound passed to an
explosion, which Minecraft plays near 0.7 pitch; pre-shift it with `repitch`.

Keep sparse high clicks, such as sparks, inside the loud part of a sound. Once
the body has faded they are heard as stray ticks on the tail.

## Cinematic sound

A cutscene with its own audio is mixed as one piece, against a recording of the
scene, and the game plays that mix. Its client plays each cue on the scene's
clock at the listener (`relative`, no attenuation) rather than from a place in
the world, so distance cannot unbalance it; reverb, echo and the room are in the
files. Cues are at most volume 1, because Minecraft clamps louder ones: a quiet
file is made louder in its recipe, not at the call. Long beds are listed with
`"stream": true` in `sounds.json`. Skipping fades the cues out.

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
