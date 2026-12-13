# Icon pack generation

## Bundled packs

Ordinary APKs include the reviewed common batch for Lucide 0.456.0, Tabler 3.58.0 and Solar Linear. The Android drawable names in `bundled-map.txt` refer to the same actions in each pack. The generator keeps stock vector dimensions, density variants and bitmap dimensions. It skips a drawable for the whole batch when any replacement would discard resource behavior or require a different aspect ratio. Unmapped drawables use the base artwork, including the preserved originals in Native, Lucide and Solar and the previous Tabler artwork in Tabler.

To regenerate, write to an empty staging directory, review the reported omissions, then replace the checked-in generated tree at `TMessagesProj/src/main/origramIconPacks/res` with that result.

```sh
python3 Tools/icon-packs/generate_bundled_packs.py --lucide /path/to/lucide-0.456.0.zip --tabler /path/to/tabler-icons-3.58.0.zip --solar /path/to/Solar-Icon-Set-files.zip --res TMessagesProj/src/main/res --out /tmp/origram-bundled-packs
```

Licenses are shipped in `TMessagesProj/src/main/assets/origram/licenses`. The app uses the checked-in resources directly. The broader generators below remain useful when evaluating future batches.

## Tabler candidate batch

Tabler 3.58.0 (MIT). Requires Python 3.9+, Pillow, CairoSVG and the OS Cairo library.
Keep the upstream ZIP outside the repository. No network access is needed during generation.

From the root of OriGram:
    
    python3 -m pip install Pillow CairoSVG
    python3 Tools/icon-packs/generate_icon_pack.py --archive /path/to/tabler-icons-3.58.0.zip --res TMessagesProj/src/main/res --out /tmp/origram-tabler

Use --validate-only to check without writing outputs. The generator produces a separate res tree, icon-map.json (stable source resource ID to pack resource), skipped.json and upstream LICENSE-Tabler.txt. It preserves drawable density qualifiers and intrinsic bitmap/vector sizes, skips non-square and unsupported resources for manual review, and never modifies the input tree.

The table has 537 candidate resource mappings (234 distinct SVG sources). The new batch's SVG names and VectorDrawable conversion were validated against the uploaded 3.58.0 archive. 523 of 541 reference resource names have a candidate; remaining names are listed in review-remaining.txt. Keep those original resources unchanged until a semantically equivalent replacement is ready. Visual semantics, particularly filled and context-specific icons, still require review. The exteraless Solar mapping resource names are a coverage checklist, not a direct Tabler mapping or a count of icons present in OriGram. Source: https://github.com/exteraless/exteraless/blob/main/TMessagesProj/src/main/java/app/exteraless/icons/BaseIconPacks.java

Generation also writes res/values/origram_generated_tabler_map.xml, a typed array of stable source drawable names and replacement drawable IDs. The generated resource prefix is origram_generated_tabler_ to avoid collisions with previous hand-authored icons. When a preserved origram_pack_native_ resource exists, its dimensions are used as the source geometry.

An opt-in Gradle integration is available. Provide the archive already downloaded to your machine:

    ./gradlew :TMessagesProj:generateOriGramTablerResources -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip
    ./gradlew :TMessagesProj_AppStandalone:assembleAfatDebug -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip

Use -PorigramIconPython=/path/to/python if necessary. Without the archive property, ordinary builds are unchanged. Generated resources are staged under TMessagesProj/build/generated/origramIconPacks/tabler and included in the main resource source set when enabled. The archive is not added to the APK or repository.

The optional generated Tabler map can override the bundled batch in a development build. Tabler is the default selection. Native mode restores the 124 saved originals and otherwise falls back to the requested drawable. Source names are strings, not references, so aliased resource IDs remain distinct.

ApplicationLoader and BasePermissionsActivity wrap resource access for direct Drawable loading and raw streams (including BitmapFactory.decodeResource). Cached drawables, XML/framework internals, and contexts not using these wrappers may require further migration. The personalization screen offers Native, Lucide, Tabler and Solar. Selection is persisted immediately and applies after a full process restart to avoid mixing newly loaded and cached artwork. Review skipped.json and real-device rendering before activating additional candidates.


## Solar

The supplied Solar archive contains six styles. The reference manifest contains 486 mappings using official Solar SVG paths, adapted from the pinned exteraless reference. Its 55 custom derivatives are excluded; they need equivalent native Solar artwork or an explicitly designed replacement. Solar artwork is CC BY 4.0 by 480 Design. Attribution is included in app assets and docs.

    python3 Tools/icon-packs/generate_solar_pack.py --archive /path/to/Solar-Icon-Set-files.zip --res TMessagesProj/src/main/res --out /tmp/origram-solar
    ./gradlew :TMessagesProj:generateOriGramSolarResources -PorigramSolarArchive=/path/to/Solar-Icon-Set-files.zip

The candidate generator supports Linear, Outline, Broken, Bold, Line Duotone and Bold Duotone. Reference Bold glyphs remain filled (Bold Duotone for duotone selections). Path-only SVGs can become vectors; complex SVGs are rasterized to preserve rendering and opacity. Original density, dimensions and source resources are preserved. Missing paths, absent resources and unsupported qualified layouts are reported in report.json. The runtime Solar selection uses the separately reviewed bundled Linear batch.
