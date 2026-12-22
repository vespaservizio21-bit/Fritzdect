# Gadgetbridge Huawei Test 01 (experimenteller Fork)

Basis: vom Nutzer bereitgestelltes Gadgetbridge-Archiv, Revision **13acbcc452a423e8e5fbc1c209aa250b76acc437**, Version 2026.12.0 aus [Codeberg](https://codeberg.org/Freeyourgadget/Gadgetbridge). AGPL-3.0-or-later; die vollständigen Quellen können aus dieser Revision und der mitgelieferten Patchdatei rekonstruiert werden. Der Workflow archiviert zusätzlich die tatsächlich gebauten vollständigen Quellen.

## Installationsschutz

- Android-App-ID: `nodomain.freeyourgadget.gadgetbridge.huaweitest`, Name: Gadgetbridge Huawei Test.
- Watch Photo Test 0.5 hat ebenfalls eine eigene App-ID. Kein Überschreiben des Originals, keine Änderung an den Spotify- oder FritzWatchBridge-Zweigen.
- Vor der Verbindung mit der Testversion ein vollständiges Gadgetbridge-Backup exportieren, Original-Verbindung trennen und die Original-App stoppen. Nicht deinstallieren, keine Uhr auf Werkseinstellungen setzen. Nur eine Gadgetbridge-Instanz gleichzeitig mit der Uhr verbinden. Die Testversion hat keine automatisch übernommenen Schlüssel oder Einstellungen. Der Debug-Signaturschlüssel des CI-Runners kann bei einem späteren Build wechseln.
- Android 16: Testversion mit Bluetooth-/Benachrichtigungszugriff erlauben. Bei Android-Sideload kann „Eingeschränkte Einstellungen zulassen“ in der App-Info erforderlich sein. Keine pauschale Medienberechtigung für URI-Test nötig.

## Testreihenfolge

1. In Gadgetbridge Huawei Test die Uhr verbinden. Benachrichtigungseinstellungen prüfen.
2. Gadgetbridge Debug → Notifications: „Huawei: Antwort-Test senden“. Auf der Uhr TEST oder Emoji eintippen; im Gadgetbridge-Log auf "Huawei diagnostic reply received" prüfen. Wenn die Uhr wieder einen leeren Schlüssel sendet, wird die Antwort bewusst nicht zugeordnet.
3. „picturePath – Include picture“ aktivieren, „Select picture“ auswählen, danach „Huawei: Foto-Test senden“. Das Standardbild funktioniert ohne Auswahl. Log: „Notification picture prepared“, „Uploading notification picture“, „handlePicResult ... success“. Erfolg erst, wenn das Bild auf der Uhr sichtbar ist.
4. Alternativ Watch Photo Test 0.5 öffnen, Gadgetbridge Huawei Test wählen und in Gadgetbridge Intent-API-Debug vorübergehend einschalten. Ein kleines Foto erstellen oder auswählen, dann „DIREKTES FOTO“. Privater URI wird explizit mit Lesegrant übergeben. Nach dem Test Debug-Befehle wieder abschalten und Testbilder löschen.
5. Normalen Android-Antwort-Test und FRITZ SIMULATION ausführen, nur bei nachweislich exakter Schlüsselzuordnung und realem RemoteInput mit der bestehenden FRITZ-App im Testmodus experimentieren. Kein Live-Schalten mit unklarer Antwort, Löschereignissen oder Diagnose-Schlüsseln. Es wurden weder Fritz-DECT- noch Spotify-Steuerungscode geändert.

## Korrekturen und Grenzen

Die alte 0.4 übergibt bei direktem SMS-Format `phoneNumber=""`. Huawei nutzt für Typ 1 den SMS-Adressschlüssel. Neue Diagnose-Nachrichten bekommen eindeutige Schlüssel und befüllen den Huawei SMS-Adress-Parameter ohne eine reale Telefonnummer. Diagnoseantworten werden ausschließlich protokolliert und nicht an SMSManager oder FRITZ RemoteInput weitergegeben. Leere/mehrdeutige Schlüssel bleiben abgewiesen. Typ 2 benötigt reale, exakt passende Benachrichtigungsaktion.

Bilder werden frühzeitig dekodiert, begrenzt, im Gadgetbridge-eigenen Cache verarbeitet und für Huawei als Binärdaten zwischengespeichert; kein Null-Upload. URI-basierte MessagingStyle-Bilder verwenden den ContentResolver statt MediaStore._data. Fehler bleiben sichtbar im Log; die Firmware ist ohne physische GT 5 Pro nicht prüfbar.

Diese Version ist experimentell, kein offizielles Gadgetbridge-Release. Vor echtem Gebrauch unbedingt auf der Uhr verifizieren.