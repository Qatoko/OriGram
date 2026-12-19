# CvS music bank

Three recordings of public-domain classical compositions performed/arranged by Kevin MacLeod. The supplied optimized Ogg Vorbis editions were uploaded by the author in commit 6a7d5d35468a579e3cc38d65cc110f94d003f301.

| Asset | Bytes | Recording | License |
|---|---:|---|---|
| battle.ogg | 2476809 | Bizet Habanera, Kevin MacLeod | CC BY 3.0 |
| menu.ogg | 1276221 | Tchaikovsky Dance of the Sugar Plum Fairy, Kevin MacLeod (USUAN1100625) | CC BY 4.0 |
| finale.ogg | 1740076 | Grieg Hall of the Mountain King, Kevin MacLeod (USUAN1200072) | CC BY 3.0 |

Total: 5493106 bytes, down from 15828172 (65.3% smaller). FFmpeg/libvorbis, target 96 kb/s VBR, 44.1 kHz stereo. Source and encoded Git blob IDs and sizes checked against manifest.json; all three match. The source recording URLs, licenses, and lossy re-encoding notices are in credits.txt. Originals remain in Git history, but the redundant MP3 files are removed from the current tree. No further encoding or changes to the musical content in this commit.

The prototype uses menu and battle. Finale is reserved for the future final level; missing boss track keeps battle music. Other recordings remain pending. Android build, playback, looping and subjective sound quality still need device verification.

## Packaging (0.2.450)
The three unchanged Ogg blobs now live in `TMessagesProj/src/main/res/raw/pvs_music_{menu,battle,finale}.ogg`. The manifest's `file` values remain logical track names; `resource_path` locates the actual resources. Credits remain in assets. Required raw IDs are referenced directly from CvsMusic, and the uploader compares all three entries in the final APK with the source files before publication. No re-encoding or duplicated recordings.
