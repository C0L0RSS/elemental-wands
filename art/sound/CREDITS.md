# Recording credits

The field recordings, foley, instrumental performances and room responses in
this directory come from contributors to [Freesound](https://freesound.org/).
Each source was offered under the [Creative Commons CC0 1.0 dedication](https://creativecommons.org/publicdomain/zero/1.0/).
Thank you to the recordists and performers who shared them.

| Material | Recordists and cuts |
| --- | --- |
| Wand controls, Fractured Beam and Space | [beyond](beyond/sources.json) |
| Church, Hollow Crypt, undead and Necromancer | [catacombs](catacombs/sources.json) |
| Nature, bark, ash and blooms | [grove](grove/sources.json) |
| Fire, the Burned Throne Hall and Pyre King | [hearth](hearth/sources.json) |
| Ink, the End and First Wizard | [midnight](midnight/sources.json) |
| Stone, masonry, metal and Fractured Guardian | [quarry](quarry/sources.json) |
| Forest and church impulse responses by Nox_Sound | [rooms](rooms/sources.json) |
| Wind, the Storm Summit and Storm Roc | [summit](summit/sources.json) |

In each `sources.json`, `recordings` maps a Freesound ID to its contributor,
title and original page. Each `excerpts` entry gives the local FLAC stem and
`[recording ID, start in seconds, end in seconds]`. Times refer to Freesound's
high-quality MP3 preview. Cuts at the end of a file stop at its last available
sample. The cuts are folded to mono, resampled to 44.1 kHz where needed,
DC-corrected, faded at the edges and peak-normalized. They are stored as
16-bit FLAC so subsequent edits do not introduce another lossy generation.

The [sound recipes](../../tools/sound/) edit, layer and spatialize these cuts.
The game ships the rendered Vorbis effects. See the [sound reference](../../docs/reference/sound.md)
for the rendering commands and how to trace a cue back to its recordings.
