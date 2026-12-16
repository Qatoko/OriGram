# Icon pack generation

## Bundled packs

Ordinary APKs include the reviewed common batch for Tabler 3.58.0 and Solar Linear. The Android drawable names in `bundled-map.txt` refer to the same actions in each pack. The generator keeps stock vector dimensions, density variants and bitmap dimensions. It skips a drawable for the whole batch when any replacement would discard resource behavior or require a different aspect ratio. Unmapped drawables use the base artwork, including the preserved originals in Native and Solar and the previous Tabler artwork in Tabler.

To regenerate, write to an empty staging directory, review the reported omissions, then replace the checked-in generated tree at `TMessagesProj/src/main/origramIconPacks/res` with that result.

```sh
python3 Tools/icon-packs/generate_bundled_packs.py --tabler /path/to/tabler-icons-3.58.0.zip --solar /path/to/Solar-Icon-Set-files.zip --res TMessagesProj/src/main/res --out /tmp/origram-bundled-packs
```

Licenses are shipped in `TMessagesProj/src/main/assets/origram/licenses`. The app uses the checked-in resources directly. The broader generators below remain useful when evaluating future batches.

## Tabler candidate batch

Tabler 3.58.0 (MIT). Requires Python 3.9+, Pillow, CairoSVG and the OS Cairo library.
Keep the upstream ZIP outside the repository. No network access is needed during generation.

From the root of OriGram:
    
    python3 -m pip install Pillow CairoSVG
    python3 Tools/icon-packs/generate_icon_pack.py --archive /path/to/tabler-icons-3.58.0.zip --res TMessagesProj/src/main/res --out /tmp/origram-tabler

Use --validate-only to check without writing outputs. The generator produces a separate res tree, icon-map.json (stable source resource ID to pack resource), skipped.json and upstream LICENSE-Tabler.txt. It preserves drawable density qualifiers and intrinsic bitmap/vector sizes, skips non-square and unsupported resources for manual review, and never modifies the input tree.

The standalone Tabler manifest is the starting point for the combined audit. The coverage review also uses the [exteraGram Solar map](https://github.com/exteraSquad/exteraGram/blob/b4d852f48f2734a0bee1a74a0939be621612262a/TMessagesProj/src/main/java/com/exteragram/messenger/icons/BaseIconPacks.kt) and [exteraless Solar map](https://github.com/exteraless/exteraless/blob/13ffa838d1cc8ac34a297913e44b6fd6c8cb8516/TMessagesProj/src/main/java/app/exteraless/icons/BaseIconPacks.java). Their resource names help identify candidates. Check the original OriGram drawable and its callers before assigning an SVG.

Generation also writes res/values/origram_generated_tabler_map.xml, a typed array of stable source drawable names and replacement drawable IDs. The generated resource prefix is origram_generated_tabler_ to avoid collisions with previous hand-authored icons. When a preserved origram_pack_native_ resource exists, its dimensions are used as the source geometry.

An opt-in Gradle integration is available. Provide the archive already downloaded to your machine:

    ./gradlew :TMessagesProj:generateOriGramTablerResources -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip
    ./gradlew :TMessagesProj_AppStandalone:assembleAfatDebug -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip

Use -PorigramIconPython=/path/to/python if necessary. Without the archive property, ordinary builds use the checked-in extension. Generated resources are staged under TMessagesProj/build/generated/origramIconPacks/tabler and included in the main resource source set when enabled. The archive is not added to the APK or repository.

The optional extended maps are additive: reviewed bundled replacements are preserved. Both Tabler and Solar are loaded by the application. Native is the default selection. Native mode restores the 124 saved originals and otherwise falls back to the requested drawable. Source names are strings, not references, so aliased resource IDs remain distinct.

ApplicationLoader and BasePermissionsActivity wrap resource access for direct Drawable loading and raw streams (including BitmapFactory.decodeResource). Cached drawables, XML/framework internals, and contexts not using these wrappers may require further migration. The personalization screen offers Native, Tabler and Solar. Selection is persisted immediately and applies after a full process restart to avoid mixing newly loaded and cached artwork. Review skipped.json and real-device rendering before activating additional candidates.


## Solar

The supplied Solar archive contains six styles. The reference manifest contains 486 mappings using official Solar SVG paths, adapted from the pinned exteraless reference. Its 55 custom derivatives are excluded; they need equivalent native Solar artwork or an explicitly designed replacement. Solar artwork is CC BY 4.0 by 480 Design. Attribution is included in app assets and docs.

    python3 Tools/icon-packs/generate_solar_pack.py --archive /path/to/Solar-Icon-Set-files.zip --res TMessagesProj/src/main/res --out /tmp/origram-solar
    ./gradlew :TMessagesProj:generateOriGramSolarResources -PorigramSolarArchive=/path/to/Solar-Icon-Set-files.zip

The candidate generator supports Linear, Outline, Broken, Bold, Line Duotone and Bold Duotone. Reference Bold glyphs remain filled (Bold Duotone for duotone selections). Path-only SVGs can become vectors; complex SVGs are rasterized to preserve rendering and opacity. Original density, dimensions and source resources are preserved. Missing paths, absent resources and unsupported qualified layouts are reported in report.json. The runtime Solar selection uses the reviewed bundled batch plus the extended map. Filled candidates retain their filled style.

## Extended coverage (Tabler and Solar)

The shared baseline contains 321 IDs per pack. The larger candidate tables are evaluated independently by generate_extended_packs.py, including the additional settings and weather equivalents in extended-map.txt. A missing SVG, unsupported native geometry or incompatible XML is recorded in `report.json`, and the existing drawable stays active. In `extended-map.txt`, a dash leaves that pack's mapping as it was, and a field starting with `!` records the reason for retaining native artwork. The renderer preserves resource qualifiers, dimensions, tint and mirroring. For rectangular bitmaps it fits the artwork proportionally within the original visible bounds, preserving its position on the original canvas at every supplied density.

For a development build, pass either or both existing archive properties:

    ./gradlew :TMessagesProj_AppStandalone:assembleAfatDebug -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip -PorigramSolarArchive=/path/to/Solar-Icon-Set-files.zip

Review the Gradle generation reports under `TMessagesProj/build/generated/origramIconPacks`. Ordinary builds ship the checked-in extensions in `TMessagesProj/src/main/origramIconPacksExtended/<pack>/res`. Update both with the sync command below.

    python3 Tools/icon-packs/generate_extended_packs.py --pack tabler --archive /path/to/tabler-icons-3.58.0.zip --out /tmp/ori-tabler
    python3 Tools/icon-packs/generate_extended_packs.py --pack solar --archive /path/to/Solar-Icon-Set-files.zip --out /tmp/ori-solar

No custom derivatives or specialized animated assets are substituted simply to increase coverage.

### Generate and validate both packs in one command

Install Pillow and CairoSVG in the Python environment, then run:

    python3 Tools/icon-packs/sync_extended_packs.py --tabler /path/to/tabler-icons-3.58.0.zip --solar /path/to/Solar-Icon-Set-files.zip --apply

Omit `--apply` to audit without writing tracked resources. The command writes a JSON report to stdout and validates both staged trees before installing either. Existing reviewed extensions are preserved, including when using the optional Gradle archive properties. The report distinguishes already shipped IDs, additions and skips. Camera overlays with multiple colors or baked shadows, named vectors and compound indicators remain native. Before committing, run the generator tests and the normal pre-commit build.

    python3 -m unittest discover -s Tools/icon-packs

## OriGram interface coverage guard

Run `python3 Tools/icon-packs/audit_own_icons.py --strict` without any upstream ZIPs.
The report counts unique shipped map IDs and the subset of file-backed interface drawables
with the prefixes `ori_native_`, `ori_trial_`, `origram_control_`, and `origram_menu_`.
Launcher artwork, splash branding and other resource families are outside this first audit.
`own-icon-pending.json` tracks existing omissions, not intentional exceptions.
The unittest suite rejects a new omission in either pack and rejects stale pending entries.
When adding a new interface icon, add both shipped mappings in the same change; remove
completed IDs from the pending list. Keep the original dimensions, state behavior and tint.
The Solar roundness, text-size and close variants are original OriGram artwork, preserved
by the extension seed mechanism. All other additions use the upstream icons identified in
`extended-map.txt`.
This audit checks the resource maps, not every Android call site; visual verification remains required.

The first interface resource inventory is now complete in both shipped packs. The pending
lists are empty. Weather and decoration controls without sufficiently precise upstream
analogs use original OriGram artwork in each pack's line style. The coverage guard also
checks that each mapped own icon has a real drawable file in the corresponding shipped
resource trees, rather than counting a dangling mapping as covered.

## Telegram controls — second batch

The reviewed 24dp controls include group settings, poll options, media tabs and profile
buttons. Filled poll controls preserve their filled glyph semantics; the shared plus-in-circle
artwork is used for both album and poll addition. Other original pack-style vectors are
seeded in the extension. Source resources in this batch have no density or theme-qualified
variants. Specialized stateful assets remain outside this batch.

## Telegram player states and filled controls

Repeat-off and shuffle-off are exact copies of their active pack vector geometry with
root alpha 0.4; both preserve the native 28dp size. The profile action named mute displays
a normal bell, while unmute displays a muted bell, matching the original resource semantics.
The existing Tabler profile mappings were corrected, and Solar now includes explicit muted
bell glyphs. Bot approval, rejection, suggestion and reactions use official filled artwork;
captions, dictation and group calls use dedicated pack-style glyphs. The dictation icon retains
the speech waveform rather than replacing it with a voice-message microphone.

## Cross-pack coverage inventory

Run `python3 Tools/icon-packs/audit_pack_inventory.py` to enumerate file-backed drawable
IDs across density and other qualified directories, compare shipped mappings, and report
mapped sources or target files that are missing. Unclassified resources are reported as
candidates, not required icons; the raw inventory includes illustrations, backgrounds and
other non-icon assets. Known native exceptions are explicit and carry a reason. Do not
interpret the raw drawable counts as interface coverage percentages. The report also
lists Tabler-only and Solar-only mappings, so the two alternate packs can be compared
without counting a shared target multiple times as separate artwork.

This batch adds filled color selectors (24/28dp), new topic, message requests, a Solar
quote, SD badge and call-plus. The Tabler filled call-plus is distinct from its outline
menu action. The SD badge uses the same Solar silhouette and D glyph as HD.

## Raster control review

Native mdpi WebP headers establish intrinsic size and xxhdpi images establish the glyph
semantics before replacing a bitmap. Commands (slash), bot keyboard (four cells), bot
addition (plus in a circle), ordinary and filled robots, channel actions, PSA (question
mark), message requests and location alerts are distinct. The corresponding previously
reviewed Tabler mappings were corrected where necessary. Group creation preserves the
30x24dp aspect ratio, bot input and the GIF tab preserve 28dp, ordinary controls use 24dp.
Only glyphs with matching meaning and intrinsic dimensions share a replacement.

## Cross-pack parity checkpoint

Both alternate packs now map the same 667 source IDs. This is parity of
existing mapped IDs, not complete Telegram interface coverage. Raster dimensions and
native alias artwork were reviewed. Forward-on/off retain check/slash distinctions;
quote actions, cookie clearing, invitation, story removal and tone download preserve
their original semantic markers. The large chat-add, fingerprint and small quote retain
their respective 72dp, 40dp and 16dp intrinsic sizes. Further work must classify currently
unmapped resources and audit direct resource loading.

## Native alias audit

The inventory now includes drawable aliases from all values configurations and separates
pack implementation artwork (origram_pack_native_* and origram_pack_tabler_*) from
interface source IDs. A mapped alias is not an unknown source merely because it has no
same-name drawable file. Fifteen reviewed native aliases were mapped in both packs:
sidebar placement, camera-off, add smile, compose topic (24/30dp), link position,
poll order, date/number/value sorting and download-off. Native semantic markers, including
the currency symbol and ascending arrow for value sorting, are retained.

All 75 stable drawable aliases in origram_icon_pack.xml now have corresponding
Tabler and Solar mappings. The last 25 include editor, stories, gift and paid-feature
controls. Their preserved native artwork was reviewed before authoring replacements;
verification code, bidding refunds, gift wear/takeoff (crown), percentage effect and
carryover retain distinct semantic markers. The carryover asset is 30x24dp and the
bidder parachute is 24x24.333334dp. The native source map and brand assets are unchanged.

## Live filled gift controls

StarGiftSheet.java explicitly uses filled_card_add/remove, filled_crown_on/off,
filled_gift_sell_on/off and filled_gift_send. ChatActivity.java uses filled_paid_suggest_24
for post suggestions. All eight 24dp resources now have replacements in both packs;
paired actions remain distinct and filled silhouettes are retained. The generic resource
inventory is not yet a full call-site audit: direct setImageResource and custom drawable
loading still require runtime-path review. No conclusion of full visual coverage is made.

## Craft and rating controls

StarGiftSheet.java uses outline_craft and filled_forge; ProfileActivity.java uses filled_rating_crown. Both packs now provide 24dp counterparts preserving the hammer/anvil and three crown finials, with filled/outline distinctions. The density-qualified trees contain no variants of these three IDs. Currency branding remains native. The alternate maps have 718 source IDs each; Android rendering still needs verification.

## Auction and group call controls

ChatMessageCell.java uses filled_gift_sell_24 as a colored inline span; GroupCallActivity.java uses filled_calls_bluetooth_s and filled_voice_comment_32. Both alternate packs retain the auction gavel and base, Bluetooth signal marks, and filled comment bubble with two cutout text lines. Intrinsic sizes are 24, 24 and 32dp respectively; no qualified source variants were found. The maps have 721 unique IDs per pack. Android rendering and runtime interception of these call sites remain to be verified.

## Profile music, suggestion avatar and live photo

AudioPlayerAlert.java uses filled_track_add (music note plus profile silhouette); Theme.java loads filled_suggest_chat_avatar (bubble with bulb) and media_live_on. The 29x24dp media_live_off counterpart retains the layered frame, 0.3/0.5 alpha and a distinct crossed-out play marker; a direct caller of the off resource has not been confirmed. The profile and avatar vectors retain 24dp and 40dp intrinsic dimensions. No density-qualified variants were found. Existing brand exceptions for Premium, Stars and Wallet remain unchanged. Both maps contain 725 unique source IDs; Android rendering and runtime interception remain unverified.

## Paid messages, earnings and story controls

SettingsActivity.java uses filled_gram_earnings, an ordinary chart rather than a currency logo. The 24dp chart is mapped in both packs. The paid message and broadcast candidates retain the original dollar and Stars cutouts in new pack-style bubbles (24/28dp); the story-add pair retains the segmented ring and filled/outline plus distinctions (24/72dp). These four candidates are source-artwork reviewed, not confirmed live call sites. No qualified source variants were found. The two Gram currency logo IDs remain native and are recorded as exceptions in the inventory and its test fixture. Both packs have 730 unique source mappings. Runtime interception, Android rendering and Python tests remain unverified.

## Remaining primary XML icon candidates

The ten remaining candidates in the unqualified drawable directory with filled_, outline_, settings_, tabs_ or media_ prefixes now have paired replacements: birthday cake (72dp), chat list (42dp), gift transfer, incognito, stream crown and its expanded outline variant, OK hand, age verification (42dp), group video (28dp), and community removal. The crown outline is a filled silhouette with an additional 4/72 of the original viewport in stroke width, not an empty outline. Gift transfer preserves its faceted gem and arrow badge, group video its two person silhouettes, and the incognito and OK hand assets preserve the expressive glyphs. No qualified source variants were found. This is classification of the specified XML subset only; the two maps have 740 IDs each and are not proof of complete runtime coverage. Most direct call sites, compilation and visual review remain unverified.

## News interface family

All sixteen news_* file-backed resources now have paired replacements, preserving native sizes (12/16/18/20/24dp), original white/black/dark source colors, compact/expanded directions and distinct added/removed and muted/unmuted states. No qualified source variants were found. The strict own-icon audit now includes news_ alongside the four earlier prefixes, increasing its scope from 39 to 55 IDs with complete static mappings. The two alternate maps contain 756 IDs each. This is not a full call-site audit; Android rendering and Python tests still need confirmation.

## Article editor and formatting, first batch

Both alternate packs now cover all eight formatting_* candidates and eight iv_* candidates (undo/redo and six horizontal/vertical alignment operations). Native 24dp size is retained; marked text retains the 0.1-alpha background and spoiler formatting retains the partial A with a fading dot pattern. Alignment guides and paired undo/redo directions remain distinct. No qualified source variants were found. The two maps contain 772 unique IDs each. Of the 59 previously identified iv_* candidates, 51 remain. Runtime loading and rendering have not been verified.

## Article editor text and math blocks

Eighteen additional iv_* resources now have paired replacements: the shared H and H1–H6 heading family, Aa/T text variants, quote/pullquote, code, fx and boxed sigma, subscript/superscript, footer and divider. The original 23.33×17.33dp formula viewport is retained separately from the other 24dp icons; no qualified source variants were found. Both packs have 790 unique mappings. In the unqualified iv_* XML subset, 26 of 59 IDs are mapped and 33 remain. Source artwork and dimensions were reviewed; runtime call sites, compilation and visual review remain unverified.

## Article editor media, list and interactive blocks

Twenty-one additional iv_* resources now have paired replacements, covering audio/preview, button, checkbox states, details, fullscreen, lists and indentation, location, media, collage, slideshow, add/delete/dots, prompt and todo. Native intrinsic sizes (24dp, 17.3dp, 17.33dp) are preserved, including filled preview and checkbox cutouts. The source glyphs and direction of paired operations were reviewed, and no qualified source variants were found. Both packs have 811 unique mappings; 47 of 59 unqualified iv_* XML resources are mapped and the remaining twelve are table operations. Runtime call sites, compilation and visual review remain unverified.

## Article editor table operations

The final twelve iv_* candidates have paired replacements: the table and its 17.33dp preview, add/remove, highlight/clear, four directional insertion operations, and merge/unmerge. Other controls retain 24dp; arrow directions, the add badge, and the interrupted highlight-off geometry are preserved. No qualified source variants were found. Both packs have 823 unique source IDs. All 59 unqualified iv_* XML and nine formatting_* XML resources (including the previously mapped formatting_quote) have mappings. This is static resource coverage, not verified runtime interception or visual parity; Android compilation and rendering remain unverified.

## Miniature controls, part one

Fourteen unqualified mini_* XML resources now have original paired replacements, retaining their 16dp intrinsic size: attachment, incoming/outgoing/join call, casting, four checklist states, collage and four inline actions. Filled cutouts and outline states remain distinct. Both packs have 837 unique source mappings; 14 of 34 miniature XML resources are mapped. Density-specific WebP miniature resources are a separate audit, with mini_quote already mapped. No qualified variant of these fourteen source IDs was found in the repository tree. Android compilation and runtime appearance remain unverified.

## Miniature controls, part two

Fifteen further mini_* XML resources have paired replacements: hidden states, timed gift lock, gift sorting, mention, replace, poll, dice, statistics, top-up and user. Native 10/14/16/18/48dp sizes are preserved, including the misleadingly named 48dp mini_replace_16. Five Gram currency marks remain native to preserve their brand silhouette, colors and translucent gradient; each is explicitly recorded in the inventory exceptions. Both packs have 852 unique mappings. All 34 miniature XML IDs are classified (29 mapped, five retained native); density-specific WebP resources remain a separate audit. Compilation and runtime appearance remain unverified.

## Raster miniature controls, part one

Four bitmap source IDs now have original Tabler and Solar counterparts: external link, outlined story forwarding, filled forwarding and story repost. Native WebP headers confirm 16/24/32/48px in mdpi/hdpi/xhdpi/xxhdpi; 32 density-qualified white-alpha PNGs retain these dimensions and distinguish outlined and filled actions. PNG rather than vector preserves compatibility with bitmap loading. Both packs have 856 unique mapped IDs; five of the 20 bitmap miniature IDs are mapped, including the earlier mini_quote. Compilation and actual runtime interception remain unverified.

## Raster miniature boost controls

All five mini_boost_* bitmap IDs now have original Tabler and Solar counterparts: the small badge, button, profile badge, double profile badge and remove action. The native filled lightning silhouettes, relative size differences, double-bolt marker and separated diagonal cancellation stroke are retained. Native WebP headers confirm 16/24/32/48px in mdpi/hdpi/xhdpi/xxhdpi, with 40 matching white-alpha PNGs. Both packs have 861 unique mapped IDs; ten of 20 bitmap miniature IDs are mapped. Compilation and actual runtime interception remain unverified.

## Raster miniature controls, final batch

The final ten mini_* bitmap IDs now have original Tabler and Solar counterparts: gift, giveaway trophy, filled like, more dots, reply user, outlined statistics heart and share arrow, lock, view-once circular arrow, and views likes. Native WebP headers confirm 16/24/32/48px across mdpi/hdpi/xhdpi/xxhdpi; 80 corresponding PNGs preserve white-alpha artwork and filled/outlined semantics. Both packs have 871 unique mapped IDs. All 20 raster miniature IDs have mappings and all 34 unqualified miniature XML IDs are classified (29 mapped and five Gram brand exceptions). This is static resource coverage only; compilation and runtime interception remain unverified.

## Photo editor controls

Eight additional photo_* vector IDs have paired replacements: diagonal drawing arrow, circle and rounded rectangle outline/filled pairs, vertical expansion, filled star and zoom-out. Native 16/24dp sizes and inward/outward arrow directions are retained. The filled star uses the already shipped outline star geometry for each pack. The translucent photo_placeholder_in layer-list and density-specific photo_tooltip2 pointer are structural backgrounds, not action icons, and are explicitly retained native. All 14 file-backed photo_* IDs are classified (12 mapped and two native exceptions). Both packs have 879 unique mappings. Compilation and runtime appearance remain unverified.

## Call vector controls

Five remaining ordinary call vectors now have paired replacements: the filled 24dp handset and four 20dp dialog media call states (incoming/outgoing audio and video). Filled silhouettes, incoming/outgoing arrow direction and negative-space arrows in video camera bodies remain distinct. Six notification composite/background resources are explicitly retained native: branded notification composite, rounded background, LTR/RTL dividers, and green/red tinted bitmap answer/decline wrappers. Their referenced raster icons and other remaining call bitmaps require separate review. Both packs have 884 unique mapped IDs. Compilation and actual runtime interception remain unverified.

## Raster call controls, part one

Five bitmap source IDs now have original Tabler and Solar counterparts: incoming/outgoing call arrows at 14dp (14/21/28/42px), Bluetooth audio, earpiece and speaker at 24dp (24/36/48/72px). All four native density variants were inspected by WebP headers and replaced with corresponding white-alpha PNGs; direction, handset and audio waves remain distinct. Both packs have 889 unique mapped IDs. Minimize and its shadow, system notification answer/end bitmaps and the PIP nine-patch shadow remain for separate review. Compilation and actual runtime interception remain unverified.

## Raster call controls, final batch

The regular minimize arrow pair and its dark-edged counterpart now have matching original Tabler and Solar artwork at 24dp (24/36/48/72px; 16 PNGs). The arrows remain separated and point inward; the shadow counterpart preserves dark edging for use over video. VoIPFragment loads the shadow via setImageResource, which still needs runtime interception verification. The system notification answer/end bitmaps ic_call and ic_call_end_white_24dp retain native artwork because of the tinted notification wrappers and Notification.Builder resource IDs. VoIPPiPView directly loads calls_pip_outershadow, a stretchable nine-patch, which remains native. These three resources are explicit inventory exceptions. Both packs have 891 unique mapped IDs; all ten remaining call bitmap candidates are classified (seven mapped, three native). Android compilation and runtime appearance remain unverified.

## Full static inventory checkpoint (0.2.162)

The repository tree and drawable aliases across all 36 values XML files were reviewed. Of 1,812 unique file-backed drawable IDs, 193 are pack implementation artwork; 75 drawable aliases yield 1,694 source inventory IDs. Each alternate pack maps 891 valid source IDs, 23 explicit native exceptions are retained, and 780 source IDs remain unclassified. Source key sets match; no missing target, unknown source or mapped native exception was found. The complete grouped queue is recorded in `inventory-snapshot.json` (baseline 0.2.161; this audit adds no artwork). The inventory script distinguishes valid mappings, native-only exceptions, unclassified resources, and unresolved IDs including broken mappings or mapped native exceptions; prefix counts assist prioritization. Raw drawable classification (914/1694) is not interface coverage: unresolved IDs include backgrounds, illustrations, animations, brands and actual controls. Next inspect ordinary controls by family, then review resource interception paths. Android compilation and runtime appearance remain unverified.

## Message-prefix photo editing controls (0.2.163)

Five remaining msg_* source IDs now have original Tabler and Solar counterparts: linear blur, blur off, radial blur, photo-editor back and crop correction. Native bitmap headers confirm 24/36/48/72px across mdpi/hdpi/xhdpi/xxhdpi. Forty corresponding white-alpha PNGs retain these sizes, the blur dot patterns and directional back arrow. Both packs have 896 unique mapped IDs; relative to the 0.2.162 inventory checkpoint, 145 msg_* and 775 total IDs remain unclassified. The historical inventory snapshot remains unchanged. The related seven photo text resources are the next batch. Compilation and actual runtime interception remain unverified.

## Message-prefix photo text controls (0.2.164)

Seven related photo-text bitmap IDs have original Tabler and Solar counterparts: add text, three framed/background states, regular text, outline text and confirmation. All native density headers confirm 24/36/48/72px; 56 PNGs preserve sizes, transparent cutouts and the dark edge of the add-text control. Both packs have 903 unique mappings. Relative to the 0.2.162 inventory checkpoint, 12 of 150 remaining msg_* IDs are mapped, leaving 138 msg_* and 768 unclassified IDs overall. Compilation and runtime appearance remain unverified.

## Message-prefix auto-delete timers (0.2.165)

Eight remaining auto-delete bitmap source IDs now have original Tabler and Solar counterparts: the four fixed duration labels (1D, 2D, 1W, 1M), badge ring, mini dial, empty mini dial and filled mini timer. All 32 native bitmap headers were inspected; 64 density-specific PNG replacements retain the exact 24/22/21/12dp source sizes (including 32px at hdpi for the 21dp icons). The segmented rings, empty centers and negative-space timer hand remain distinct. The existing generic msg_autodelete mapping is unchanged. Both packs have 911 mappings; relative to checkpoint 0.2.162, 20 of 150 remaining msg_* IDs are mapped, leaving 130 msg_* and 760 unclassified IDs overall. Compilation and actual runtime interception remain unverified.

## Message-prefix story privacy controls (0.2.166)

Five remaining story stealth and visibility bitmap IDs have original Tabler and Solar counterparts: forward 25-minute and backward 5-minute timers, locked stealth, story stealth and own-story hiding with a segmented ring. Native headers confirm 24/36/48/72px in all four density variants; 40 PNGs preserve these sizes, opposite timer arrow directions and distinct crossed-eye silhouettes. Both packs have 916 unique mappings. Relative to checkpoint 0.2.162, 25 of 150 remaining msg_* IDs are mapped, leaving 125 msg_* and 755 unclassified IDs overall. Compilation and actual runtime interception remain unverified.
