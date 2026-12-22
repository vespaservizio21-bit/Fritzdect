# Gadgetbridge Huawei Test 1 – Basis 2026.11.1 (257)

**Experimentelle separate Android-App für Huawei Watch GT 5 Pro, kein Firmware-Update.** Original-FRITZWatchBridge und Spotify-Code werden nicht geändert. Kein echter Schaltbefehl wird aus Debug-Antworten ausgelöst. Die Hardware-Kompatibilität ist noch nicht nachgewiesen.

## Ausgangspunkt
F-Droid-Quellarchiv: https://f-droid.org/repo/nodomain.freeyourgadget.gadgetbridge_257_src.tar.gz
SHA-256: cecf87d6d20c1f557b54e6fc09bb8cadfa3b773ce8c923ba6dd2e45fdb86925c
Lizenz des Originalprojekts: GNU AGPL-3.0; Originalquellarchiv einschließlich LICENSE mit Patch verwenden. Die Änderungen sind unter derselben Lizenz verfügbar.

## Änderungen
- MessagingStyle-Bild: URI direkt mit ContentResolver in privaten Cache kopieren; MediaStore DATA ist kein Zugangsnachweis.
- Debug-Intent: content://-URI sofort aus pictureUri/picturePath/Data/ClipData übernehmen. Es muss eine explizite Lesefreigabe an die Test-App bestehen. Rohe Dateipfade werden bewusst abgewiesen. Maximal 16 MiB Eingabedatei.
- Huawei: Bitmap vor Versand der Benachrichtigung prüfen, begrenzt dekodieren, höchstens 512 px Seitenlänge bzw. kleinere ausgehandelte Größe, picNN.bin-Daten vorhalten; unbekannte oder nicht lesbare Bilder und fehlende Cache-Einträge führen nicht zum Upload von null.
- Antwort: eindeutiger zufälliger Diagnoseschlüssel für jede Debug-Nachricht, gleiches Token in SMS-Adresse. Nur exakter Treffer in key oder bei fehlendem key im addData-Tag wird als Diagnose akzeptiert. Kein Rückgriff auf die zuletzt gesendete Nachricht. Nur protokollieren, keine SMS und keinerlei FRITZ!-Schaltung. Wenn die Uhr weder Schlüssel noch Token zurückgibt, bleibt der Rückkanal blockiert. Für normale Nachrichten nullsicherer Vergleich.
- Bestehende Musik- und Bluetooth-Funktionen nicht absichtlich geändert. Andere Geräte, insbesondere Pebble, sind nicht Ziel dieser Testversion.
- Paket: nodomain.freeyourgadget.gadgetbridge.huaweiwatchtest. Zusätzlich Provider-Autorität geändert, damit die Original-App installiert bleiben kann. Versionscode 258, Name 2026.11.1-huawei-test.1. Die CI erstellt eine Debug-Signatur (kann beim nächsten Build abweichen).

## Vor jedem Test
1. In der Original-Gadgetbridge alle Daten exportieren/sichern; Log, Kopplungsschlüssel und Einstellungen privat behalten.
2. Original nicht deinstallieren, keine Uhr auf Werkseinstellungen setzen. Beide Apps nicht gleichzeitig mit derselben Uhr verbinden. Original beenden/trennen, dann erst Test-App verbinden. Eventuell sind neue Kopplungsinformationen erforderlich; falls das nur durch Entkopplung oder Zurücksetzen möglich ist, zunächst nicht fortfahren.
3. Der Test-App Bluetooth und Benachrichtigungszugriff gewähren, Bildübertragung aktivieren. Debug-Intent nur während Test aktiv lassen.
4. Normale Textbenachrichtigung, normale Bildbenachrichtigung, Musiksteuerung ausprobieren. Erst danach Debug-Tests.
5. Die bisherige Watch Photo Test-App muss die neue Paket-ID kennen. Android muss die URI-Lesefreigabe ausdrücklich an dieses neue Paket vergeben; URI in Intent Data oder ClipData, FLAG_GRANT_READ_URI_PERMISSION, die Debug-Intent-Action bleibt nodomain.freeyourgadget.gadgetbridge.command.DEBUG_SEND_NOTIFICATION. Keine echte Telefonnummer übergeben. Erster Antworttest mit TEST, nicht EIN/AUS.
6. Im Log suchen: "Watch photo test: snapshot available=true", "prepared pic...bin", "handlePicResult ... success", "correlated reply". Ein leeres key ohne exakte Alternative bedeutet weiterhin: keine Schaltung.
7. Debug-Intent nach Test wieder deaktivieren; beim Wechsel zur Original-App Test-App trennen/stoppen. Keine ungetesteten FRITZ!-Befehle aktivieren.

## Build
Der Workflow baut ausschließlich den Patch auf dem SHA-256-geprüften Original-F-Droid-Archiv. Prüft den gezielten Java-Unit-Test und APK-Signatur/Paket-ID. Ausgabe im Actions-Artifact Gadgetbridge-Huawei-Test-1.
Der separat lokal geprüfte Java-Test deckt acht exakte/fehlende/falsche Korrelationsfälle ab. Der Android-Build und ein Test auf realer Hardware sind ohne CI/Telefon nicht lokal verifiziert.
