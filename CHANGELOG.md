# Changelog

Short, human-readable release notes for Swonal UI. Each version section below is automatically published to GitHub Releases and displayed inside the Android Kiosk **App Update** dialog.

## [2.28.0](https://github.com/Lightning51B/swonal-ui/compare/v2.27.0...v2.28.0) (2026-12-07)


### New Features

* add scripts/scrcpy.sh helper and authorize host adb key on Tonal ([2a958b8](https://github.com/Lightning51B/swonal-ui/commit/2a958b8c4229f7abf4bf04d70102ab2b1a73a48e))
* add Smart Flex resistance mode across daemon, Kiosk, Companion, and MCP ([d9ca6d1](https://github.com/Lightning51B/swonal-ui/commit/d9ca6d1cb5d93db835b7faf4ef1c2510550bc856))
* **admin,analytics:** add /admin hardware calibration & exercise manager plus workout streak heatmap ([368cde1](https://github.com/Lightning51B/swonal-ui/commit/368cde1cd5fd9957403441d6f804740fc1eeff7d))
* **android-kiosk:** add Sleep, Restart and Shut Down to Quick Preferences ([b21b1bd](https://github.com/Lightning51B/swonal-ui/commit/b21b1bd9bf39cb25aaede530961f1046abce6d5c))
* **android:** add an X close button to the routine builder's Select Exercise picker ([#29](https://github.com/Lightning51B/swonal-ui/issues/29)) ([0f86f43](https://github.com/Lightning51B/swonal-ui/commit/0f86f43349d6975a3a9a820be74c2bed55e3fd43))
* **android:** add in-app auto-updater with human-readable changelog ([#1](https://github.com/Lightning51B/swonal-ui/issues/1)) ([2bcca57](https://github.com/Lightning51B/swonal-ui/commit/2bcca574faf6eec8a97aa02ab3a693fd0bbaffff))
* **android:** add native History, Application Settings, and Admin screens (zero GeckoView warmup) ([ca636ab](https://github.com/Lightning51B/swonal-ui/commit/ca636ab6d9151323373e72dac96e83410043cf77))
* **android:** optional screen sleep after inactivity ([#26](https://github.com/Lightning51B/swonal-ui/issues/26)) ([62fa37f](https://github.com/Lightning51B/swonal-ui/commit/62fa37f0495ef2772cf87dcc4b07fb2492348f29))
* archive routines and sort the routine list (newest, recently done, A-Z) ([#156](https://github.com/Lightning51B/swonal-ui/issues/156)) ([e965111](https://github.com/Lightning51B/swonal-ui/commit/e96511144d95c4ef0ef1f78782a753091e2521e0))
* **auth,music,settings:** add passcode lock, popup music picker, user management, and Web Playback fallback ([1d8f28c](https://github.com/Lightning51B/swonal-ui/commit/1d8f28cf115a2a9c3ba7a92ad7b51072060700f6))
* built-in exercises follow the catalog on every start (part 2 of 3 for [#30](https://github.com/Lightning51B/swonal-ui/issues/30)) ([#101](https://github.com/Lightning51B/swonal-ui/issues/101)) ([83144b1](https://github.com/Lightning51B/swonal-ui/commit/83144b100a63740fb6b563fb0c37233309e88eb5))
* **catalog:** 95 more built-in exercises ([#116](https://github.com/Lightning51B/swonal-ui/issues/116)) ([8790311](https://github.com/Lightning51B/swonal-ui/commit/8790311d4d1d22181abe8eb07d50d2bf02df3f12))
* **companion:** add Saved Workouts picker modal on main Remote tab ([3377f9d](https://github.com/Lightning51B/swonal-ui/commit/3377f9d3a7a98a6c72fcd8f2443a6c0390701dda))
* **companion:** apply mobile ergonomics, hold-to-engage safety, contrast, and movement nav polish ([099144a](https://github.com/Lightning51B/swonal-ui/commit/099144a5ff4f66d631994370b48b064336bb3ad9))
* **daemon,kiosk,server-app:** add opt-in experimental Tonal V1 firmware ROM resistance modes ([#128](https://github.com/Lightning51B/swonal-ui/issues/128)) ([b6978ee](https://github.com/Lightning51B/swonal-ui/commit/b6978ee62e9cb46b6dc08aaef71c5d5f38a1839c))
* **daemon:** hold button engages while the app owes an attachment ([#80](https://github.com/Lightning51B/swonal-ui/issues/80)) ([d8bbabc](https://github.com/Lightning51B/swonal-ui/commit/d8bbabcb6800f205eeaf1eb91917de43e565d3de))
* **daemon:** refuse flagged app loads while the weight is engaged ([#78](https://github.com/Lightning51B/swonal-ui/issues/78)) ([955540f](https://github.com/Lightning51B/swonal-ui/commit/955540fe471c23f09d4b94141cc874c5708e21f5))
* **daemon:** restart tonal-daemon if it exits ([#93](https://github.com/Lightning51B/swonal-ui/issues/93)) ([6c692cf](https://github.com/Lightning51B/swonal-ui/commit/6c692cf001b9e3d8ce47112f3d2e93ebe459e5df))
* decentralized peer-to-peer friends feature (nostr protocol) ([bbf8ef5](https://github.com/Lightning51B/swonal-ui/commit/bbf8ef57754fb0272f4158eb8ed056c5eaecd000))
* **docker,docs:** add standalone server-only docker compose and setup guide ([#166](https://github.com/Lightning51B/swonal-ui/issues/166)) ([3739ed0](https://github.com/Lightning51B/swonal-ui/commit/3739ed0813b8322a6787e2fe9c2e37345bd2246c))
* **docker:** build and publish multi-arch server/MCP container images to GHCR ([#194](https://github.com/Lightning51B/swonal-ui/issues/194)) ([9bad831](https://github.com/Lightning51B/swonal-ui/commit/9bad831a4c070f7c9a8e594e295e8a9438e9aedf))
* group household profiles in a dropdown ([#193](https://github.com/Lightning51B/swonal-ui/issues/193)) ([e8a5d76](https://github.com/Lightning51B/swonal-ui/commit/e8a5d76908f9e9bf14eff81397b312e358bc4af3))
* **history,perf,settings:** add /history page, remove blur-140px lag, clean settings header & HA split ([9b2bfde](https://github.com/Lightning51B/swonal-ui/commit/9b2bfde64d82c866191cc782f8d565577289ad46))
* **kiosk,docs:** add safety & liability disclaimer and first-launch acknowledgment ([#110](https://github.com/Lightning51B/swonal-ui/issues/110)) ([a59f5a5](https://github.com/Lightning51B/swonal-ui/commit/a59f5a5fa249a056df81b224f4fd458cc35e3855))
* **kiosk,release:** add incremental BSDIFF40 delta APK updates ([#171](https://github.com/Lightning51B/swonal-ui/issues/171)) ([208b7bc](https://github.com/Lightning51B/swonal-ui/commit/208b7bc15e41ae9acf898e85df475bb92319bab0))
* **kiosk,release:** generate and verify BSDIFF40 deltas from the last 5 stable releases ([#225](https://github.com/Lightning51B/swonal-ui/issues/225)) ([8c75442](https://github.com/Lightning51B/swonal-ui/commit/8c75442a0f427a742b724f1ed5b9085994437c26))
* **kiosk,server-app,wear:** add wearable heart rate monitoring, Pixel Watch 5 Wear OS companion, and Google Health Connect ([#160](https://github.com/Lightning51B/swonal-ui/issues/160)) ([9072cbf](https://github.com/Lightning51B/swonal-ui/commit/9072cbffc1fd43a2c534cacf88b00d1c2c9232ed))
* **kiosk,server-app:** Auto-Adjust Weights and AUTO routine weight ([#75](https://github.com/Lightning51B/swonal-ui/issues/75)) ([86d641c](https://github.com/Lightning51B/swonal-ui/commit/86d641c94ba2a7e86b448a7595ef2c8b0f506ad1))
* **kiosk,server-app:** History rework (week start, PR log, tabs, charts, edits & sync) ([#148](https://github.com/Lightning51B/swonal-ui/issues/148)) ([349baab](https://github.com/Lightning51B/swonal-ui/commit/349baabc30d3eab817d626da59496c6f5beead0f))
* **kiosk,server-app:** show alternating and one-side moves on the workout screen ([#189](https://github.com/Lightning51B/swonal-ui/issues/189)) ([0fe359c](https://github.com/Lightning51B/swonal-ui/commit/0fe359c2bf9b0e7a0ec2cca96dfa6f1deb9227cb))
* **kiosk,server:** main-screen dynamic mode % extra-load controls ([#38](https://github.com/Lightning51B/swonal-ui/issues/38)) ([8a7fa1d](https://github.com/Lightning51B/swonal-ui/commit/8a7fa1d8f9eb3f914f321d1f043201c453e9ca34))
* **kiosk,server:** never switch or change the motor under load from another client ([#73](https://github.com/Lightning51B/swonal-ui/issues/73)) ([149682f](https://github.com/Lightning51B/swonal-ui/commit/149682f6cf2258cbcd2b9f9c0cb161d0a0a57e3e))
* **kiosk,web:** never turn the weight off for an app change; the kiosk owes a Companion's step load ([#130](https://github.com/Lightning51B/swonal-ui/issues/130)) ([dc34638](https://github.com/Lightning51B/swonal-ui/commit/dc34638f4aa38d8646332831343349b5d794a4a3))
* **kiosk:** add offline Vosk STT and opt-in on-device HTTPS (:53443) ([c471faf](https://github.com/Lightning51B/swonal-ui/commit/c471faffa2715374a60225c8b41914b1c8f01327))
* **kiosk:** arm-setup diagram replaces the H/R/A target box ([#89](https://github.com/Lightning51B/swonal-ui/issues/89)) ([2a0740b](https://github.com/Lightning51B/swonal-ui/commit/2a0740b6c8883ca85f7f114882c0b0dcf6af7ab7))
* **kiosk:** award celebration design for the PR overlay ([#203](https://github.com/Lightning51B/swonal-ui/issues/203)) ([20b6bba](https://github.com/Lightning51B/swonal-ui/commit/20b6bba68798537eb863bffc240af397d5ddbbd7))
* **kiosk:** award rules engine for achievements ([#202](https://github.com/Lightning51B/swonal-ui/issues/202)) ([b61808a](https://github.com/Lightning51B/swonal-ui/commit/b61808aee0cbdaf4c61ea331cea08d6049f378e6))
* **kiosk:** bundle offline Vosk voice model in APK and make local motor daemon read-only ([50ae603](https://github.com/Lightning51B/swonal-ui/commit/50ae603be711a358fde1026aec76935ad80c3fd5))
* **kiosk:** complete History rework UI tabs, charts, Last time, PR celebration, edit/delete & fixups ([#184](https://github.com/Lightning51B/swonal-ui/issues/184)) ([531d40e](https://github.com/Lightning51B/swonal-ui/commit/531d40efffec076d3225a9e4baf647e78997f8ee))
* **kiosk:** convert History, App Settings, and Admin into full-screen native pages ([7e919b6](https://github.com/Lightning51B/swonal-ui/commit/7e919b62f6da74f67e4fb94f554db33f94e88bac))
* **kiosk:** copy a routine to another lifter from the Workout Library ([#213](https://github.com/Lightning51B/swonal-ui/issues/213)) ([f566c01](https://github.com/Lightning51B/swonal-ui/commit/f566c0129c8bbaa6fce137fc274b4b47e88e62c3))
* **kiosk:** embed profile prefs, diagnostics, sync, catalog, bug report & release check in full-page settings ([8c798f4](https://github.com/Lightning51B/swonal-ui/commit/8c798f42ef7f971866c9d68bfe870560b0131e49))
* **kiosk:** expand bug report diagnostics and add Admin Superuser request button ([#218](https://github.com/Lightning51B/swonal-ui/issues/218)) ([3354bd6](https://github.com/Lightning51B/swonal-ui/commit/3354bd6d9cf81395692c7cb5de4fa8fd51b0ddab))
* **kiosk:** History Summary opens on the last 7 days, with 7/30-day windows ([#201](https://github.com/Lightning51B/swonal-ui/issues/201)) ([dd3ba36](https://github.com/Lightning51B/swonal-ui/commit/dd3ba36b4f4364dbf23986e6f236fb6a8cab65ae))
* **kiosk:** make the new History the only History; open it on Summary (History PR 16) ([#200](https://github.com/Lightning51B/swonal-ui/issues/200)) ([ee9e00c](https://github.com/Lightning51B/swonal-ui/commit/ee9e00c4e3f0cb92b9640208d7ecb9b45e9ab94e))
* **kiosk:** new History screen shell behind a "Try new History" switch ([#134](https://github.com/Lightning51B/swonal-ui/issues/134)) ([453f682](https://github.com/Lightning51B/swonal-ui/commit/453f68218173de8264d8201b4bda04cc7189a53f))
* **kiosk:** optional per-profile Auto-Complete Set timer ([#58](https://github.com/Lightning51B/swonal-ui/issues/58)) ([ce73900](https://github.com/Lightning51B/swonal-ui/commit/ce739009c223e168d2eccb271bbb96f9e8db818b))
* **kiosk:** per-profile rest timer settings (On/Off and Default Rest) ([#191](https://github.com/Lightning51B/swonal-ui/issues/191)) ([e374122](https://github.com/Lightning51B/swonal-ui/commit/e37412287f8281daf7ff0554cc3f50adecc64354))
* **kiosk:** persist Form Demo PiP state per user and sync across Partner Work-In rotation ([962f005](https://github.com/Lightning51B/swonal-ui/commit/962f0054a5ad36a9cff637eb61ed1bda804c16b2))
* **kiosk:** remember each lifter's settings per exercise ([#74](https://github.com/Lightning51B/swonal-ui/issues/74)) ([d79edc1](https://github.com/Lightning51B/swonal-ui/commit/d79edc1268a20f5af8bb2b58f661c1b7cdaf9858))
* **kiosk:** rep countdown cues for routine sets ([#150](https://github.com/Lightning51B/swonal-ui/issues/150)) ([c461776](https://github.com/Lightning51B/swonal-ui/commit/c46177626458665151dd00618df9fccbeb5a6157))
* **kiosk:** retract a deleted workout's Swocial post (NIP-09) ([#157](https://github.com/Lightning51B/swonal-ui/issues/157)) ([045b488](https://github.com/Lightning51B/swonal-ui/commit/045b488a0d726e92ad6de8ca51a880a29d05bd4a))
* **kiosk:** tap large weight number on Load Dial to open touch weight keypad ([2ed5d88](https://github.com/Lightning51B/swonal-ui/commit/2ed5d88ec90b345f2f4d47f26b6110e97bbdff1f))
* **kiosk:** weekly streak flame on the active lifter's pill ([#204](https://github.com/Lightning51B/swonal-ui/issues/204)) ([62096ed](https://github.com/Lightning51B/swonal-ui/commit/62096edc8aac9ac73dddb93081296da15eb1a63a))
* **mcp:** add Streamable HTTP (2025-03-26) transport at /mcp alongside /mcp/sse ([7e76913](https://github.com/Lightning51B/swonal-ui/commit/7e76913c9e8870fd299ce6596992a94d065e36eb))
* **milestone-1:** scaffold monorepo and implement tonal-daemon with mock hardware engine and bar tilt cutout ([4adba98](https://github.com/Lightning51B/swonal-ui/commit/4adba98c07ce86647e562e54d97058e62a24e8e8))
* **milestone-2:** implement prisma sqlite schema, 50-exercise seed catalog, and pluggable music provider architecture ([38f6b07](https://github.com/Lightning51B/swonal-ui/commit/38f6b07c63cddb7354635380821444d35fcf3021))
* **milestone-3:** implement built-in MCP server layer and backend API/WebSocket hub ([37b71f1](https://github.com/Lightning51B/swonal-ui/commit/37b71f1a89884245d4ef77df7f7d7080958e5af2))
* **milestone-4:** build athletic design system and 1080x1920 portrait kiosk UI ([6ad94e4](https://github.com/Lightning51B/swonal-ui/commit/6ad94e45d25bff193028e27dc0f0e8b93eedbf1f))
* **milestone-5:** implement mobile companion web view, couch workout builder, and real-time remote control ([d88ef1a](https://github.com/Lightning51B/swonal-ui/commit/d88ef1a01bd701e6edb3f52b026ae17fe734b5b5))
* **milestone-6:** finalize docker stack, e2e verification suite, and documentation ([b1a0a9f](https://github.com/Lightning51B/swonal-ui/commit/b1a0a9fd4cd45d0116052787ae9aeb2f0da41722))
* move MCP settings to AI tab, add per-user workout programs on users page, and add incremental sync to install script ([6a1794f](https://github.com/Lightning51B/swonal-ui/commit/6a1794f496272316ab47763f5ca6527e2c2dbe5f))
* muscle groups, sides, place and tracking for exercises (part 3 of 3 for [#30](https://github.com/Lightning51B/swonal-ui/issues/30)) ([#111](https://github.com/Lightning51B/swonal-ui/issues/111)) ([53b312d](https://github.com/Lightning51B/swonal-ui/commit/53b312d951423976d43095c41f734786aa5eb776))
* **music,security:** add Web Playback SDK, librespot defaulting, playlist tracks, and security hardening ([cfb1a34](https://github.com/Lightning51B/swonal-ui/commit/cfb1a3433dd7df1b5cbceb0cad8880d3e0f7e21f))
* **music:** add per-user favorite playlists, hide unconfigured providers, and refresh/open-app device UX ([f0fcfe8](https://github.com/Lightning51B/swonal-ui/commit/f0fcfe8eaf2e3942147870e3406f1a0142d134e5))
* native android kiosk, settings tabs, tonal speakers branding & boot resilience ([bd75c60](https://github.com/Lightning51B/swonal-ui/commit/bd75c60a4e70d2e6baebee509fd3960dfb27d132))
* one exercise catalog file for the server and the kiosk (part 1 of 3 for [#30](https://github.com/Lightning51B/swonal-ui/issues/30)) ([#67](https://github.com/Lightning51B/swonal-ui/issues/67)) ([ccfa9aa](https://github.com/Lightning51B/swonal-ui/commit/ccfa9aae1ec5fef397bf6b68f5766c8532686079))
* **phase-2:** implement self-hosted exercise demo loops, Home Assistant MQTT/webhook bus, and community music providers ([8fa4e54](https://github.com/Lightning51B/swonal-ui/commit/8fa4e54e79082e593a4ffd9b1768a7c8627b3cfd))
* **pwa:** add manifest.webmanifest and PNG icons for chromeless standalone app mode ([0f599d9](https://github.com/Lightning51B/swonal-ui/commit/0f599d9269fd7fbd86398a44fd7c51c74a7494a7))
* record the routine's plan on each set (target reps, target weight, block and step) ([#103](https://github.com/Lightning51B/swonal-ui/issues/103)) ([0d4597e](https://github.com/Lightning51B/swonal-ui/commit/0d4597e200d31bba5e6bd9dbfdf1422d992a29cd))
* **routines:** add Copy Block to the Kiosk and Companion routine builders ([#27](https://github.com/Lightning51B/swonal-ui/issues/27)) ([8d5604e](https://github.com/Lightning51B/swonal-ui/commit/8d5604eb1d0c267eeb6a7400014a8f0b7c990704))
* **routines:** pick the accessory per exercise and set a default per lifter ([#31](https://github.com/Lightning51B/swonal-ui/issues/31)) ([7e6e71c](https://github.com/Lightning51B/swonal-ui/commit/7e6e71c205cf4295771bcabbc53c00137f967700))
* **server-app:** explain exercise sides to MCP agents and add a sides filter ([#188](https://github.com/Lightning51B/swonal-ui/issues/188)) ([9306673](https://github.com/Lightning51B/swonal-ui/commit/930667310aff464134ed3a7d49022d121347861f))
* **server-app:** MCP get_workout_history with new records, next-weight hint and effort ([#151](https://github.com/Lightning51B/swonal-ui/issues/151)) ([f3e9b0f](https://github.com/Lightning51B/swonal-ui/commit/f3e9b0f71d6de5556af349a6cff334265ae7924c))
* **server-app:** responsive desktop Sync Hub workspace, live Tonal status, and catalog-only Docker seeding ([#224](https://github.com/Lightning51B/swonal-ui/issues/224)) ([7fbb14a](https://github.com/Lightning51B/swonal-ui/commit/7fbb14a1c451c18d4c4c3aa05e29e56e9d8242bc))
* **server-app:** tell MCP agents what each resistance mode does ([#149](https://github.com/Lightning51B/swonal-ui/issues/149)) ([5ddcf53](https://github.com/Lightning51B/swonal-ui/commit/5ddcf530b4e4b9fbdb18945e3778b14aa3f326bb))
* **settings:** add /settings page, continuous pause-to-send voice coach mic, and dynamic Spotify redirect URI ([cdc00d4](https://github.com/Lightning51B/swonal-ui/commit/cdc00d4b41c7a3f5fca6dce4821cd3a9f8a47d25))
* **settings:** add copy-paste MCP server configs and user IDs to /settings ([a2a0758](https://github.com/Lightning51B/swonal-ui/commit/a2a0758ffd84afb02c2fb0449971bf33f8a56659))
* **settings:** persist publicUrlOverride on server for reloads, QR code, and Spotify callback ([d95f50f](https://github.com/Lightning51B/swonal-ui/commit/d95f50f373f64be1d5f7bb095db73cab109b2f94))
* **spotify,voice:** add on-device AudioTrack PCM speaker bridge, Keymaster PKCE pairing, and hands-free AirPods voice coach ([133d440](https://github.com/Lightning51B/swonal-ui/commit/133d440e52a314743846dbf4af9925948965a245))
* **spotify:** add /api/spotify OAuth routes, env config validation, and Connect Spotify UI ([64a9121](https://github.com/Lightning51B/swonal-ui/commit/64a9121fb78de99d8ce478af0660ba8ce4ada479))
* support ankle straps as an accessory (ANKLE_STRAPS) ([#65](https://github.com/Lightning51B/swonal-ui/issues/65)) ([7128983](https://github.com/Lightning51B/swonal-ui/commit/7128983fcf3c8d13fb893ef5f69bbf01214d76e2))
* swap Firefox for Bromite 108 and bypass PIN lock for private LAN clients ([cce88e2](https://github.com/Lightning51B/swonal-ui/commit/cce88e268d9e63aeb01441de917c5ccb64ced831))
* the kiosk's dial and steppers use the daemon's configured weight range ([#91](https://github.com/Lightning51B/swonal-ui/issues/91)) ([8b79806](https://github.com/Lightning51B/swonal-ui/commit/8b79806cf9f7023edc66a5e099630e1cb2ae7dc0))
* Tonal V1 arm/button decoding, routine schedules, motor safety & security hardening ([5c11c50](https://github.com/Lightning51B/swonal-ui/commit/5c11c50e2bc2f9c4c50910992fee106ed9fcb448))
* **ui:** add H/R/A and RPE info bubbles, SVG favicon, settings-scoped BYOK/diagnostics, and hide unconfigured music UI ([14cddd5](https://github.com/Lightning51B/swonal-ui/commit/14cddd5613e242f77e005cee8ee7735c5f53afe5))
* **ui:** add Post-Workout Summary modal and Strength Progression analytics charts ([84867d6](https://github.com/Lightning51B/swonal-ui/commit/84867d6753a72fd94baf8cb7c728d62492db7e0b))
* **ui:** polish 1080x1920 kiosk ergonomics, contrast, and add VBT, symmetry, overload, export, backup, calibration, and BYOK voice coach ([a2d26b4](https://github.com/Lightning51B/swonal-ui/commit/a2d26b48f643b55c19b9e5d3ab4ca40013ca047f))
* **wear-mobile:** auto-update with BSDIFF40 deltas, matching Wear APK push, and Find Tonal rescan ([#226](https://github.com/Lightning51B/swonal-ui/issues/226)) ([e413d1e](https://github.com/Lightning51B/swonal-ui/commit/e413d1e6661d1daafaf1d44c8c943fb44b3c84ab))
* **wear-mobile:** native Jetpack Compose 4-tab Android Companion with Swonal branding and mDNS discovery ([#198](https://github.com/Lightning51B/swonal-ui/issues/198)) ([185e456](https://github.com/Lightning51B/swonal-ui/commit/185e456f250325f74c5d7c2ae66bd3858a90e308))


### Bug Fixes

* **android-kiosk:** warn that Restart retracts the cables; say what Shut Down really turns off ([#113](https://github.com/Lightning51B/swonal-ui/issues/113)) ([fe1b60f](https://github.com/Lightning51B/swonal-ui/commit/fe1b60f537dfe84b2b765527b05c7249ca9cde33))
* **android:** only highlight the selected attachment button ([#28](https://github.com/Lightning51B/swonal-ui/issues/28)) ([60c2c24](https://github.com/Lightning51B/swonal-ui/commit/60c2c249451d9e480d5b51254e3002bc1a5b5402))
* **catalog:** seven moves use the attachment a Tonal uses; add Barbell Bench Press ([#152](https://github.com/Lightning51B/swonal-ui/issues/152)) ([b05722a](https://github.com/Lightning51B/swonal-ui/commit/b05722a09b63dedc393a8b7ee0b1500900e3b7b7))
* **ci,kiosk:** deduplicate release Discord webhooks and add GeckoView PromptDelegate for alert/confirm ([6f828d3](https://github.com/Lightning51B/swonal-ui/commit/6f828d3c811dc9f0cf12f13958792a0b014c01a1))
* **ci:** trigger PR auto-labeler via workflow_run instead of pull_request_target ([b04af6c](https://github.com/Lightning51B/swonal-ui/commit/b04af6cb6c0cdaefb9613c9c7b795070f76b52ec))
* **client:** polyfill &lt;dialog&gt; for Firefox 68 and remove expensive SVG filter/mask for Tonal GPU ([81911d4](https://github.com/Lightning51B/swonal-ui/commit/81911d43584892780fbe9c555b85e40b9d493185))
* **daemon,installer:** load config.yaml on Termux and warn when the motor is LAN-exposed ([4cc67f6](https://github.com/Lightning51B/swonal-ui/commit/4cc67f69aa340f89221b2db4978651081c4dbd80))
* **daemon,installer:** support Termux Android 6 Python 3.8 and vendor patched swolectl ([#5](https://github.com/Lightning51B/swonal-ui/issues/5)) ([fb4c999](https://github.com/Lightning51B/swonal-ui/commit/fb4c999380903adb87fcf9d56456d584ec0a0414))
* **daemon,server-app,kiosk:** real Tonal V1 arm-position scales, allowed position sets, one-arm alignment ([#25](https://github.com/Lightning51B/swonal-ui/issues/25)) ([c4783ad](https://github.com/Lightning51B/swonal-ui/commit/c4783ad893f1ea460f989a43c82451ff053305d7))
* **daemon:** allow safe Stock Tonal handoff when weight is off on stale serial FD and ensure overlay permission ([9564993](https://github.com/Lightning51B/swonal-ui/commit/95649930f78a20b3fa400ab9dbba37fb15ab0e46))
* **daemon:** arm buttons never toggle weight, both handle buttons do; disengage uncommanded hardware engage ([#20](https://github.com/Lightning51B/swonal-ui/issues/20)) ([3041789](https://github.com/Lightning51B/swonal-ui/commit/3041789306d560b6f071bc8099482268b3978d9b))
* **daemon:** disengage and confirm before leaving FAULT or opening the motor link ([#94](https://github.com/Lightning51B/swonal-ui/issues/94)) ([aa45f21](https://github.com/Lightning51B/swonal-ui/commit/aa45f21ee725a4312135766d949a90271de50e8b))
* **daemon:** follow-ups from [#94](https://github.com/Lightning51B/swonal-ui/issues/94)'s last review rounds ([#125](https://github.com/Lightning51B/swonal-ui/issues/125)) ([046bf5b](https://github.com/Lightning51B/swonal-ui/commit/046bf5b04e37f229eefd8b348d51d0f39ae152ec))
* **daemon:** pair the expect_accessory reply with its own save result ([#84](https://github.com/Lightning51B/swonal-ui/issues/84)) ([b6fc9ac](https://github.com/Lightning51B/swonal-ui/commit/b6fc9ac78a3b2c0583c953f5018f9f2a0f3edb28))
* **daemon:** reconnect follow-ups from [#21](https://github.com/Lightning51B/swonal-ui/issues/21)'s last review round ([#87](https://github.com/Lightning51B/swonal-ui/issues/87)) ([fb89927](https://github.com/Lightning51B/swonal-ui/commit/fb89927a52ba61fc63aa46db1e6d2d42f773196a))
* **daemon:** reconnect to the motor board after its USB link resets ([#21](https://github.com/Lightning51B/swonal-ui/issues/21)) ([2f9e32b](https://github.com/Lightning51B/swonal-ui/commit/2f9e32bc70eab0c71a19f91f1c478219b6c3c4e0))
* **daemon:** start the target weight at the configured minimum, not 45 lb ([#23](https://github.com/Lightning51B/swonal-ui/issues/23)) ([0758304](https://github.com/Lightning51B/swonal-ui/commit/075830407e5689c1dd97fc43800d80f57583efbb))
* **device:** prevent disk exhaustion by pruning temp apks, pip/apt caches, and rotating logs ([3810076](https://github.com/Lightning51B/swonal-ui/commit/38100769f8557df084c609994e19bb3280cc44ba))
* **device:** set Termux PREFIX/LD_LIBRARY_PATH/UID and use uncompressed tar for Android 6 ([7dadb26](https://github.com/Lightning51B/swonal-ui/commit/7dadb261459e68840e7c920534bf6cf244d10b66))
* **docs:** resolve React useCallback crash and refresh all screenshots with vivid UI captures ([c8724d2](https://github.com/Lightning51B/swonal-ui/commit/c8724d2f3146b0098addab184b96c9c7ee638be6))
* **env:** load monorepo root .env and support PUBLIC_URL base URL override ([111d9f4](https://github.com/Lightning51B/swonal-ui/commit/111d9f4a84de9c4dd09fe9b1f6b1bb8e99bf6970))
* **env:** merge non-empty values from root .env over empty package .env defaults ([a15691f](https://github.com/Lightning51B/swonal-ui/commit/a15691f34573a20a8d191f121ff6fef2ed3d6ec9))
* **installer:** replace /system/etc bind-mount with systemless Magisk DNS module to prevent SELinux Wi-Fi firmware denial ([#13](https://github.com/Lightning51B/swonal-ui/issues/13)) ([3df0c88](https://github.com/Lightning51B/swonal-ui/commit/3df0c885db13ac3bfdd13c46998078c5a45a6d10))
* **kiosk,installer:** disable stock Tonal app during motor takeover to stop background crashes ([#168](https://github.com/Lightning51B/swonal-ui/issues/168)) ([11e31c0](https://github.com/Lightning51B/swonal-ui/commit/11e31c0208bf30ffe48c02f64d2e7dc63a85b6f2))
* **kiosk,scripts:** avoid Android 6 FileProvider fallback in updater, harden Magisk grant, and fix scrcpy auto-detect ([84f55b7](https://github.com/Lightning51B/swonal-ui/commit/84f55b7b9328a0bbb738ee88efd1706b685f6a97))
* **kiosk,server-app:** follow-ups to [#17](https://github.com/Lightning51B/swonal-ui/issues/17) from its last review ([#68](https://github.com/Lightning51B/swonal-ui/issues/68)) ([932f06c](https://github.com/Lightning51B/swonal-ui/commit/932f06c2fdacb3fad7aa434ccb18e8f533adc142))
* **kiosk,server-app:** log the counted reps after weight off, ask when none were counted ([#56](https://github.com/Lightning51B/swonal-ui/issues/56)) ([b47ce7c](https://github.com/Lightning51B/swonal-ui/commit/b47ce7c4a1c5f1d32a2399b18eae5fe2a02da121))
* **kiosk,server-app:** record the lifter on each set ([#132](https://github.com/Lightning51B/swonal-ui/issues/132)) ([ac70a2a](https://github.com/Lightning51B/swonal-ui/commit/ac70a2a42ec18023bd093861f548cd65b41bac47))
* **kiosk,server-app:** rep-prompt follow-ups from [#56](https://github.com/Lightning51B/swonal-ui/issues/56)'s last review round ([#95](https://github.com/Lightning51B/swonal-ui/issues/95)) ([93db818](https://github.com/Lightning51B/swonal-ui/commit/93db8181337e57bc163cce60dc7ad396fc8fd1ea))
* **kiosk,server-app:** send the companion's weight profile in lower case, allow smart_flex ([#92](https://github.com/Lightning51B/swonal-ui/issues/92)) ([239f0ff](https://github.com/Lightning51B/swonal-ui/commit/239f0ffedfb7d1273102887bbdde5e6417f4b4e6))
* **kiosk:** auto-normalize sync URL scheme and save SERVER_SYNC before Sync Now / Pull ([568b5ef](https://github.com/Lightning51B/swonal-ui/commit/568b5ef021397566598b61b189a262421afb2cab))
* **kiosk:** clear exercise notes on PATCH like server-app ([#55](https://github.com/Lightning51B/swonal-ui/issues/55)) ([3651fa7](https://github.com/Lightning51B/swonal-ui/commit/3651fa79b9ac419f1c14653f0704a1f6088bb20c))
* **kiosk:** eliminate Light/Dark bottom-corner border artifacts, add fixed-height mode helper text, and keep Voice label static ([f67b5d5](https://github.com/Lightning51B/swonal-ui/commit/f67b5d54fe4e7bc417b0914252cc912b797a09df))
* **kiosk:** enable StreakFlame unconditionally after PR [#200](https://github.com/Lightning51B/swonal-ui/issues/200) removed tryNewHistory ([cfec4eb](https://github.com/Lightning51B/swonal-ui/commit/cfec4eb22569bd6592a5516bf9821aa0e7a59519))
* **kiosk:** exercise chart review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#180](https://github.com/Lightning51B/swonal-ui/issues/180)) ([baa0c71](https://github.com/Lightning51B/swonal-ui/commit/baa0c71c992ec782b3e6aee157fb181028ce18ab))
* **kiosk:** Exercises tab and history page review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#179](https://github.com/Lightning51B/swonal-ui/issues/179)) ([cab7b6f](https://github.com/Lightning51B/swonal-ui/commit/cab7b6f5ac61cedd38b093b8492c6dae516a2924))
* **kiosk:** fix Swocial detach crash & immersive nav bar; add MCP info, HA/URL override, passcode lock, catalog search, and History streak/weekly volume ([bddf8e0](https://github.com/Lightning51B/swonal-ui/commit/bddf8e08736584fb115f6b2c55fad0b367240f1e))
* **kiosk:** green Voice On / muted mic icon when off, and launch Return-to-Swonal overlay on Stock Tonal switch ([1de6d1d](https://github.com/Lightning51B/swonal-ui/commit/1de6d1d8bc5ee0bc5e3e3f8959a2ee0d2d405416))
* **kiosk:** History data-layer review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#173](https://github.com/Lightning51B/swonal-ui/issues/173)) ([f599198](https://github.com/Lightning51B/swonal-ui/commit/f5991987e79526ad4898a0cbf45866faf3eca494))
* **kiosk:** History edit/delete review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#183](https://github.com/Lightning51B/swonal-ui/issues/183)) ([2be38ca](https://github.com/Lightning51B/swonal-ui/commit/2be38ca691ef2039a7cccc2b449d2c010c078363))
* **kiosk:** History Summary review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#175](https://github.com/Lightning51B/swonal-ui/issues/175)) ([2d8039e](https://github.com/Lightning51B/swonal-ui/commit/2d8039e0462cfb58148d0f096d886a34a7c88dcb))
* **kiosk:** keep and edit the Smart Flex percentage in the routine builder ([#153](https://github.com/Lightning51B/swonal-ui/issues/153)) ([216e4e6](https://github.com/Lightning51B/swonal-ui/commit/216e4e6040ca7610b15ce5891e26cbe4f5ad54e9))
* **kiosk:** keep the newer edit, deletion and unsynced flag when an exercise id remap meets an existing row ([#104](https://github.com/Lightning51B/swonal-ui/issues/104)) ([48d3d10](https://github.com/Lightning51B/swonal-ui/commit/48d3d10948e2cd2d8222bc75fd79c37ea7ee07c9))
* **kiosk:** Last time review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#181](https://github.com/Lightning51B/swonal-ui/issues/181)) ([defa117](https://github.com/Lightning51B/swonal-ui/commit/defa117a2187c7b7ce3a0c19e903740e37998300))
* **kiosk:** live-refresh Light/Dark theme canvas in AppSettingsDialog and restore Exercise Media URL editor ([4d160da](https://github.com/Lightning51B/swonal-ui/commit/4d160da8a5df8b5319a4944390074cf2acc08178))
* **kiosk:** name the daemon's boot scripts in the back-to-stock notices ([#66](https://github.com/Lightning51B/swonal-ui/issues/66)) ([31a802b](https://github.com/Lightning51B/swonal-ui/commit/31a802bad80aaf22a3e534c74dfe7986b31607ef))
* **kiosk:** only take over the motor at boot when the swonal daemon is installed ([#57](https://github.com/Lightning51B/swonal-ui/issues/57)) ([9279896](https://github.com/Lightning51B/swonal-ui/commit/9279896e7b1343896a5e2e3338c12f63811fac61))
* **kiosk:** PR celebration review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#178](https://github.com/Lightning51B/swonal-ui/issues/178)) ([b72b893](https://github.com/Lightning51B/swonal-ui/commit/b72b8930e82c3f62d4269600a98e163135f7aacb))
* **kiosk:** prevent Swocial code generation from hanging on API 23 ([#169](https://github.com/Lightning51B/swonal-ui/issues/169)) ([97dcb66](https://github.com/Lightning51B/swonal-ui/commit/97dcb66c0bbf0cd56f64432fe101350ef77b7a9c))
* **kiosk:** PRs tab review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#176](https://github.com/Lightning51B/swonal-ui/issues/176)) ([950c6d0](https://github.com/Lightning51B/swonal-ui/commit/950c6d0c60fed483d0dfab5d7f11177ada68b61f))
* **kiosk:** read the Lifetime tab's numbers under one database lock ([#187](https://github.com/Lightning51B/swonal-ui/issues/187)) ([89db9e0](https://github.com/Lightning51B/swonal-ui/commit/89db9e01cdfd577cec0d763a41fbd379debd5a71))
* **kiosk:** reconnect to the daemon after a handshake fails fast ([#112](https://github.com/Lightning51B/swonal-ui/issues/112)) ([5977577](https://github.com/Lightning51B/swonal-ui/commit/59775776d4db08deef4cdfb4e187991a4e48b635))
* **kiosk:** redraw the calendar when the local date changes ([#174](https://github.com/Lightning51B/swonal-ui/issues/174)) ([c4c77e4](https://github.com/Lightning51B/swonal-ui/commit/c4c77e4c90765b56b450a5ace576c61ff2c1a193))
* **kiosk:** remove API-23 translucent card elevation shadows, reorder mode pills, drop (+25%) badge & 'digital' ([3e06a98](https://github.com/Lightning51B/swonal-ui/commit/3e06a98c126565ae929dc0ba3dc1b6f8d984bf98))
* **kiosk:** resolve gecko child crash, persist user cache offline, auto-reconnect on boot ([54c1e89](https://github.com/Lightning51B/swonal-ui/commit/54c1e8916449f033e2ba64a6afb65605bcb18d83))
* **kiosk:** save local DB backups and exports natively and handle GeckoView downloads ([#228](https://github.com/Lightning51B/swonal-ui/issues/228)) ([029cbf0](https://github.com/Lightning51B/swonal-ui/commit/029cbf0b7c2e7d41faadf359dca90d21e235f914))
* **kiosk:** show a library tile that sits alone on its row ([#51](https://github.com/Lightning51B/swonal-ui/issues/51)) ([e884161](https://github.com/Lightning51B/swonal-ui/commit/e884161b9e0a2eaac89dcd44934ac274434bd00e))
* **kiosk:** sync daemonConnected when local daemon connects to eliminate startup OFFLINE race ([45b2c8b](https://github.com/Lightning51B/swonal-ui/commit/45b2c8b24ec704c8c8e4ade74bcbcdbfc75dff15))
* **kiosk:** tell the lifter when a phone's set log ends their live set ([#162](https://github.com/Lightning51B/swonal-ui/issues/162)) ([d436626](https://github.com/Lightning51B/swonal-ui/commit/d436626ec5d9c200237f46665056244a46a03a08))
* **kiosk:** wait for the stock motor handoff ([#86](https://github.com/Lightning51B/swonal-ui/issues/86)) ([1c48b32](https://github.com/Lightning51B/swonal-ui/commit/1c48b323fb7aa4020f1982e83fc9f5588518acb0))
* **kiosk:** workout detail review fixes that [#184](https://github.com/Lightning51B/swonal-ui/issues/184) left out ([#182](https://github.com/Lightning51B/swonal-ui/issues/182)) ([78a16ba](https://github.com/Lightning51B/swonal-ui/commit/78a16baabf7671694c1a9d7c94b0eeaaa6d9d0c1))
* **music:** clarify Web Playback SDK error when browser blocks Spotify DRM/tracking ([9a5ede2](https://github.com/Lightning51B/swonal-ui/commit/9a5ede2b9deab5b708c671b8e5eb1eb6c038c237))
* **music:** remove placeholder music data and require connected service to play ([708d9c5](https://github.com/Lightning51B/swonal-ui/commit/708d9c54c51f73d4d3570115db1367ae349606c3))
* **qr:** use real LAN network IP instead of localhost for Companion QR code ([1b951b3](https://github.com/Lightning51B/swonal-ui/commit/1b951b382e50ae9ce3a1571059204159bc9011da))
* **scrcpy:** auto-reconnect Wi-Fi ADB and isolate on port 5038 in scrcpy.sh ([048daa1](https://github.com/Lightning51B/swonal-ui/commit/048daa105fcbae092c1dda034359a3cdeeaa1064))
* **scripts:** make ci-local.sh run the same checks as CI ([#44](https://github.com/Lightning51B/swonal-ui/issues/44)) ([7109ad0](https://github.com/Lightning51B/swonal-ui/commit/7109ad07e48257ced06e566bd8cc131887154df1))
* **server-app,kiosk:** a set with 0 completed reps never becomes a PR ([#18](https://github.com/Lightning51B/swonal-ui/issues/18)) ([08d8959](https://github.com/Lightning51B/swonal-ui/commit/08d8959324c4aaf39373bb7da7086107209238fa))
* **server-app,kiosk:** refuse to delete an exercise that a saved routine uses ([#19](https://github.com/Lightning51B/swonal-ui/issues/19)) ([3fb7b44](https://github.com/Lightning51B/swonal-ui/commit/3fb7b44377bfc4ecf3052caf249c545a571f357e))
* **server-app,kiosk:** reject routines that reference unknown exercises ([#17](https://github.com/Lightning51B/swonal-ui/issues/17)) ([afdf831](https://github.com/Lightning51B/swonal-ui/commit/afdf831246175eec96eac12c202cb2ef2adbadc8))
* **server-app:** eliminate companion footer scroll jank and add bootstrap loading feedback ([#167](https://github.com/Lightning51B/swonal-ui/issues/167)) ([2565db1](https://github.com/Lightning51B/swonal-ui/commit/2565db1c53b4daede9e9e97284e810577454883f))
* **server-app:** keep relays saved before the Nostr identity is created ([#59](https://github.com/Lightning51B/swonal-ui/issues/59)) ([2f33f3e](https://github.com/Lightning51B/swonal-ui/commit/2f33f3e79a1f98edb2584e26c2bcadb5da7cda0c))
* **server-app:** lower the companion's base weight for Smart Flex too ([#154](https://github.com/Lightning51B/swonal-ui/issues/154)) ([d0f3d91](https://github.com/Lightning51B/swonal-ui/commit/d0f3d91d4a811d0c5083aa6abd71f803d81dff8f))
* **server-app:** reject invalid Nostr relay lists instead of falling back to public relays ([#88](https://github.com/Lightning51B/swonal-ui/issues/88)) ([74c81ac](https://github.com/Lightning51B/swonal-ui/commit/74c81acd8b9225607c61bd322f445e621fecd782))
* **server-app:** run the daily backup after restarts, not only 24 h after start ([#98](https://github.com/Lightning51B/swonal-ui/issues/98)) ([d75c073](https://github.com/Lightning51B/swonal-ui/commit/d75c073c79e19102e7ce539430ed8f83ef2a43c2))
* **server-app:** run the seed script entry only when invoked directly ([36a9ebc](https://github.com/Lightning51B/swonal-ui/commit/36a9ebca0b1a2fc55a96c82cc120353e1709d301))
* **server-app:** save exercise notes on create and update ([95b7060](https://github.com/Lightning51B/swonal-ui/commit/95b70600fba52cacea33d81f5aa438d6e750954d))
* **server-app:** skip outbound Nostr relay sync in tests and bind ws to SimplePool module ([920188a](https://github.com/Lightning51B/swonal-ui/commit/920188a96330945ab92b906666cac6bc37679333))
* **spotify,routines:** add Web Playback OAuth scopes and filter saved routines by active lifter ([5425c4f](https://github.com/Lightning51B/swonal-ui/commit/5425c4f2e06264e4cf6e8d3aaa0c34924011224e))
* **spotify:** cap rate limit delay and add prominent friend code QR modals to kiosk and companion ([538620b](https://github.com/Lightning51B/swonal-ui/commit/538620b0df03b7366618db900ead8f38754bd9d4))
* **spotify:** resolve callback URL from baseUrl override or non-localhost request Host ([e952434](https://github.com/Lightning51B/swonal-ui/commit/e95243457c65e3f3d7764999b69dad88c6084914))
* **work-in:** let lifters choose their partner ([#195](https://github.com/Lightning51B/swonal-ui/issues/195)) ([004fb70](https://github.com/Lightning51B/swonal-ui/commit/004fb703771d4b18d177c41839b02781b4947222))


### Performance

* **client:** deduplicate idle telemetry frames, throttle cable updates, and memoize analytics ([9bd09ca](https://github.com/Lightning51B/swonal-ui/commit/9bd09ca4e38260fe75f1465b18a433a8a28e8761))
* **kiosk:** drive 30Hz cable bars via GPU transforms/refs and memoize dial ticks ([abd0c61](https://github.com/Lightning51B/swonal-ui/commit/abd0c615e1e1843a2782796fac3232b1abb44c96))
* **kiosk:** lazy-mount Workout Library and group Free Lift Catalog into collapsible muscle-group sections ([baf95e9](https://github.com/Lightning51B/swonal-ui/commit/baf95e930bb00b91b63ef544f06c78f776d8e6ff))
* **ui,ws:** remove nested dialog backdrop-blur lag, keep WS open across user load, and make Web Playback SDK opt-in ([bbccee6](https://github.com/Lightning51B/swonal-ui/commit/bbccee62d9d4b6ffac710477d00f304fcce2b8a6))

## [2.27.0](https://github.com/brombomb/swonal-ui/compare/v2.26.1...v2.27.0) (2026-12-07)


### New Features

* **wear-mobile:** auto-update with BSDIFF40 deltas, matching Wear APK push, and Find Tonal rescan ([#226](https://github.com/brombomb/swonal-ui/issues/226)) ([e413d1e](https://github.com/brombomb/swonal-ui/commit/e413d1e6661d1daafaf1d44c8c943fb44b3c84ab))

## [2.26.1](https://github.com/brombomb/swonal-ui/compare/v2.26.0...v2.26.1) (2026-12-07)


### Bug Fixes

* **kiosk:** save local DB backups and exports natively and handle GeckoView downloads ([#228](https://github.com/brombomb/swonal-ui/issues/228)) ([029cbf0](https://github.com/brombomb/swonal-ui/commit/029cbf0b7c2e7d41faadf359dca90d21e235f914))

## [2.26.0](https://github.com/brombomb/swonal-ui/compare/v2.25.0...v2.26.0) (2026-12-07)


### New Features

* **kiosk,release:** generate and verify BSDIFF40 deltas from the last 5 stable releases ([#225](https://github.com/brombomb/swonal-ui/issues/225)) ([8c75442](https://github.com/brombomb/swonal-ui/commit/8c75442a0f427a742b724f1ed5b9085994437c26))
* **server-app:** responsive desktop Sync Hub workspace, live Tonal status, and catalog-only Docker seeding ([#224](https://github.com/brombomb/swonal-ui/issues/224)) ([7fbb14a](https://github.com/brombomb/swonal-ui/commit/7fbb14a1c451c18d4c4c3aa05e29e56e9d8242bc))

## [2.25.0](https://github.com/brombomb/swonal-ui/compare/v2.24.0...v2.25.0) (2026-12-07)


### New Features

* **kiosk:** award rules engine for achievements ([#202](https://github.com/brombomb/swonal-ui/issues/202)) ([b61808a](https://github.com/brombomb/swonal-ui/commit/b61808aee0cbdaf4c61ea331cea08d6049f378e6))
* **kiosk:** copy a routine to another lifter from the Workout Library ([#213](https://github.com/brombomb/swonal-ui/issues/213)) ([f566c01](https://github.com/brombomb/swonal-ui/commit/f566c0129c8bbaa6fce137fc274b4b47e88e62c3))
* **wear-mobile:** native Jetpack Compose 4-tab Android Companion with Swonal branding and mDNS discovery ([#198](https://github.com/brombomb/swonal-ui/issues/198)) ([185e456](https://github.com/brombomb/swonal-ui/commit/185e456f250325f74c5d7c2ae66bd3858a90e308))

## [2.24.0](https://github.com/brombomb/swonal-ui/compare/v2.23.0...v2.24.0) (2026-12-07)


### New Features

* **docker:** build and publish multi-arch server/MCP container images to GHCR ([#194](https://github.com/brombomb/swonal-ui/issues/194)) ([9bad831](https://github.com/brombomb/swonal-ui/commit/9bad831a4c070f7c9a8e594e295e8a9438e9aedf))

## [2.23.0](https://github.com/brombomb/swonal-ui/compare/v2.22.0...v2.23.0) (2026-12-07)


### New Features

* **daemon,kiosk,server-app:** add opt-in experimental Tonal V1 firmware ROM resistance modes ([#128](https://github.com/brombomb/swonal-ui/issues/128)) ([b6978ee](https://github.com/brombomb/swonal-ui/commit/b6978ee62e9cb46b6dc08aaef71c5d5f38a1839c))
* group household profiles in a dropdown ([#193](https://github.com/brombomb/swonal-ui/issues/193)) ([e8a5d76](https://github.com/brombomb/swonal-ui/commit/e8a5d76908f9e9bf14eff81397b312e358bc4af3))
* **kiosk,server-app,wear:** add wearable heart rate monitoring, Pixel Watch 5 Wear OS companion, and Google Health Connect ([#160](https://github.com/brombomb/swonal-ui/issues/160)) ([9072cbf](https://github.com/brombomb/swonal-ui/commit/9072cbffc1fd43a2c534cacf88b00d1c2c9232ed))
* **kiosk:** award celebration design for the PR overlay ([#203](https://github.com/brombomb/swonal-ui/issues/203)) ([20b6bba](https://github.com/brombomb/swonal-ui/commit/20b6bba68798537eb863bffc240af397d5ddbbd7))
* **kiosk:** History Summary opens on the last 7 days, with 7/30-day windows ([#201](https://github.com/brombomb/swonal-ui/issues/201)) ([dd3ba36](https://github.com/brombomb/swonal-ui/commit/dd3ba36b4f4364dbf23986e6f236fb6a8cab65ae))
* **kiosk:** make the new History the only History; open it on Summary (History PR 16) ([#200](https://github.com/brombomb/swonal-ui/issues/200)) ([ee9e00c](https://github.com/brombomb/swonal-ui/commit/ee9e00c4e3f0cb92b9640208d7ecb9b45e9ab94e))
* **kiosk:** per-profile rest timer settings (On/Off and Default Rest) ([#191](https://github.com/brombomb/swonal-ui/issues/191)) ([e374122](https://github.com/brombomb/swonal-ui/commit/e37412287f8281daf7ff0554cc3f50adecc64354))
* **kiosk:** weekly streak flame on the active lifter's pill ([#204](https://github.com/brombomb/swonal-ui/issues/204)) ([62096ed](https://github.com/brombomb/swonal-ui/commit/62096edc8aac9ac73dddb93081296da15eb1a63a))


### Bug Fixes

* **kiosk:** enable StreakFlame unconditionally after PR [#200](https://github.com/brombomb/swonal-ui/issues/200) removed tryNewHistory ([cfec4eb](https://github.com/brombomb/swonal-ui/commit/cfec4eb22569bd6592a5516bf9821aa0e7a59519))
* **kiosk:** PR celebration review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#178](https://github.com/brombomb/swonal-ui/issues/178)) ([b72b893](https://github.com/brombomb/swonal-ui/commit/b72b8930e82c3f62d4269600a98e163135f7aacb))
* **kiosk:** read the Lifetime tab's numbers under one database lock ([#187](https://github.com/brombomb/swonal-ui/issues/187)) ([89db9e0](https://github.com/brombomb/swonal-ui/commit/89db9e01cdfd577cec0d763a41fbd379debd5a71))
* **work-in:** let lifters choose their partner ([#195](https://github.com/brombomb/swonal-ui/issues/195)) ([004fb70](https://github.com/brombomb/swonal-ui/commit/004fb703771d4b18d177c41839b02781b4947222))

## [2.22.0](https://github.com/brombomb/swonal-ui/compare/v2.21.0...v2.22.0) (2026-12-07)


### New Features

* **kiosk,release:** add incremental BSDIFF40 delta APK updates ([#171](https://github.com/brombomb/swonal-ui/issues/171)) ([208b7bc](https://github.com/brombomb/swonal-ui/commit/208b7bc15e41ae9acf898e85df475bb92319bab0))

## [2.21.0](https://github.com/brombomb/swonal-ui/compare/v2.20.0...v2.21.0) (2026-12-06)


### New Features

* **kiosk:** rep countdown cues for routine sets ([#150](https://github.com/brombomb/swonal-ui/issues/150)) ([c461776](https://github.com/brombomb/swonal-ui/commit/c46177626458665151dd00618df9fccbeb5a6157))
* **server-app:** explain exercise sides to MCP agents and add a sides filter ([#188](https://github.com/brombomb/swonal-ui/issues/188)) ([9306673](https://github.com/brombomb/swonal-ui/commit/930667310aff464134ed3a7d49022d121347861f))


### Bug Fixes

* **kiosk:** exercise chart review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#180](https://github.com/brombomb/swonal-ui/issues/180)) ([baa0c71](https://github.com/brombomb/swonal-ui/commit/baa0c71c992ec782b3e6aee157fb181028ce18ab))
* **kiosk:** Exercises tab and history page review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#179](https://github.com/brombomb/swonal-ui/issues/179)) ([cab7b6f](https://github.com/brombomb/swonal-ui/commit/cab7b6f5ac61cedd38b093b8492c6dae516a2924))
* **kiosk:** History data-layer review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#173](https://github.com/brombomb/swonal-ui/issues/173)) ([f599198](https://github.com/brombomb/swonal-ui/commit/f5991987e79526ad4898a0cbf45866faf3eca494))
* **kiosk:** History edit/delete review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#183](https://github.com/brombomb/swonal-ui/issues/183)) ([2be38ca](https://github.com/brombomb/swonal-ui/commit/2be38ca691ef2039a7cccc2b449d2c010c078363))
* **kiosk:** History Summary review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#175](https://github.com/brombomb/swonal-ui/issues/175)) ([2d8039e](https://github.com/brombomb/swonal-ui/commit/2d8039e0462cfb58148d0f096d886a34a7c88dcb))
* **kiosk:** Last time review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#181](https://github.com/brombomb/swonal-ui/issues/181)) ([defa117](https://github.com/brombomb/swonal-ui/commit/defa117a2187c7b7ce3a0c19e903740e37998300))
* **kiosk:** PRs tab review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#176](https://github.com/brombomb/swonal-ui/issues/176)) ([950c6d0](https://github.com/brombomb/swonal-ui/commit/950c6d0c60fed483d0dfab5d7f11177ada68b61f))
* **kiosk:** redraw the calendar when the local date changes ([#174](https://github.com/brombomb/swonal-ui/issues/174)) ([c4c77e4](https://github.com/brombomb/swonal-ui/commit/c4c77e4c90765b56b450a5ace576c61ff2c1a193))
* **kiosk:** workout detail review fixes that [#184](https://github.com/brombomb/swonal-ui/issues/184) left out ([#182](https://github.com/brombomb/swonal-ui/issues/182)) ([78a16ba](https://github.com/brombomb/swonal-ui/commit/78a16baabf7671694c1a9d7c94b0eeaaa6d9d0c1))
* **server-app:** eliminate companion footer scroll jank and add bootstrap loading feedback ([#167](https://github.com/brombomb/swonal-ui/issues/167)) ([2565db1](https://github.com/brombomb/swonal-ui/commit/2565db1c53b4daede9e9e97284e810577454883f))

## [2.20.0](https://github.com/brombomb/swonal-ui/compare/v2.19.0...v2.20.0) (2026-12-06)


### New Features

* **kiosk,server-app:** show alternating and one-side moves on the workout screen ([#189](https://github.com/brombomb/swonal-ui/issues/189)) ([0fe359c](https://github.com/brombomb/swonal-ui/commit/0fe359c2bf9b0e7a0ec2cca96dfa6f1deb9227cb))
* **kiosk,web:** never turn the weight off for an app change; the kiosk owes a Companion's step load ([#130](https://github.com/brombomb/swonal-ui/issues/130)) ([dc34638](https://github.com/brombomb/swonal-ui/commit/dc34638f4aa38d8646332831343349b5d794a4a3))
* **kiosk:** retract a deleted workout's Swocial post (NIP-09) ([#157](https://github.com/brombomb/swonal-ui/issues/157)) ([045b488](https://github.com/brombomb/swonal-ui/commit/045b488a0d726e92ad6de8ca51a880a29d05bd4a))
* **server-app:** tell MCP agents what each resistance mode does ([#149](https://github.com/brombomb/swonal-ui/issues/149)) ([5ddcf53](https://github.com/brombomb/swonal-ui/commit/5ddcf530b4e4b9fbdb18945e3778b14aa3f326bb))


### Bug Fixes

* **kiosk,installer:** disable stock Tonal app during motor takeover to stop background crashes ([#168](https://github.com/brombomb/swonal-ui/issues/168)) ([11e31c0](https://github.com/brombomb/swonal-ui/commit/11e31c0208bf30ffe48c02f64d2e7dc63a85b6f2))
* **kiosk:** prevent Swocial code generation from hanging on API 23 ([#169](https://github.com/brombomb/swonal-ui/issues/169)) ([97dcb66](https://github.com/brombomb/swonal-ui/commit/97dcb66c0bbf0cd56f64432fe101350ef77b7a9c))

## [2.19.0](https://github.com/brombomb/swonal-ui/compare/v2.18.0...v2.19.0) (2026-12-06)


### New Features

* **kiosk:** complete History rework UI tabs, charts, Last time, PR celebration, edit/delete & fixups ([#184](https://github.com/brombomb/swonal-ui/issues/184)) ([531d40e](https://github.com/brombomb/swonal-ui/commit/531d40efffec076d3225a9e4baf647e78997f8ee))

## [2.18.0](https://github.com/brombomb/swonal-ui/compare/v2.17.0...v2.18.0) (2026-12-06)


### New Features

* **docker,docs:** add standalone server-only docker compose and setup guide ([#166](https://github.com/brombomb/swonal-ui/issues/166)) ([3739ed0](https://github.com/brombomb/swonal-ui/commit/3739ed0813b8322a6787e2fe9c2e37345bd2246c))
* **kiosk,server-app:** History rework (week start, PR log, tabs, charts, edits & sync) ([#148](https://github.com/brombomb/swonal-ui/issues/148)) ([349baab](https://github.com/brombomb/swonal-ui/commit/349baabc30d3eab817d626da59496c6f5beead0f))

## [2.17.0](https://github.com/brombomb/swonal-ui/compare/v2.16.1...v2.17.0) (2026-12-06)


### New Features

* record the routine's plan on each set (target reps, target weight, block and step) ([#103](https://github.com/brombomb/swonal-ui/issues/103)) ([0d4597e](https://github.com/brombomb/swonal-ui/commit/0d4597e200d31bba5e6bd9dbfdf1422d992a29cd))

## [2.16.1](https://github.com/brombomb/swonal-ui/compare/v2.16.0...v2.16.1) (2026-12-06)


### Bug Fixes

* **kiosk,server-app:** record the lifter on each set ([#132](https://github.com/brombomb/swonal-ui/issues/132)) ([ac70a2a](https://github.com/brombomb/swonal-ui/commit/ac70a2a42ec18023bd093861f548cd65b41bac47))
* **kiosk:** keep and edit the Smart Flex percentage in the routine builder ([#153](https://github.com/brombomb/swonal-ui/issues/153)) ([216e4e6](https://github.com/brombomb/swonal-ui/commit/216e4e6040ca7610b15ce5891e26cbe4f5ad54e9))

## [2.16.0](https://github.com/brombomb/swonal-ui/compare/v2.15.0...v2.16.0) (2026-12-06)


### New Features

* **daemon:** restart tonal-daemon if it exits ([#93](https://github.com/brombomb/swonal-ui/issues/93)) ([6c692cf](https://github.com/brombomb/swonal-ui/commit/6c692cf001b9e3d8ce47112f3d2e93ebe459e5df))


### Bug Fixes

* **kiosk:** tell the lifter when a phone's set log ends their live set ([#162](https://github.com/brombomb/swonal-ui/issues/162)) ([d436626](https://github.com/brombomb/swonal-ui/commit/d436626ec5d9c200237f46665056244a46a03a08))

## [2.15.0](https://github.com/brombomb/swonal-ui/compare/v2.14.0...v2.15.0) (2026-12-05)


### New Features

* archive routines and sort the routine list (newest, recently done, A-Z) ([#156](https://github.com/brombomb/swonal-ui/issues/156)) ([e965111](https://github.com/brombomb/swonal-ui/commit/e96511144d95c4ef0ef1f78782a753091e2521e0))
* **kiosk,server-app:** Auto-Adjust Weights and AUTO routine weight ([#75](https://github.com/brombomb/swonal-ui/issues/75)) ([86d641c](https://github.com/brombomb/swonal-ui/commit/86d641c94ba2a7e86b448a7595ef2c8b0f506ad1))
* **kiosk:** new History screen shell behind a "Try new History" switch ([#134](https://github.com/brombomb/swonal-ui/issues/134)) ([453f682](https://github.com/brombomb/swonal-ui/commit/453f68218173de8264d8201b4bda04cc7189a53f))
* **server-app:** MCP get_workout_history with new records, next-weight hint and effort ([#151](https://github.com/brombomb/swonal-ui/issues/151)) ([f3e9b0f](https://github.com/brombomb/swonal-ui/commit/f3e9b0f71d6de5556af349a6cff334265ae7924c))


### Bug Fixes

* **catalog:** seven moves use the attachment a Tonal uses; add Barbell Bench Press ([#152](https://github.com/brombomb/swonal-ui/issues/152)) ([b05722a](https://github.com/brombomb/swonal-ui/commit/b05722a09b63dedc393a8b7ee0b1500900e3b7b7))
* **ci:** trigger PR auto-labeler via workflow_run instead of pull_request_target ([b04af6c](https://github.com/brombomb/swonal-ui/commit/b04af6cb6c0cdaefb9613c9c7b795070f76b52ec))
* **server-app:** lower the companion's base weight for Smart Flex too ([#154](https://github.com/brombomb/swonal-ui/issues/154)) ([d0f3d91](https://github.com/brombomb/swonal-ui/commit/d0f3d91d4a811d0c5083aa6abd71f803d81dff8f))

## [2.14.0](https://github.com/brombomb/swonal-ui/compare/v2.13.0...v2.14.0) (2026-12-05)


### New Features

* **kiosk:** remember each lifter's settings per exercise ([#74](https://github.com/brombomb/swonal-ui/issues/74)) ([d79edc1](https://github.com/brombomb/swonal-ui/commit/d79edc1268a20f5af8bb2b58f661c1b7cdaf9858))

## [2.13.0](https://github.com/brombomb/swonal-ui/compare/v2.12.3...v2.13.0) (2026-12-05)


### New Features

* **kiosk,server:** never switch or change the motor under load from another client ([#73](https://github.com/brombomb/swonal-ui/issues/73)) ([149682f](https://github.com/brombomb/swonal-ui/commit/149682f6cf2258cbcd2b9f9c0cb161d0a0a57e3e))

## [2.12.3](https://github.com/brombomb/swonal-ui/compare/v2.12.2...v2.12.3) (2026-12-02)


### Bug Fixes

* **daemon:** follow-ups from [#94](https://github.com/brombomb/swonal-ui/issues/94)'s last review rounds ([#125](https://github.com/brombomb/swonal-ui/issues/125)) ([046bf5b](https://github.com/brombomb/swonal-ui/commit/046bf5b04e37f229eefd8b348d51d0f39ae152ec))

## [2.12.2](https://github.com/brombomb/swonal-ui/compare/v2.12.1...v2.12.2) (2026-12-01)


### Bug Fixes

* **kiosk,server-app:** rep-prompt follow-ups from [#56](https://github.com/brombomb/swonal-ui/issues/56)'s last review round ([#95](https://github.com/brombomb/swonal-ui/issues/95)) ([93db818](https://github.com/brombomb/swonal-ui/commit/93db8181337e57bc163cce60dc7ad396fc8fd1ea))

## [2.12.1](https://github.com/brombomb/swonal-ui/compare/v2.12.0...v2.12.1) (2026-12-01)


### Bug Fixes

* **daemon:** disengage and confirm before leaving FAULT or opening the motor link ([#94](https://github.com/brombomb/swonal-ui/issues/94)) ([aa45f21](https://github.com/brombomb/swonal-ui/commit/aa45f21ee725a4312135766d949a90271de50e8b))

## [2.12.0](https://github.com/brombomb/swonal-ui/compare/v2.11.0...v2.12.0) (2026-12-01)


### New Features

* **catalog:** 95 more built-in exercises ([#116](https://github.com/brombomb/swonal-ui/issues/116)) ([8790311](https://github.com/brombomb/swonal-ui/commit/8790311d4d1d22181abe8eb07d50d2bf02df3f12))
* **kiosk:** optional per-profile Auto-Complete Set timer ([#58](https://github.com/brombomb/swonal-ui/issues/58)) ([ce73900](https://github.com/brombomb/swonal-ui/commit/ce739009c223e168d2eccb271bbb96f9e8db818b))


### Bug Fixes

* **daemon:** reconnect follow-ups from [#21](https://github.com/brombomb/swonal-ui/issues/21)'s last review round ([#87](https://github.com/brombomb/swonal-ui/issues/87)) ([fb89927](https://github.com/brombomb/swonal-ui/commit/fb89927a52ba61fc63aa46db1e6d2d42f773196a))

## [2.11.0](https://github.com/brombomb/swonal-ui/compare/v2.10.0...v2.11.0) (2026-12-01)


### New Features

* muscle groups, sides, place and tracking for exercises (part 3 of 3 for [#30](https://github.com/brombomb/swonal-ui/issues/30)) ([#111](https://github.com/brombomb/swonal-ui/issues/111)) ([53b312d](https://github.com/brombomb/swonal-ui/commit/53b312d951423976d43095c41f734786aa5eb776))


### Bug Fixes

* **android-kiosk:** warn that Restart retracts the cables; say what Shut Down really turns off ([#113](https://github.com/brombomb/swonal-ui/issues/113)) ([fe1b60f](https://github.com/brombomb/swonal-ui/commit/fe1b60f537dfe84b2b765527b05c7249ca9cde33))
* **kiosk:** reconnect to the daemon after a handshake fails fast ([#112](https://github.com/brombomb/swonal-ui/issues/112)) ([5977577](https://github.com/brombomb/swonal-ui/commit/59775776d4db08deef4cdfb4e187991a4e48b635))

## [2.10.0](https://github.com/brombomb/swonal-ui/compare/v2.9.0...v2.10.0) (2026-12-01)


### New Features

* **kiosk,docs:** add safety & liability disclaimer and first-launch acknowledgment ([#110](https://github.com/brombomb/swonal-ui/issues/110)) ([a59f5a5](https://github.com/brombomb/swonal-ui/commit/a59f5a5fa249a056df81b224f4fd458cc35e3855))

## [2.9.0](https://github.com/brombomb/swonal-ui/compare/v2.8.0...v2.9.0) (2026-12-01)


### New Features

* built-in exercises follow the catalog on every start (part 2 of 3 for [#30](https://github.com/brombomb/swonal-ui/issues/30)) ([#101](https://github.com/brombomb/swonal-ui/issues/101)) ([83144b1](https://github.com/brombomb/swonal-ui/commit/83144b100a63740fb6b563fb0c37233309e88eb5))


### Bug Fixes

* **kiosk:** keep the newer edit, deletion and unsynced flag when an exercise id remap meets an existing row ([#104](https://github.com/brombomb/swonal-ui/issues/104)) ([48d3d10](https://github.com/brombomb/swonal-ui/commit/48d3d10948e2cd2d8222bc75fd79c37ea7ee07c9))

## [2.8.0](https://github.com/brombomb/swonal-ui/compare/v2.7.1...v2.8.0) (2026-11-30)


### New Features

* **daemon:** refuse flagged app loads while the weight is engaged ([#78](https://github.com/brombomb/swonal-ui/issues/78)) ([955540f](https://github.com/brombomb/swonal-ui/commit/955540fe471c23f09d4b94141cc874c5708e21f5))

## [2.7.1](https://github.com/brombomb/swonal-ui/compare/v2.7.0...v2.7.1) (2026-11-30)


### Bug Fixes

* **server-app:** run the daily backup after restarts, not only 24 h after start ([#98](https://github.com/brombomb/swonal-ui/issues/98)) ([d75c073](https://github.com/brombomb/swonal-ui/commit/d75c073c79e19102e7ce539430ed8f83ef2a43c2))

## [2.7.0](https://github.com/brombomb/swonal-ui/compare/v2.6.1...v2.7.0) (2026-11-30)


### New Features

* **kiosk:** arm-setup diagram replaces the H/R/A target box ([#89](https://github.com/brombomb/swonal-ui/issues/89)) ([2a0740b](https://github.com/brombomb/swonal-ui/commit/2a0740b6c8883ca85f7f114882c0b0dcf6af7ab7))
* one exercise catalog file for the server and the kiosk (part 1 of 3 for [#30](https://github.com/brombomb/swonal-ui/issues/30)) ([#67](https://github.com/brombomb/swonal-ui/issues/67)) ([ccfa9aa](https://github.com/brombomb/swonal-ui/commit/ccfa9aae1ec5fef397bf6b68f5766c8532686079))
* **routines:** pick the accessory per exercise and set a default per lifter ([#31](https://github.com/brombomb/swonal-ui/issues/31)) ([7e6e71c](https://github.com/brombomb/swonal-ui/commit/7e6e71c205cf4295771bcabbc53c00137f967700))
* the kiosk's dial and steppers use the daemon's configured weight range ([#91](https://github.com/brombomb/swonal-ui/issues/91)) ([8b79806](https://github.com/brombomb/swonal-ui/commit/8b79806cf9f7023edc66a5e099630e1cb2ae7dc0))


### Bug Fixes

* **kiosk,server-app:** send the companion's weight profile in lower case, allow smart_flex ([#92](https://github.com/brombomb/swonal-ui/issues/92)) ([239f0ff](https://github.com/brombomb/swonal-ui/commit/239f0ffedfb7d1273102887bbdde5e6417f4b4e6))
* **server-app:** reject invalid Nostr relay lists instead of falling back to public relays ([#88](https://github.com/brombomb/swonal-ui/issues/88)) ([74c81ac](https://github.com/brombomb/swonal-ui/commit/74c81acd8b9225607c61bd322f445e621fecd782))

## [2.6.1](https://github.com/brombomb/swonal-ui/compare/v2.6.0...v2.6.1) (2026-11-30)


### Bug Fixes

* **daemon:** pair the expect_accessory reply with its own save result ([#84](https://github.com/brombomb/swonal-ui/issues/84)) ([b6fc9ac](https://github.com/brombomb/swonal-ui/commit/b6fc9ac78a3b2c0583c953f5018f9f2a0f3edb28))
* **kiosk:** wait for the stock motor handoff ([#86](https://github.com/brombomb/swonal-ui/issues/86)) ([1c48b32](https://github.com/brombomb/swonal-ui/commit/1c48b323fb7aa4020f1982e83fc9f5588518acb0))

## [2.6.0](https://github.com/brombomb/swonal-ui/compare/v2.5.0...v2.6.0) (2026-11-29)


### New Features

* **android-kiosk:** add Sleep, Restart and Shut Down to Quick Preferences ([b21b1bd](https://github.com/brombomb/swonal-ui/commit/b21b1bd9bf39cb25aaede530961f1046abce6d5c))
* **daemon:** hold button engages while the app owes an attachment ([#80](https://github.com/brombomb/swonal-ui/issues/80)) ([d8bbabc](https://github.com/brombomb/swonal-ui/commit/d8bbabcb6800f205eeaf1eb91917de43e565d3de))


### Bug Fixes

* **kiosk,server-app:** log the counted reps after weight off, ask when none were counted ([#56](https://github.com/brombomb/swonal-ui/issues/56)) ([b47ce7c](https://github.com/brombomb/swonal-ui/commit/b47ce7c4a1c5f1d32a2399b18eae5fe2a02da121))

## [2.5.0](https://github.com/brombomb/swonal-ui/compare/v2.4.2...v2.5.0) (2026-11-29)


### New Features

* support ankle straps as an accessory (ANKLE_STRAPS) ([#65](https://github.com/brombomb/swonal-ui/issues/65)) ([7128983](https://github.com/brombomb/swonal-ui/commit/7128983fcf3c8d13fb893ef5f69bbf01214d76e2))


### Bug Fixes

* **kiosk:** name the daemon's boot scripts in the back-to-stock notices ([#66](https://github.com/brombomb/swonal-ui/issues/66)) ([31a802b](https://github.com/brombomb/swonal-ui/commit/31a802bad80aaf22a3e534c74dfe7986b31607ef))

## [2.4.2](https://github.com/brombomb/swonal-ui/compare/v2.4.1...v2.4.2) (2026-11-29)


### Bug Fixes

* **daemon:** reconnect to the motor board after its USB link resets ([#21](https://github.com/brombomb/swonal-ui/issues/21)) ([2f9e32b](https://github.com/brombomb/swonal-ui/commit/2f9e32bc70eab0c71a19f91f1c478219b6c3c4e0))
* **kiosk,server-app:** follow-ups to [#17](https://github.com/brombomb/swonal-ui/issues/17) from its last review ([#68](https://github.com/brombomb/swonal-ui/issues/68)) ([932f06c](https://github.com/brombomb/swonal-ui/commit/932f06c2fdacb3fad7aa434ccb18e8f533adc142))

## [2.4.1](https://github.com/brombomb/swonal-ui/compare/v2.4.0...v2.4.1) (2026-11-28)


### Bug Fixes

* **server-app,kiosk:** reject routines that reference unknown exercises ([#17](https://github.com/brombomb/swonal-ui/issues/17)) ([afdf831](https://github.com/brombomb/swonal-ui/commit/afdf831246175eec96eac12c202cb2ef2adbadc8))

## [2.4.0](https://github.com/brombomb/swonal-ui/compare/v2.3.6...v2.4.0) (2026-11-28)


### New Features

* **kiosk,server:** main-screen dynamic mode % extra-load controls ([#38](https://github.com/brombomb/swonal-ui/issues/38)) ([8a7fa1d](https://github.com/brombomb/swonal-ui/commit/8a7fa1d8f9eb3f914f321d1f043201c453e9ca34))


### Bug Fixes

* **kiosk:** only take over the motor at boot when the swonal daemon is installed ([#57](https://github.com/brombomb/swonal-ui/issues/57)) ([9279896](https://github.com/brombomb/swonal-ui/commit/9279896e7b1343896a5e2e3338c12f63811fac61))
* **server-app,kiosk:** refuse to delete an exercise that a saved routine uses ([#19](https://github.com/brombomb/swonal-ui/issues/19)) ([3fb7b44](https://github.com/brombomb/swonal-ui/commit/3fb7b44377bfc4ecf3052caf249c545a571f357e))

## [2.3.6](https://github.com/brombomb/swonal-ui/compare/v2.3.5...v2.3.6) (2026-11-28)


### Bug Fixes

* **kiosk:** clear exercise notes on PATCH like server-app ([#55](https://github.com/brombomb/swonal-ui/issues/55)) ([3651fa7](https://github.com/brombomb/swonal-ui/commit/3651fa79b9ac419f1c14653f0704a1f6088bb20c))

## [2.3.5](https://github.com/brombomb/swonal-ui/compare/v2.3.4...v2.3.5) (2026-11-28)


### Bug Fixes

* **kiosk:** show a library tile that sits alone on its row ([#51](https://github.com/brombomb/swonal-ui/issues/51)) ([e884161](https://github.com/brombomb/swonal-ui/commit/e884161b9e0a2eaac89dcd44934ac274434bd00e))

## [2.3.4](https://github.com/brombomb/swonal-ui/compare/v2.3.3...v2.3.4) (2026-11-28)


### Bug Fixes

* **server-app:** keep relays saved before the Nostr identity is created ([#59](https://github.com/brombomb/swonal-ui/issues/59)) ([2f33f3e](https://github.com/brombomb/swonal-ui/commit/2f33f3e79a1f98edb2584e26c2bcadb5da7cda0c))

## [2.3.3](https://github.com/brombomb/swonal-ui/compare/v2.3.2...v2.3.3) (2026-11-28)


### Bug Fixes

* **server-app,kiosk:** a set with 0 completed reps never becomes a PR ([#18](https://github.com/brombomb/swonal-ui/issues/18)) ([08d8959](https://github.com/brombomb/swonal-ui/commit/08d8959324c4aaf39373bb7da7086107209238fa))

## [2.3.2](https://github.com/brombomb/swonal-ui/compare/v2.3.1...v2.3.2) (2026-11-28)


### Bug Fixes

* **daemon,server-app,kiosk:** real Tonal V1 arm-position scales, allowed position sets, one-arm alignment ([#25](https://github.com/brombomb/swonal-ui/issues/25)) ([c4783ad](https://github.com/brombomb/swonal-ui/commit/c4783ad893f1ea460f989a43c82451ff053305d7))

## [2.3.1](https://github.com/brombomb/swonal-ui/compare/v2.3.0...v2.3.1) (2026-11-28)


### Bug Fixes

* **scripts:** make ci-local.sh run the same checks as CI ([#44](https://github.com/brombomb/swonal-ui/issues/44)) ([7109ad0](https://github.com/brombomb/swonal-ui/commit/7109ad07e48257ced06e566bd8cc131887154df1))

## [2.3.0](https://github.com/brombomb/swonal-ui/compare/v2.2.0...v2.3.0) (2026-11-28)


### New Features

* **android:** optional screen sleep after inactivity ([#26](https://github.com/brombomb/swonal-ui/issues/26)) ([62fa37f](https://github.com/brombomb/swonal-ui/commit/62fa37f0495ef2772cf87dcc4b07fb2492348f29))
* **routines:** add Copy Block to the Kiosk and Companion routine builders ([#27](https://github.com/brombomb/swonal-ui/issues/27)) ([8d5604e](https://github.com/brombomb/swonal-ui/commit/8d5604eb1d0c267eeb6a7400014a8f0b7c990704))


### Bug Fixes

* **android:** only highlight the selected attachment button ([#28](https://github.com/brombomb/swonal-ui/issues/28)) ([60c2c24](https://github.com/brombomb/swonal-ui/commit/60c2c249451d9e480d5b51254e3002bc1a5b5402))

## [2.2.0](https://github.com/brombomb/swonal-ui/compare/v2.1.4...v2.2.0) (2026-11-28)


### New Features

* **android:** add an X close button to the routine builder's Select Exercise picker ([#29](https://github.com/brombomb/swonal-ui/issues/29)) ([0f86f43](https://github.com/brombomb/swonal-ui/commit/0f86f43349d6975a3a9a820be74c2bed55e3fd43))


### Bug Fixes

* **daemon:** arm buttons never toggle weight, both handle buttons do; disengage uncommanded hardware engage ([#20](https://github.com/brombomb/swonal-ui/issues/20)) ([3041789](https://github.com/brombomb/swonal-ui/commit/3041789306d560b6f071bc8099482268b3978d9b))
* **daemon:** start the target weight at the configured minimum, not 45 lb ([#23](https://github.com/brombomb/swonal-ui/issues/23)) ([0758304](https://github.com/brombomb/swonal-ui/commit/075830407e5689c1dd97fc43800d80f57583efbb))

## [2.1.4](https://github.com/brombomb/swonal-ui/compare/v2.1.3...v2.1.4) (2026-11-28)


### Bug Fixes

* **server-app:** save exercise notes on create and update ([95b7060](https://github.com/brombomb/swonal-ui/commit/95b70600fba52cacea33d81f5aa438d6e750954d))

## [2.1.3](https://github.com/brombomb/swonal-ui/compare/v2.1.2...v2.1.3) (2026-11-28)


### Bug Fixes

* **daemon,installer:** load config.yaml on Termux and warn when the motor is LAN-exposed ([4cc67f6](https://github.com/brombomb/swonal-ui/commit/4cc67f69aa340f89221b2db4978651081c4dbd80))
* **server-app:** run the seed script entry only when invoked directly ([36a9ebc](https://github.com/brombomb/swonal-ui/commit/36a9ebca0b1a2fc55a96c82cc120353e1709d301))

## [2.1.2](https://github.com/brombomb/swonal-ui/compare/v2.1.1...v2.1.2) (2026-11-26)


### Bug Fixes

* **installer:** replace /system/etc bind-mount with systemless Magisk DNS module to prevent SELinux Wi-Fi firmware denial ([#13](https://github.com/brombomb/swonal-ui/issues/13)) ([3df0c88](https://github.com/brombomb/swonal-ui/commit/3df0c885db13ac3bfdd13c46998078c5a45a6d10))

## [2.1.1](https://github.com/brombomb/swonal-ui/compare/v2.1.0...v2.1.1) (2026-11-26)


### Bug Fixes

* **server-app:** skip outbound Nostr relay sync in tests and bind ws to SimplePool module ([920188a](https://github.com/brombomb/swonal-ui/commit/920188a96330945ab92b906666cac6bc37679333))

## [2.1.0](https://github.com/brombomb/swonal-ui/compare/v2.0.2...v2.1.0) (2026-11-26)


### New Features

* add Smart Flex resistance mode across daemon, Kiosk, Companion, and MCP ([d9ca6d1](https://github.com/brombomb/swonal-ui/commit/d9ca6d1cb5d93db835b7faf4ef1c2510550bc856))
* **android:** add native History, Application Settings, and Admin screens (zero GeckoView warmup) ([ca636ab](https://github.com/brombomb/swonal-ui/commit/ca636ab6d9151323373e72dac96e83410043cf77))
* **kiosk:** add offline Vosk STT and opt-in on-device HTTPS (:53443) ([c471faf](https://github.com/brombomb/swonal-ui/commit/c471faffa2715374a60225c8b41914b1c8f01327))
* **kiosk:** bundle offline Vosk voice model in APK and make local motor daemon read-only ([50ae603](https://github.com/brombomb/swonal-ui/commit/50ae603be711a358fde1026aec76935ad80c3fd5))
* **kiosk:** convert History, App Settings, and Admin into full-screen native pages ([7e919b6](https://github.com/brombomb/swonal-ui/commit/7e919b62f6da74f67e4fb94f554db33f94e88bac))
* **kiosk:** embed profile prefs, diagnostics, sync, catalog, bug report & release check in full-page settings ([8c798f4](https://github.com/brombomb/swonal-ui/commit/8c798f42ef7f971866c9d68bfe870560b0131e49))
* **mcp:** add Streamable HTTP (2025-03-26) transport at /mcp alongside /mcp/sse ([7e76913](https://github.com/brombomb/swonal-ui/commit/7e76913c9e8870fd299ce6596992a94d065e36eb))


### Bug Fixes

* **ci,kiosk:** deduplicate release Discord webhooks and add GeckoView PromptDelegate for alert/confirm ([6f828d3](https://github.com/brombomb/swonal-ui/commit/6f828d3c811dc9f0cf12f13958792a0b014c01a1))
* **daemon:** allow safe Stock Tonal handoff when weight is off on stale serial FD and ensure overlay permission ([9564993](https://github.com/brombomb/swonal-ui/commit/95649930f78a20b3fa400ab9dbba37fb15ab0e46))
* **kiosk:** auto-normalize sync URL scheme and save SERVER_SYNC before Sync Now / Pull ([568b5ef](https://github.com/brombomb/swonal-ui/commit/568b5ef021397566598b61b189a262421afb2cab))
* **kiosk:** eliminate Light/Dark bottom-corner border artifacts, add fixed-height mode helper text, and keep Voice label static ([f67b5d5](https://github.com/brombomb/swonal-ui/commit/f67b5d54fe4e7bc417b0914252cc912b797a09df))
* **kiosk:** fix Swocial detach crash & immersive nav bar; add MCP info, HA/URL override, passcode lock, catalog search, and History streak/weekly volume ([bddf8e0](https://github.com/brombomb/swonal-ui/commit/bddf8e08736584fb115f6b2c55fad0b367240f1e))
* **kiosk:** green Voice On / muted mic icon when off, and launch Return-to-Swonal overlay on Stock Tonal switch ([1de6d1d](https://github.com/brombomb/swonal-ui/commit/1de6d1d8bc5ee0bc5e3e3f8959a2ee0d2d405416))
* **kiosk:** live-refresh Light/Dark theme canvas in AppSettingsDialog and restore Exercise Media URL editor ([4d160da](https://github.com/brombomb/swonal-ui/commit/4d160da8a5df8b5319a4944390074cf2acc08178))
* **kiosk:** remove API-23 translucent card elevation shadows, reorder mode pills, drop (+25%) badge & 'digital' ([3e06a98](https://github.com/brombomb/swonal-ui/commit/3e06a98c126565ae929dc0ba3dc1b6f8d984bf98))

## [2.0.2](https://github.com/brombomb/swonal-ui/compare/v2.0.1...v2.0.2) (2026-11-26)


### Bug Fixes

* **kiosk,scripts:** avoid Android 6 FileProvider fallback in updater, harden Magisk grant, and fix scrcpy auto-detect ([84f55b7](https://github.com/brombomb/swonal-ui/commit/84f55b7b9328a0bbb738ee88efd1706b685f6a97))
* **kiosk:** sync daemonConnected when local daemon connects to eliminate startup OFFLINE race ([45b2c8b](https://github.com/brombomb/swonal-ui/commit/45b2c8b24ec704c8c8e4ade74bcbcdbfc75dff15))

## [2.0.1](https://github.com/brombomb/swonal-ui/compare/v2.0.0...v2.0.1) (2026-11-26)


### Bug Fixes

* **daemon,installer:** support Termux Android 6 Python 3.8 and vendor patched swolectl ([#5](https://github.com/brombomb/swonal-ui/issues/5)) ([fb4c999](https://github.com/brombomb/swonal-ui/commit/fb4c999380903adb87fcf9d56456d584ec0a0414))

## [1.2.0](https://github.com/brombomb/swonal-ui/compare/v1.1.1...v1.2.0) (2026-11-23)


### New Features

* **android:** add in-app auto-updater with human-readable changelog ([#1](https://github.com/brombomb/swonal-ui/issues/1)) ([2bcca57](https://github.com/brombomb/swonal-ui/commit/2bcca574faf6eec8a97aa02ab3a693fd0bbaffff))

## [v1.2.0] - 2026-11-23
- **In-App Auto-Updater**: Automatically checks for new Swonal releases on startup and installs updates silently with a 1-tap root installer (blocked while weight is engaged for safety).
- **Human-Readable What's New**: View a concise changelog right on the Tonal screen before installing an update, or check anytime from Settings / Diagnostics.

## [v1.1.1] - 2026-11-22
- **Generic First-Run Defaults**: Removed personal host defaults from pre-built APKs and installer scripts for smooth first-time setup.
- **Hardened Docker Compose**: Closed unused ingress ports and bound mock daemon to loopback.
- **Safety & Security Docs**: Added motor safety warning, bug report template, and security reporting policy.

## [v1.1.0] - 2026-11-22
- **Routine Schedules**: Assign days of the week (`S M T W T F S`) to saved routines and launch today's workout in 1 tap from the main screen.
- **Free Lift Randomizer**: Tap the new dice (`🎲`) button in the Free Lift Catalog to pick a random movement.
- **Live Arm Sensors & Smart Handle Buttons**: Accurate Tonal V1 Height (`H 1–12`), Rotation (`R 1–3`), and Angle (`A 1–5`) tracking with color-coded Target / Left / Right rows, plus Smart Handle button weight toggle (`0x2003`).
- **Enhanced Motor Safety**: Automatic weight shutoff when switching workouts, on app disconnect, or after 45 seconds of cable inactivity, plus serialized motor commands and security hardening.
- **Compact Bottom Bar**: Hid the Spotify player for now while keeping the Tonal device volume slider front and center.

## [v1.0.0] - 2026-11-20
- Initial public release of `swonal-ui` for rooted Tonal V1 hardware.
