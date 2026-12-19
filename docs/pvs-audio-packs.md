# PvS external audio packs

- Effects and ambience v2: https://t.me/OriGram_Resource_Manager/13
  - SHA-256 `b844dc7d86b4d946b7aed5e4469c26f40387527c48373cacc75af7ca7454dfc2`
- Music v1: https://t.me/OriGram_Resource_Manager/15
  - SHA-256 `43e2f4e569993ffc991a2bc9c4b8e77f2b42940fb81ca5e7c96e15dd8286fa57`

The app verifies and installs both packs independently. SoundPool reads the selected installed OGG variants directly from the app-private pack. Only fallback WAV files are generated in the temporary bank, so the first offline launch can still play original synthesized effects. Music and computer ambience require their respective installed packs.

As of 0.2.504, the 85 legacy OGG assets are removed from the current source tree and APK inputs. Their historical source attribution, licenses and mapping are retained under [pvs-legacy-sfx](pvs-legacy-sfx/). No history rewrite is performed. Telegram's own audio resources are unaffected.

Device playback, Android compilation and final subjective audio balance still need verification.
