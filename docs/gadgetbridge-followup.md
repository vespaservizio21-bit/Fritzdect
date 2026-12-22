# Separate Gadgetbridge follow-up (not installed)

Source inspected: [mirror commit 4ef13c310cbc5b1879d10f55a758df4058683fc7](https://github.com/zoop-dev/pulse/tree/4ef13c310cbc5b1879d10f55a758df4058683fc7). User's installed build reports 2026.11.1-0a56a2c2a2. Exact source revision has not been verified.

## Minimal defensive patch
In `HuaweiDataSyncNotificationPictures.prepareImageToSend`, check whether picturePath is empty before decodeFile and whether decoded Bitmap is null before scaleBitmapToSize. Return null and log a descriptive warning (no actual private path). In sendFeaturesFile, if data == null || data.length == 0, return before setting upload info or constructing UploadDataBuffer; do not claim success. This prevents the two exceptions but does NOT grant Android media access. A separate experimental patch is included, not applied to stock Gadgetbridge. It needs testing against matching upstream and firmware.

For notification URI links, ordinary NotificationListener already has the desired path: copy image data via ContentResolver.openInputStream to Gadgetbridge-owned notificationPictureCacheDirectory. Harden this in a future fork: prefer granted URI stream over _data, verify successful decode/write, bound size, handle expired grants and failed cache writes; never blindly decode caller supplied files. Do not accept unauthenticated arbitrary content URIs or mutable callbacks through debug Intents.

## Replies
Hardware packet at 18:54:50 is type 1, empty tag 4 (SMS reply phone number), text " ein". Do not map empty key to the newest message; this can misroute ordinary notifications and activate an outlet. Do not fabricate phone numbers (SMS routing). Use genuine notification listener callback, type 2 lookup of exact getNotificationKey, and an action handle bound to the posted RemoteInput. Test regular notification first; if firmware still returns type 1/empty key for ordinary non-SMS notification, log and reject it. A future explicit integration would need provable per-message routing and authenticated caller with no SMS fallback; never silently enable live FRITZ switching.

## Deployment
Stock Gadgetbridge is not changed. Do not uninstall/re-pair; a fork's signing key differs and migration may lose configuration. Only build/install separate fork after validating stock path and confirming exact source/version, app ID/isolation and data backup. Preserve Spotify/FRITZ branches. No logs, keys or credentials are committed.
