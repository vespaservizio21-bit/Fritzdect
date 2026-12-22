# Watch Photo Test 0.4 — Android 16 / Huawei GT 5 Pro

Separate app, no new Bluetooth connection, no SMS or INTERNET permission. The existing FritzWatchBridge and Spotify branches are untouched. FRITZ command simulation ONLY; no actual outlet switching.

## Log diagnosis (22 Dec 2026)
- 18:51:57: watch sent `picRequest` for `pic22.bin` (event 800100023). The direct notification route including picture advertisement works. `BitmapFactory.decodeFile` returned null (path inaccessible, stale or not decodable); the subsequent width read and upload buffer construction both threw. The test app indicated READ_MEDIA_IMAGES not granted, which is a strong clue, not definitive proof.
- 18:54:50: Huawei reply packet tag 1 = 01 (SMS reply), tag 4 = empty, text = " ein". Direct test passed phoneNumber="" and uses synthetic SMS action; no real callback. Stock HuaweiNotificationsManager intentionally ignores empty keys. No SMS sending or empty-key routing added.
- No NotificationListener callbacks in the log during 18:51–18:54; the regular Android notification path is not yet demonstrated. First verify Android notification listener permission/service and allow the new v4 app in the Gadgetbridge app list. No conclusions about watch rendering from a sent Android intent.
- Source checked at mirror commit 4ef13c310cbc5b1879d10f55a758df4058683fc7; installed Gadgetbridge reports 2026.11.1-0a56a2c2a2, so the exact installed source isn't confirmed. See separate `docs/gadgetbridge-followup.md`.

## Test order
1. Keep current Gadgetbridge and previous apps installed. Open 0.4; check permissions, enable notification access for Gadgetbridge if necessary, enable Android notifications for 0.4 and allow 0.4 in Gadgetbridge. Enable forwarding while screen on or use delayed test and lock phone.
2. **Text als Android-Nachricht** first. Confirm the app reports Android active notification KEY, and confirm the watch actually displays it. If no watch notification, send the new log before continuing. Restart Gadgetbridge or toggle notification access off/on if needed (this briefly interrupts notifications).
3. Generate synthetic image, 128 px, JPEG (default), **Foto als Chat-Nachricht (privater URI)**. App checks its own decode, grants targeted read permission, and records query/openFile caller packages. In Bildzugriff-Protokoll distinguish own app read from Gadgetbridge read. No general media access needed. If desired repeat PNG.
4. **Foto als Android-Nachricht** (BigPicture). App checks EXTRA_PICTURE Bitmap and posts fresh tagged notification. Gadgetbridge should make its own cache copy. Wait for picResult and watch display. Avoid deleting test messages before image transfer.
5. **ANTWORT-TEST**. Type TEST in the watch; app's reply log is the only confirmation of the callback (Android phone replies use same callback). Do not answer synthetic SMS test. Huawei generic replies need the real NotificationListener key.
6. **FRITZ SIMULATION**. Type exact displayed command, e.g. FRITZ 123456 EIN using actual code. Code bound to callback, current token, five-minute expiry; one-shot pending intent. Wrong code, plain EIN, unrelated or expired notification cannot be accepted by simulation. Even valid commands never switch anything. Test only after step 5.
7. Optional old direct image export path for comparison; requires readable file, not just URI grant. Never put content:// into picturePath: stock Gadgetbridge calls decodeFile, not ContentResolver. It may still fail. Delete test photos and messages after testing, revoke debug permission.
8. Build via workflow; 0.4 is separate package, install alongside old APK; no watch pairing changes. Actual device behavior remains untested.

## Implementation
- unique notification tag, real Android key printed after notify; high priority; target SDK 35 tested by user on Android 16 in prior version, not a guarantee of compatibility.
- read-only content provider with no filesystem path, null _data explicitly triggers the Gadgetbridge cache fallback, audit of caller query/open.
- existing direct text and image, synthetic photo, sizes, PNG/JPEG, housekeeping retained.
- non-exported reply receiver, unique one-shot PendingIntent, no SMS/Internet permission. Phone or watch source cannot be distinguished solely via Android callback. For actual FRITZ integration require a separately authorized harmless load test and preserve existing opt-in live controls.
- GitHub Actions runs JUnit command-validation tests, assembles and verifies signed debug APK.

Source references: https://github.com/zoop-dev/pulse/tree/4ef13c310cbc5b1879d10f55a758df4058683fc7 ; https://gadgetbridge.org/basics/topics/huawei-honor/
