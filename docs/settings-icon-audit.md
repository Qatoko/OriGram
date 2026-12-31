# OriGram 0.3.109 — settings icon audit

Scope: settings dashboard, inline labels (toggles, dropdowns and sliders), personalization editors, drawer settings, message menu editor and weather settings. Source baseline: Telegram 13.5.0 (7494).

## Rules

- Use the existing native Telegram resource for the same meaning, not an independently drawn approximation.
- Use outline assets in settings (including the native msg2 family); keep stateful filled icons, unread badges, native floating actions and media controls outside the settings resolver.
- Original settings-only compatibility names reference the corresponding native artwork. The resolver is idempotent.
- For OriGram-only concepts such as a playlist, local weather controls and decoration, keep a custom outline; use the native menu-like visual weight (about 1.7 dp at a 24 dp viewport), round joins and intentional secondary details. The partly filled opacity indicator and small status dots carry information and need not be outline-only.
- The battery shell and terminal reuse the exact original Telegram settings_power vector; only the internal charge bar is drawn live.
- Do not change the icon pack selection mechanism or folder icon artwork.

## Native replacements

| Meaning | Original resource used |
|---|---|
| Devices | msg2_devices |
| Gift | menu_gift |
| Star | msg_fave |
| Ask / help | msg2_ask_question / msg2_help |
| Sound / microphone | msg_voice_speaker / msg_voice_unmuted |
| Data / SD card / files | msg2_data / menu_storage_path / msg_sendfile |
| Music / video | msg_tone_on / outline_profile_video_24 |
| Privacy / policy | msg2_secret / msg_policy |
| Tools | msg_customize |
| Fun | outline_craft (puzzle piece) |
| Animation | msg2_animations |
| Compose | outline_profile_edit_24 |
| List / text / swipe | msg_list / msg_text_outlined / msg_arrow_back / msg_arrow_forward |

56 native resolver mappings, 13 custom fallback mappings, 21 legacy settings drawable names redirected to original assets. The resources were checked against the repository's drawable directories, and the mapping has no chains or cycles. The previously existing menu_smile_add reference was retained.

## Verification limits

The source and resource mapping were audited remotely. An Android build and a screenshot comparison on the actual device are still needed; this is not a claim that every rendered screen or every non-settings icon has been visually tested.

## 0.3.117 — missing label coverage

Checked current media picker, chat-list/header, navigation, drawer, message appearance, logic, font and weather editors. Added missing labels for all four media picker controls, two unmapped weather keys and the fireworks test action, developer compact mode, variable font axis controls/reset, avatar category buttons and dynamic exception count. The latter reapplies the inline icon after every label refresh. Existing native resources and the shared optical normalizer are reused. Section headings and color swatches are not settings controls. Static source checks only; Android build and device checks remain outstanding.
