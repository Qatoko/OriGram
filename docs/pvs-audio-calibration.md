# PvS mix calibration · 0.2.510

- 108 unique curated OGG paths matched to the local authenticated effects ZIP by unique FNV-1a path hash (no hash collisions among its OGG entries), all within the 256 KiB admission cap.
- Offline decoded float PCM: RMS and peak measured over all channels, including values above full scale after Vorbis decoding. Per-file gain rounded downward to 0.001, limited to 1, 0.115/RMS and 0.64/peak. No boosting quiet recordings. Maximum source peak observed: 1.137.
- Kenney impact families and mechanical entrance candidates measured separately. Conservative group-level gain, not per-file loudness normalization.
- Original synthesized voices peak ceiling 0.64; effects bus 0.82. Existing user sliders and music/ambience buses unchanged.
- Density adaptation and priority selection protect wallet credits and major events. Missing strength-specific recordings fall back to original synthesized PCM rather than a different strength tier.
- These are engineering estimates, not LUFS matching or a guarantee against summed-stream clipping. Android device playback and listening tests are still required.
