# CvS music bank (optional local assets)

No audio files are bundled yet. Use the exact recordings listed in credits.txt, with these names:
- battle.ogg — Bizet Habanera, Kevin MacLeod, Commons original (4,904,858 bytes, SHA-1 85fd7701fcc5a2577730a8f9d5420941236776b2).
- menu.mp3 — Tchaikovsky Dance of the Sugar Plum Fairy, Kevin MacLeod, ISRC USUAN1100625, author's original download.
- finale.mp3 — Grieg Hall of the Mountain King, Kevin MacLeod, Commons original, reserved for later campaign.

Download from the sources in credits.txt; rename only, preserve attribution. Verify bytes and update credits/manifest for any processing. The March from the Nutcracker still needs a specifically verified recording; do not copy the candidate from a stock service into Git. No other music is implicitly authorized by this README.

CvsMusic supports menu, battle, battle_alt, boss, night, fog, water, shop, finale (.ogg or .mp3, Android uncompressed asset FD). Missing ordinary track = silence; missing boss or alternate retains current battle track. Only menu, battle and optional boss currently selected by the prototype. Final track remains reserved for campaign. No network or dependency on audio availability. Credits accessible from game audio settings. Device decoding and transition tests pending.
