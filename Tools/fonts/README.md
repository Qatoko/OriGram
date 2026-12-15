# System font draft

Based on master 84d40c000 (0.2.42). The opt-in setting is applied at process start; regular Android text already uses the platform defaults. Only known bundled Roboto asset calls through AndroidUtilities are substituted. Merriweather, variable monospace and specialist numerical/logo assets are unchanged. Inspired by Exteragram FontUtils and Exteraless TypefaceHelper, implemented with a small explicit mapping and the existing cache. No OEM-specific font file probing.

    javac -d /tmp/ori-fonts TMessagesProj/src/main/java/org/telegram/messenger/OriGramFontPolicy.java Tools/fonts/OriGramFontPolicyTest.java
    java -cp /tmp/ori-fonts OriGramFontPolicyTest

Device checks: toggle on/off and restart; test Cyrillic, Arabic RTL, Hebrew, CJK, bold/italic combinations, monospace code alignment, quotes, numbered values, emoji with and without local emoji font, layout widths, chat scrolling and font scaling. Check that emphasis is visually distinct on OEM fonts (Typeface identity checks are not a guarantee of differing glyphs). Explicit XML or direct font loads bypassing AndroidUtilities remain unchanged. Run the required Android pre-commit build before any release/version bump.
