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

The table has 537 candidate resource mappings (234 distinct SVG sources). The new batch's SVG names and VectorDrawable conversion were validated against the uploaded 3.58.0 archive. 523 of 541 reference resource names have a candidate; remaining names are listed in review-remaining.txt. Keep those original resources unchanged until a semantically equivalent replacement is ready. Visual semantics, particularly filled and context-specific icons, still require review. The exteraless Solar mapping resource names are a coverage checklist, not a direct Tabler mapping or a count of icons present in OriGram. Source: https://github.com/exteraless/exteraless/blob/main/TMessagesProj/src/main/java/app/exteraless/icons/BaseIconPacks.java

Generation also writes res/values/origram_generated_tabler_map.xml, a typed array of stable source drawable names and replacement drawable IDs. The generated resource prefix is origram_generated_tabler_ to avoid collisions with previous hand-authored icons. When a preserved origram_pack_native_ resource exists, its dimensions are used as the source geometry.

An opt-in Gradle integration is available. Provide the archive already downloaded to your machine:

    ./gradlew :TMessagesProj:generateOriGramTablerResources -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip
    ./gradlew :TMessagesProj_AppStandalone:assembleAfatDebug -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip

Use -PorigramIconPython=/path/to/python if necessary. Without the archive property, ordinary builds are unchanged. Generated resources are staged under TMessagesProj/build/generated/origramIconPacks/tabler and included in the main resource source set when enabled. The archive is not added to the APK or repository.

The optional extended maps are additive: reviewed bundled replacements are preserved. Both Tabler and Solar are loaded by the application. Native is the default selection. Native mode restores the 124 saved originals and otherwise falls back to the requested drawable. Source names are strings, not references, so aliased resource IDs remain distinct.

ApplicationLoader and BasePermissionsActivity wrap resource access for direct Drawable loading and raw streams (including BitmapFactory.decodeResource). Cached drawables, XML/framework internals, and contexts not using these wrappers may require further migration. The personalization screen offers Native, Tabler and Solar. Selection is persisted immediately and applies after a full process restart to avoid mixing newly loaded and cached artwork. Review skipped.json and real-device rendering before activating additional candidates.


## Solar

The supplied Solar archive contains six styles. The reference manifest contains 486 mappings using official Solar SVG paths, adapted from the pinned exteraless reference. Its 55 custom derivatives are excluded; they need equivalent native Solar artwork or an explicitly designed replacement. Solar artwork is CC BY 4.0 by 480 Design. Attribution is included in app assets and docs.

    python3 Tools/icon-packs/generate_solar_pack.py --archive /path/to/Solar-Icon-Set-files.zip --res TMessagesProj/src/main/res --out /tmp/origram-solar
    ./gradlew :TMessagesProj:generateOriGramSolarResources -PorigramSolarArchive=/path/to/Solar-Icon-Set-files.zip

The candidate generator supports Linear, Outline, Broken, Bold, Line Duotone and Bold Duotone. Reference Bold glyphs remain filled (Bold Duotone for duotone selections). Path-only SVGs can become vectors; complex SVGs are rasterized to preserve rendering and opacity. Original density, dimensions and source resources are preserved. Missing paths, absent resources and unsupported qualified layouts are reported in report.json. The runtime Solar selection uses the reviewed bundled batch plus an optional extended map. Filled candidates retain their filled style.

## Extended coverage (Tabler and Solar)

The shared baseline contains 321 IDs per pack. The larger candidate tables are evaluated independently by generate_extended_packs.py, including the additional settings and weather equivalents in extended-map.txt. A missing SVG, unsupported native geometry or incompatible XML leaves the original resource in place and is recorded in report.json. The renderer is shared with the bundled generator to preserve density, dimensions, tint and mirroring.

For a development build, pass either or both existing archive properties:

    ./gradlew :TMessagesProj_AppStandalone:assembleAfatDebug -PorigramTablerArchive=/path/to/tabler-icons-3.58.0.zip -PorigramSolarArchive=/path/to/Solar-Icon-Set-files.zip

The expanded maps are now active in the generated build, without requiring the archives at runtime. Review both reports under TMessagesProj/build/generated/origramIconPacks. To ship without archives, generate each pack into an empty staging directory, review the reports and copy its res tree to TMessagesProj/src/main/origramIconPacksExtended/<pack>/res. Ordinary builds automatically include these checked-in extensions when present. Do not copy skipped resources or remove the reviewed baseline.

    python3 Tools/icon-packs/generate_extended_packs.py --pack tabler --archive /path/to/tabler-icons-3.58.0.zip --out /tmp/ori-tabler
    python3 Tools/icon-packs/generate_extended_packs.py --pack solar --archive /path/to/Solar-Icon-Set-files.zip --out /tmp/ori-solar

No custom derivatives or specialized animated assets are substituted simply to increase coverage.

### Generate and validate both packs in one command

Install Pillow and CairoSVG in the Python environment, then run:

    python3 Tools/icon-packs/sync_extended_packs.py --tabler /path/to/tabler-icons-3.58.0.zip --solar /path/to/Solar-Icon-Set-files.zip --apply

Omit --apply for an audit without modifying tracked resources. Both trees are staged and verified before either is installed. Existing reviewed extensions are preserved, including when using the optional Gradle archive properties. Monochrome original paint, alpha and geometry are preserved; named, multicolored and unsupported resources remain native with a specific skip reason. The report distinguishes already shipped IDs from newly generated ones. The --apply command does not commit or publish; run the normal pre-commit build before committing the generated resources.
