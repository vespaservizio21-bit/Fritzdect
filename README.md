# Watch Photo Test 0.3
Android 11+, target 35, separate applicationId de.thomas.watchphototest.v3 so 0.2 remains installed even with different debug signing keys. No internet, Bluetooth, SMS or FRITZ permission. Android 16 hardware test pending.

## Test order
1. Pair the GT 5 Pro in Gadgetbridge. Enable Intent API debug commands only during direct tests; send direct text (verified by user in v0.2). Do not answer the synthetic SMS test: this is not our app's callback.
2. Allow Watch Photo Test 0.3 in Android notifications and Gadgetbridge's per-app list. Enable forwarding when the phone screen is on, or use the default 5-second delayed posting and lock the phone. Check device-specific notification pictures option if present.
3. Generate safe test image, 128 px, PNG; tap Foto als Android-Nachricht (BigPicture). This uses the notification listener's own bitmap cache, not READ_MEDIA_IMAGES. Wait for the watch; do not delete the notification yet.
4. Tap Foto als Chat-Nachricht (privater URI). Uses MessagingStyle.Message.setData with private read-only content URI and explicit grant to selected Gadgetbridge package. No _data filepath, allowing Gadgetbridge's openInputStream fallback. Repeat JPEG / 240 px if needed. Images private until notification/URI access is granted; delete test messages after test to revoke grants and delete private copies.
5. Tap ANTWORT-TEST, wait for the watch, then enter TEST or emoji on the watch (do not reply on phone simultaneously). Check answers log in app. Android replies on phone also invoke the same callback, so provenance is not inferred. No real SMS or action is sent.
6. If needed, direct MediaStore path test remains available (explicit consent, image copy shared with apps with media access). Delete exported test images using app (0.2 exports must be removed from 0.2). Debug commands off after test.

## Source findings (verified mirror commit 4ef13c310cbc5b1879d10f55a758df4058683fc7, zoop-dev/pulse; device firmware not verified)
- IntentApiReceiver creates debug notification, accepts picturePath string; GENERIC_SMS adds TYPE_SYNTHETIC_REPLY_PHONENR, not an app PendingIntent. Don't attempt SMS replies.
- NotificationListener.dissectNotificationTo saves EXTRA_PICTURE bitmap to its own notification cache. For MessagingStyle data it queries _data, then opens and caches URI if no path is returned. Normal notifications register wearable/custom reply actions and map their handles to PendingIntent and RemoteInput.
- SendNotificationRequest only attaches pictureName if supportsNotificationPicture(), picturePath nonempty and PREF_NOTIFICATION_PICTURES_ENABLE true. A successful direct text notification alone doesn't prove these.
- HuaweiDataSyncNotificationPictures stores filename/path mapping, receives event 800100023 with picInfo (dimensions), picRequest, picResult. On request it decodes file and transforms it into the device's packed bitmap format, then uploads. PNG and JPEG here are input formats; no separate manual conversion to Huawei .bin necessary.
- HuaweiNotificationsManager looks up generic replies by notification key, then passes the action handle to Gadgetbridge. SMS reply uses phone number instead.
- See Gadgetbridge log for HuaweiDataNotificationPictures, picInfo, picRequest, Send data, prepareImageToSend Exception, handlePicResult and custom/wearable action, KEY, Text, ACTION_REPLY. Missing picRequest can mean unsupported feature or disabled setting; cannot diagnose without log. picResult success confirms protocol response, not screen visibility.

Source: https://gadgetbridge.org/basics/topics/huawei-honor/ and https://github.com/zoop-dev/pulse/tree/4ef13c310cbc5b1879d10f55a758df4058683fc7 .
Build: GitHub Actions on push, signed debug APK artifact. Actual firmware support and Android 16 behavior must be tested on-device.
