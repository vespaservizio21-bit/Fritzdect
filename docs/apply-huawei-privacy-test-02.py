#!/usr/bin/env python3
"""Create a deliberately limited Huawei photo/reply experiment from the audited Test 01 source.
No changes to the normal FritzWatchBridge, Spotify or upstream installation.
"""
from pathlib import Path
import re, sys
root = Path(sys.argv[1])
app = root / "app"
manifest = app / "src/main/AndroidManifest.xml"
s = manifest.read_text()
# These operations are unrelated to the picture and synthetic-reply experiment.
names = ["android.permission."+x for x in (
    "RECEIVE_SMS", "SEND_SMS", "READ_SMS", "READ_CALL_LOG", "WRITE_CALL_LOG",
    "READ_PHONE_STATE", "READ_PHONE_NUMBERS", "PROCESS_OUTGOING_CALLS",
    "CALL_PHONE", "ANSWER_PHONE_CALLS", "READ_CONTACTS", "WRITE_CONTACTS",
    "READ_CALENDAR", "WRITE_CALENDAR", "SYSTEM_ALERT_WINDOW", "CAMERA",
    "ACCESS_BACKGROUND_LOCATION", "USE_FULL_SCREEN_INTENT",
)] + ["com.termux.permission.RUN_COMMAND", "nodomain.freeyourgadget.internethelper.INTERNET"]
for name in names:
    p = r'<uses-permission\s+android:name="' + re.escape(name) + r'"[^>]*/>'
    replacement = '<uses-permission android:name="' + name + '" tools:node="remove" />'
    s, n = re.subn(p, replacement, s)
    if n == 0:
        s = s.replace("</manifest>", "    "+replacement+"\n</manifest>")
manifest.write_text(s)
gradle = app / "build.gradle.kts"
s = gradle.read_text()
assert 'versionCode = 259' in s and '2026.12.0-huaweitest01' in s
s = s.replace('versionCode = 259', 'versionCode = 260').replace('2026.12.0-huaweitest01', '2026.12.0-huaweitest02-privacy')
assert 'buildTypes {' in s
# Keep the debug variant for unit-test compatibility, but disable Android debugger access.
s = s.replace('buildTypes {', 'buildTypes {\n        getByName("debug") { isDebuggable = false }', 1)
gradle.write_text(s)
strings = app / "src/mainline/res/values/strings.xml"
s = strings.read_text().replace('Gadgetbridge Huawei Test</string>', 'Gadgetbridge Huawei Privacy Test 02</string>')
strings.write_text(s)
receiver = app / "src/main/java/nodomain/freeyourgadget/gadgetbridge/externalevents/IntentApiReceiver.java"
s = receiver.read_text()
start = s.index('                } else {\n                    final String picturePath = intent.getStringExtra("picturePath");')
end = s.index('\n\n                DeviceService deviceService', start)
s = s[:start] + '''                } else if (intent.hasExtra("picturePath")) {
                    // External senders may never ask Gadgetbridge to open a local filesystem path.
                    LOG.warn("Ignoring untrusted legacy debug picture path; use a granted content URI");
                }''' + s[end:]
receiver.write_text(s)
print("Privacy diagnostics modifications applied; removed operations:", ", ".join(names))
