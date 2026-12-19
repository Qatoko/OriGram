# OriGram Resource Manager — V1

Channel: https://t.me/OriGram_Resource_Manager

Upload each verified MP3/OGG as a single audio/document message, with four caption lines:

```
OriGramResourceV1 pvs.music.battle 1
credit: Composer — title; actual performer/recording
license: CC BY 4.0
source: https://example.invalid/replace-with-recording-source
```

This example is a template, not a licence claim. Use the actual recording's source and licence; the allowed declarations are CC0 1.0, CC BY 3.0, CC BY 4.0, Public Domain (only with confirmed recording rights). Do not label unverified recordings. The old composition alone is insufficient. Supported roles: menu, battle, battle_alt, boss, night, fog, water, shop, finale. Increase the integer version for any replacement. Do not edit an already distributed version. No bot needed; the channel admin can edit captions manually. Only last 100 messages are scanned in V1; keep active catalogue within this limit. Future versions may use a signed manifest and immutable channel ID in code. First lookup is trust-on-first-use and pins the resolved numeric channel ID; first-time username takeover is not prevented. Telegram authenticates the document transport; V1 checks byte length/header, not an independent SHA-256 signature or full decode. No downloads before explicit click, no automatic media in battles, no data sent except normal Telegram requests. Music is supplied only by the Resource Manager; without a local recording the game plays without music. Sound effects are independent. Store public data in application-private files, not user chat attachments. Existing Telegram cache may temporarily retain a second copy, under normal Telegram cache policy. The embedded music bank was removed in 0.2.459; the signed APK verifier rejects its return. Only mark legally verified recordings; downloaded music has separate attribution and licensing.