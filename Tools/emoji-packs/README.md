# Local emoji font draft (OriGram 0.2.42)

Independent additive patch; apply after `origram-icon-editor-draft.patch` if using both. No version bump until the normal Android pre-commit build passes.

Reference design: Exteraless EmojiHelper renders local color fonts into the existing emoji bitmap cache; OriGram keeps its EPK3 loader and uses Android 12 shaping to verify glyph provenance before drawing. No upstream code copied.

Run the structure tests with JDK 21:

    javac -d /tmp/ori-emoji-test TMessagesProj/src/main/java/org/telegram/messenger/OriGramEmojiFontFile.java Tools/emoji-packs/OriGramEmojiFontFileTest.java
    java -cp /tmp/ori-emoji-test OriGramEmojiFontFileTest

Tests are synthetic SFNT directory checks, not Android rendering tests. Test on-device with real CBDT/CBLC and COLR/CPAL fonts, family sequences, flags, skin tones, keycaps, missing glyphs, rejected fonts, restart, cancellation and reset. Verify source identifiers and actual color rendering on Infinix. Confirm no additional bitmap cache, and compare cold emoji rendering/scroll jank with stock. Only single-glyph shaped sequences are accepted; multi-glyph sequences retain Telegram artwork. Animated/custom Telegram emoji are not changed.
