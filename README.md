# FRITZ Watch Bridge 0.5.0

Experimenteller Android-Companion für Huawei Watch GT 5 Pro (VLI-B29, 46 mm, HarmonyOS 6.0.0.32), FRITZ!Box 7590 und FRITZ!DECT 200. Kein HAP, keine Änderung der Uhren-Firmware, kein modifiziertes Gadgetbridge.

## Neu in 0.5 – Rückkanal-Diagnose

Bestätigt am echten Gerät: v0.4 PebbleKit-Direkttest kommt an, zeigt aber nur den Papierkorb. Diese API transportiert Text, keine RemoteInput-Aktionen. Der Antwortweg muss über die normale Android-Nachricht laufen und von Gadgetbridge und Huawei unterstützt werden.

- Android-MessagingStyle mit RemoteInput und WearableExtender; kurze Antworten EIN, AUS, STATUS, TEST sowie die bisherigen FRITZ-Befehle werden strikt erkannt. In Gadgetbridge ggf. vier freie Schnellantworten einstellen und zur Uhr übertragen (siehe https://gadgetbridge.org/basics/features/calls-replies/). Keine vorhandenen Antworten überschreiben.
- Separater Tastentest mit drei direkten Notification-Aktionen in normalen und Wearable-Aktionen. Falls Gadgetbridge/Uhr nur einfache Aktionen beherrscht, kann so die Rückrichtung geprüft werden.
- Ein dedizierter Löschtest protokolliert ausschließlich den DeleteIntent dieser eigenen Benachrichtigung; weder Löschen noch normale Benachrichtigungen führen zu einem FRITZ-Aufruf. Auch Löschtest auf dem Handy kann den Status erzeugen: nur an der Uhr löschen, um den Pfad zu prüfen. Das ist keine live-Schaltoption.
- Neue Menüs sind nur zwei Minuten und für genau einen Befehl gültig. Diagnosemenüs und im Testmodus erstellte Menüs sind nie schaltfähig. Speichern oder Deaktivieren entwertet den aktuellen Token. Antwort und Taste teilen die Einmal-Sperre. Rückmeldung läuft über den bekannten direkten Textkanal und öffnet kein neues Menü.
- FRITZ!Box-Client, verschlüsselte Zugangsdaten, Kopplung und Spotify bleiben unverändert. Kein Eingriff in die Musiksteuerung und keine fremden App-Kennungen.
- Huawei-GitHub-Spiegel: SendNotificationRequest übergibt Typ, Text und Quell-App, aber keine Reply-Aktionsliste an NotificationActionRequest; NotificationListener erkennt WearableExtender-Aktionen. Daher könnte die Huawei-Firmware bzw. der Huawei-Adapter die Schaltflächen weiterhin nicht anzeigen. Der aktuelle Codeberg-Stand war nicht abrufbar. Kamera, Find Phone, MediaSession und P2P werden nicht zweckentfremdet. Ohne nachgewiesenen Rückkanal bleibt Uhrsteuerung experimentell.

Praxis: TEST-Modus speichern, Android-Antworttest senden, auf Handy antworten, nochmal senden und nur auf Uhr antworten. Danach Tastentest und Löschtest jeweils separat. Antwortstatus aktualisieren. Erst nach nachweisbarem EIN/AUS-Rückkanal ein LIVE-Menü mit ungefährlicher Lampe ausprobieren. Wenn nur Direkttest ankommt, bitte einen frischen Gadgetbridge-Log sowie Version und Ergebnis einer echten Chat-Schnellantwort mitteilen.

## Neu in 0.4 – zwei getrennte Zustellwege

Die Gadgetbridge-Diagnose vom 22.12. zeigt FRITZ-App-Freigabe, aber keinen NotificationListener-Eintrag für diese App. Nach 13:14:50 enthält das Log überhaupt keine weiteren geposteten Nachrichten. Eine Ursache ausschließlich im FRITZ-App-Code ist damit nicht bewiesen.

- Neuer hoch priorisierter, nicht lokaler Android-Testkanal, separate Kanal-Einstellungen und Diagnose für Android-Freigabe und Gadgetbridge-Benachrichtigungszugriff. Die Freigabe beweist nicht, dass der Listener verbunden ist.
- Sofortiger und um 8 Sekunden verzögerter Android-Test (App verlassen oder Bildschirm sperren; im Tiefschlaf kann der Versand später erfolgen). Die aktive Android-ID wird angezeigt.
- Separater Direkttest über die dokumentierte PebbleKit-Intent-API von Gadgetbridge: https://gadgetbridge.org/internals/automations/intents/ (Pebble-Nachrichten auf Immer setzen). Dieser Weg umgeht den Android-NotificationListener; er ist ausschließlich ein Texttest, kein Schalt- oder Antwortweg. Ein gesendeter Intent ist kein Zustellnachweis.
- Die Funktionen zur echten FRITZ-Schaltung, die Testmodus-Sicherung, die einmaligen Antwort-Intents und die v3-RemoteInput-Aktionen bleiben erhalten. Spotify und die Bluetooth-Kopplung werden nicht geändert.
- Zuerst Android-Test, dann verzögerten Test und getrennt Direkttest prüfen. Falls ausschließlich Direkttest funktioniert, Gadgetbridge-Benachrichtigungszugriff aus- und wieder einschalten und Gadgetbridge öffnen. Falls kein Test ankommt, eine frische gewöhnliche Nachricht vergleichen. Kein Neukoppeln und keine Änderung der Musiksteuerung nötig.
- Die Uhr-Unterstützung muss praktisch getestet werden. Die direkte Textnachricht bietet keine Schnellantwort und ist kein Ersatz für das Schaltmenü.

## Neu in 0.3 – experimenteller Antwortweg, keine Musiksteuerung
- Reply-Aktion wird sowohl als normale Android-Aktion als auch in Notification.WearableExtender veröffentlicht. Der untersuchte Gadgetbridge NotificationListener liest ausdrücklich WearableExtender.getActions(), was in 0.2 fehlte.
- Separater Antworttest lässt selbst im LIVE-Modus niemals einen Schaltbefehl zu. Ergebnis und Zeit der letzten Antwort bleiben im Handy sichtbar. Eine Antwort vom Handy allein ist kein Nachweis der Übertragung von der Uhr.
- Neuer sichtbarer Steuerungskanal (hohe Wichtigkeit); ältere Benachrichtigungen werden nicht als neue Schaltmenüs wiederverwendet. Expliziter einmaliger PendingIntent mit neuer URI je Nachricht. Keine neuen Android-Berechtigungen.
- Keine MediaSession, Medienbuttons, Audio-Fokus oder Änderungen an Spotify, Gadgetbridge, Kopplung oder Zifferblättern. Kein HAP enthalten.
- **Wichtig:** Die Huawei-Uhr muss auf diese konkrete Benachrichtigung antworten können. Der archivierte GitHub-Stand implementiert normale Benachrichtigungen, aber im Huawei-AsynchronousResponse ist kein allgemeiner Benachrichtigungs-Reply-Handler erkennbar. Die neuere Huawei-Dokumentation nennt Schnellantworten für manche Modelle; die tatsächliche Unterstützung für GT 5 Pro/Firmware ist nicht nachgewiesen. Der Quellcode ist inzwischen auf Codeberg, dessen aktuellen Stand konnten wir nicht vollständig abrufen. Eine funktionierende Steuerung am Handgelenk wird nicht behauptet.
- Kameraereignisse gehen im untersuchten Gadgetbridge direkt an CameraActivity; kein dokumentierter externer Huawei-Trigger. Find Phone steuert die Suchfunktion; kein nachgewiesener sicherer Schalt-Intent. P2P ist intern mit registrierten Diensten; keine allgemeine externe App-API nachgewiesen. Diese Funktionen werden nicht zweckentfremdet.
- Native GT-Apps: Lite Wearable HAP, API-12/GT5, DevEco, Geräteprofil/Signatur, Huawei Health/DevEco Assistant bzw. Wear Engine mit passenden Gegenstellen. Eine Android-APK ist kein HAP; der native Weg erfordert einen separaten Geräte-/Verbindungstest und ist nicht Teil dieses Builds.

Quellprüfung:
- https://github.com/Freeyourgadget/Gadgetbridge/blob/master/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/externalevents/NotificationListener.java
- https://github.com/Freeyourgadget/Gadgetbridge/blob/master/app/src/main/java/nodomain/freeyourgadget/gadgetbridge/service/devices/huawei/AsynchronousResponse.java
- https://gadgetbridge.org/basics/topics/huawei-honor/
- https://gadgetbridge.org/internals/automations/intents-gadget/
- https://developer.huawei.com/consumer/en/doc/harmonyos-guides-V2/run_fitnesswatch-0000001054134240-V2/

Praxisprüfung: Zuerst eine normale WhatsApp-Nachricht auf der Uhr beantworten, dann die FRITZ-App in der Gadgetbridge-Benachrichtigungsliste erlauben. Einfachen Test senden, danach Antworttest senden und am Handy die Antwort über die Benachrichtigungsleiste testen. Erneut Antworttest senden und ausschließlich an der Uhr FRITZ TEST antworten. Antwortstatus am Handy aktualisieren. Erst bei erfolgreich bestätigtem Rückkanal Schaltmenü im Testmodus ausprobieren, dann ggf. LIVE (harmlose Lampe). Falls die Uhr keine Antwort anbietet, keine Neuinstallation von Gadgetbridge oder Neukopplung versuchen: Version und Gadgetbridge-Log (ohne Geheimnisse) sind für die weitere Analyse erforderlich.

## Neu in 0.2
- Separater einfacher Android-Benachrichtigungstest ohne Schaltfunktion, mit eigenem Kanal.
- Berechtigungsdialog beim Senden, automatischer Versand nach Freigabe und Links zu Android-Benachrichtigungseinstellungen bzw. Benachrichtigungszugriff.
- Anzeige, ob Android die Testnachricht tatsächlich in seinen aktiven Benachrichtigungen führt; das ist noch kein Nachweis der Zustellung an die Uhr.
- Neue Benachrichtigungs-ID pro Versand statt stiller Aktualisierung einer bestehenden Meldung; MessagingStyle und RemoteInput bleiben erhalten. Bestehende Kanal-Einstellungen werden respektiert.
- FRITZ!Box-Client, Befehlsverarbeitung und verschlüsselte Speicherung unverändert.
- Testreihenfolge: einfacher Test am Handy, einfacher Test an der Uhr, Nachricht mit Antwortfunktion, FRITZ TEST im Testmodus. Erst danach echte Schaltung.
- Debug-APK kann anders signiert sein als die Vorgängerversion. Falls Android das Update verweigert, Daten nicht vorschnell löschen: Benutzername, AIN und Kennwort bereithalten; nach notwendiger Deinstallation erneut einrichten.

## Wichtig: Status der ursprünglichen Version 0.1
Dies ist **Quellcode**, keine gebaute oder signierte APK. Android SDK und Gradle waren in der Erstellungsumgebung nicht vorhanden. Die reine Java-Protokollklasse wurde separat im vorhandenen Java-21-Source-Modus überprüft: PBKDF2-Referenz und sieben Befehlsfälle bestanden. Der Referenzhash wurde unabhängig mit Python berechnet (die im AVM-PDF abgedruckte Zeichenfolge weist eine Abweichung auf). Die Android-App wurde nicht kompiliert und weder an einer echten FRITZ!Box noch an einer Uhr getestet. Der Android-RemoteInput-Weg ist dokumentiert; ob Gadgetbridge/Huawei bei einer Drittanbieter-Messaging-Benachrichtigung auch eine Rückantwort zulässt, muss zuerst geprüft werden. Keine bestehende Kopplung oder Zifferblätter löschen.

## Architektur
Huawei-Uhr -> Gadgetbridge-Schnellantwort -> Android-Benachrichtigung (RemoteInput) -> expliziter nicht exportierter BroadcastReceiver -> lokaler FRITZ!Box AHA-HTTP-Aufruf -> Rückmeldung als aktualisierte Benachrichtigung.

Gadgetbridge wird nicht gepatcht. Es gibt keine native Watch-App/kein permanentes Uhrenmenü. Die Steuerung startet mit einer Benachrichtigung der Begleit-App. Ob eine aktualisierte Meldung auf der Uhr erneut auftaucht, hängt von der Gadgetbridge-/Huawei-Version ab. Smartphone-Anzeige als alternative Kontrolle. Wenn Antworten nicht möglich sind, ist eine Weiterentwicklung nötig.

## Schritt 1 – APK bauen
### Android Studio
1. ZIP entpacken und den enthaltenen Ordner FritzWatchBridge öffnen.
2. JDK 17, Android SDK Platform 35 und Gradle 8.9 einrichten.
3. Gradle Sync. Die aktuelle Version enthält keinen Gradle Wrapper: zuerst lokale Gradle-Installation verwenden (8.9), optional danach `gradle wrapper --gradle-version 8.9`.
4. Im Terminal `gradle :app:testDebugUnitTest :app:assembleDebug` ausführen.
5. Die Datei app/build/outputs/apk/debug/app-debug.apk auf das Handy kopieren und installieren. Die Installation aus der verwendeten Quelle erlauben und danach diese Berechtigung zurücknehmen.

### Alternative: privates GitHub-Repository
ZIP lokal entpacken, **Inhalt des Projektordners inklusive .github** ins Root eines eigenen privaten Repositories hochladen, dann Actions -> Android debug build -> Run workflow. Nach erfolgreichem Lauf das Artifact FritzWatchBridge-debug herunterladen und entpacken. Es enthält app-debug.apk. Der Workflow ist vorbereitet, wurde jedoch nicht ausgeführt. Es handelt sich um einen Debug-Build; bei Neubauten auf fremden Runnern kann eine andere Debug-Signatur entstehen und Neuinstallation erforderlich machen. Keine Zugangsdaten ins Repository eintragen.

## Schritt 2 – Uhranbindung OHNE FRITZ!Box-Zugangsdaten testen
1. Handy-App öffnen und Benachrichtigungsberechtigung erlauben.
2. In Gadgetbridge die App FRITZ Watch Bridge für Benachrichtigungen zulassen. Gadgetbridge benötigt Android-Benachrichtigungszugriff.
3. Gerätespezifische Einstellungen -> Anrufe und Benachrichtigungen -> Antworten (Bezeichnungen können abweichen).
4. Vier freie Schnellantworten einstellen: FRITZ TEST, FRITZ EIN, FRITZ AUS, FRITZ STATUS. Auf die Uhr übertragen. Diese Antworten sind ggf. global und erscheinen auch bei anderen Nachrichten. Andere gewünschte Antworten nicht überschreiben.
5. Testnachricht an Uhr senden. Auf der Uhr die Benachrichtigung öffnen -> Antworten -> FRITZ TEST.
6. Erwartet: Handy-Benachrichtigung "TEST angekommen – nichts geschaltet.". Keine Netzwerkanfrage, keine Schaltung. Ggf. Handy-Benachrichtigung direkt mit Antwort testen, um Android und Uhr getrennt zu prüfen.
7. Testmodus aktiv lassen. Auch FRITZ EIN und FRITZ AUS testen. Erwartet: Testmodus-Rückmeldung, keine Schaltung.
8. Falls auf der Uhr keine Antwort-Schaltfläche oder keine Rückmeldung erscheint, zunächst Gadgetbridge-Log (ohne Geheimnisse) sichern. Das kann an Huawei-App-Kategorien, Firmware oder Gadgetbridge liegen. Nicht WhatsApp imitieren, keine fremden Paketkennungen verwenden. Keine Entkopplung nötig.

## Schritt 3 – FRITZ!Box konfigurieren
1. Im eigenen WLAN am Handy http://fritz.box aufrufen.
2. System -> FRITZ!Box-Benutzer -> neuen separaten Benutzer anlegen, ausschließlich Smart-Home-Recht aktivieren; keinen Internet-Fernzugriff erlauben. Zugangsdaten nur auf dem Handy in die App eintragen.
3. Smart Home -> Geräte und Gruppen -> FRITZ!DECT 200 auswählen -> AIN (12 Ziffern, ggf. auf dem Typenschild). Leerzeichen sind erlaubt und werden entfernt.
4. App starten, Benutzername, Passwort, AIN eingeben, speichern. Testmodus zunächst anlassen.
5. "Status auf Handy prüfen" ausführen; liest Status und Watt, ohne zu schalten. Wenn das nicht funktioniert, FRITZ-Benutzerrecht und das WLAN prüfen. FRITZ!App Smart Home als Kontrolle nutzen.
6. Nur eine harmlose Lampe anschließen. Keine Heizung, Maschine, Pumpe, medizinischen Geräte oder Verbraucher, deren unbeaufsichtigtes Einschalten gefährlich wäre.
7. "Echte Schaltung erlauben" aktivieren und speichern. Auf Handy Ein/Aus testen. Danach Schaltmenü an Uhr senden und FRITZ EIN bzw. FRITZ AUS auswählen. FRITZ STATUS liest den aktuellen Zustand und die Leistung. Die App meldet nur bestätigt, wenn FRITZ!Box den erwarteten Rückgabewert meldet; bei Fehlern nicht automatisch erneut schalten, sondern Zustand in der FRITZ!App prüfen.
8. Deaktivieren: Echte Schaltung erlauben ausschalten und speichern; optional Benachrichtigung löschen.

## Sicherheit und Grenzen
- Festes Ziel http://fritz.box, keine Redirects, kein Proxy, keine öffentliche Fernsteuerung, keine Cloud, kein Portforwarding. AHA HTTP bleibt auf FRITZ!OS verfügbar, ist allerdings eingefroren; bei späterem Upgrade bietet die neue REST-API eine Alternative.
- HTTP nur für fritz.box zugelassen. Challenge-Response (PBKDF2; Legacy MD5 für ältere Boxen), Passwort verschlüsselt via Android Keystore AES-GCM. HTTP ist **nicht** verschlüsselt: im vertrauenswürdigen eigenen WLAN nutzen; die Session-ID ist für Teilnehmer mit geeignetem Netzwerkzugriff potentiell sichtbar. Kein TLS-Vertrauen aufweichen. Vor produktivem Einsatz kann eine korrekt TLS-vertrauenswürdige HTTPS-Variante ergänzt werden.
- Ausschließlich genaue Befehle mit FRITZ-Präfix; keine Generierung beliebiger URL-Kommandos. Keine automatische Schaltung. Kein Toggle und keine automatische Wiederholung nach Fehlern.
- Android-Empfänger ist nicht exportiert, PendingIntent ist explizit (RemoteInput benötigt mutable). Testmodus standardmäßig aktiv (auch ohne Zugangsdaten); Live-Modus muss explizit aktiviert und gespeichert werden. Statusabfrage am Handy ist davon unabhängig.
- Keine automatische Hintergrund-Verbindung; das Smartphone muss an sein, mit Uhr verbunden und im FRITZ-Heimnetz sein. Benachrichtigungen und die Hintergrundausführung von Gadgetbridge dürfen nicht blockiert sein. Android kann den kurzen Broadcast-Job bei außergewöhnlich langsamen Netzwerkantworten beenden. Dann Status separat prüfen.
- Android 16 kann je nach Einstellung eine lokale Netzwerkfreigabe erfordern; keine fremden Netzwerke verwenden.
- Firmware 6.0 auf der Uhr ist kein Beweis für Unterstützung der RemoteInput-Rückantwort. Wenn die Uhr keine Antworten für diese App anbietet, funktioniert die Fernsteuerung in dieser Version nicht. Als nächsten Schritt die Huawei-Benachrichtigungskategorien und Reply-Ereignisse in Gadgetbridge prüfen, ggf. eine explizite Integration entwickeln. Andere Alternative: signiertes Lite-Wearable-HAP + Huawei Wear Engine, erfordert Herstellerwerkzeuge und getrennte Kopplung. Nicht enthalten.

## Quellcode
- Protocol.java: Befehls-Whitelist, PBKDF2/MD5
- FritzClient.java: lokale FRITZ!Box-API, Status/Watt
- Settings.java: verschlüsselte Speicherung
- WatchNotification.java: Android MessagingStyle mit RemoteInput
- ReplyReceiver.java: Verarbeitung von Antworten
- MainActivity.java: Einstellungen, manueller Test und Bedienung
- ProtocolTest.java: JUnit-Tests für AVM-Beispiel und Befehls-Whitelist

## Quellen
- Gadgetbridge Antworten: https://gadgetbridge.org/basics/features/calls-replies/
- FRITZ-API: https://fritz.com/pages/schnittstellen/
- AHA HTTP: https://fritz.com/fileadmin/user_upload/Global/Service/Schnittstellen/AHA-HTTP-Interface.pdf
- Login: https://fritz.support/resources/HTTP_Session-ID_DE.pdf
- Android-RemoteInput: https://developer.android.com/reference/android/app/RemoteInput
