# Jarvis für das Samsung Galaxy S10e

**Wie viel KI passt auf ein Smartphone von 2019?** Jarvis ist ein deutschsprachiger Android-Assistent, der Sprache, lokale KI-Modelle und Gerätefunktionen direkt auf einem Galaxy S10e verbindet. Der PC dient zur Entwicklung und kann über USB zusätzliche Werkzeuge bereitstellen. Im Alltag läuft Jarvis auf dem Telefon.

> **Entwicklungsstand** · Experimenteller Quellcode, getestet auf dem Samsung SM-G970F mit Android 12. Für einen eigenen Build sind zusätzliche Laufzeitdateien nötig. Dieses Repository enthält keine fertige APK.

## Ein Gespräch mit Jarvis

Sag „Jarvis, wie viel Uhr ist es?“ und stelle nach der Antwort eine zweite Frage, etwa „Wie voll ist mein Akku?“. Bei geöffneter App bleibt das Mikrofon nach einer gesprochenen Antwort bis zu 20 Sekunden für Rückfragen aktiv. Ein Tipp auf den Kreis beendet das Zuhören. Langes Drücken im Ruhezustand zeigt den Farbtest.

| Farbe | Bedeutung |
| --- | --- |
| 🔵 Blau | Bereit für das Aktivierungswort |
| 🩵 Türkis | Hört die Frage an |
| 🟣 Violett | Verarbeitet die Anfrage oder bereitet die Stimme vor |
| 🟠 Orange | Spricht |
| 🟢 Grün | Lernt |
| 🩷 Pink | Wartet auf eine Rückfrage ohne erneutes Aktivierungswort |

## Was läuft auf dem Telefon?

- **Sprache** · Lokale Erkennung des Aktivierungsworts, Vosk und Whisper für die Transkription sowie mehrere Stimmen. LFM3 Audio puffert Tonblöcke vor der Wiedergabe. Bei Verzögerungen steht Piper als Ersatz bereit.
- **Modellauswahl** · Jarvis berücksichtigt Aufgabentyp, bisherige Testergebnisse, freien Arbeitsspeicher und Gerätetemperatur. Spezialisten können eine zweite Einschätzung liefern.
- **Werkzeuge** · Uhrzeit, Akku und Speicher lassen sich direkt abfragen. Die App kann lokale Notizen verwalten, Aufgaben planen und mit aktivierter Bedienungshilfe einzelne Bildschirmaktionen ausführen.
- **Bildatelier** · DreamShaper 8 LCM ist die Standardauswahl. Auch SDXS, DreamLite Mobile und SANA Sprint wurden auf dem Gerät getestet. Auf dem S10e dauert ein Bild je nach Modell Sekunden bis Minuten.
- **Optionale Online-Funktionen** · Websuche, Wetter, NVIDIA, Gemini und Z.ai benötigen eine Verbindung. Cloud-Dienste erfordern eigene Zugangsdaten. Die lokale Bildgenerierung funktioniert nach Einrichtung offline.

## Wie lernt Jarvis?

Nach 30 Minuten ohne Aktivität kann eine Lernrunde starten. Solange das Gerät ungenutzt bleibt und Akku und Temperatur es zulassen, folgen weitere Runden. Jarvis sammelt Beispiele, prüft Lösungsstrategien und trainiert ein kleines Zusatzmodell zur Erkennung von Nutzerabsichten. Eine Kandidatenversion muss bei zurückgehaltenen Aufgaben besser abschneiden, bevor sie übernommen wird.

Die großen Sprachmodelle behalten dabei ihre ursprünglichen Gewichte. Lernfortschritt bei einzelnen Übungen ist kein Nachweis einer allgemeinen Leistungssteigerung. Das optionale PC-Labor ist vom normalen Betrieb getrennt.

## Einstieg in den Code

| Verzeichnis | Inhalt |
| --- | --- |
| [Lernmodus](Lernmodus) | Android-App in Java mit Oberfläche, Sprachsteuerung, Aufgabenverteilung und Tests |
| [Atelier](Atelier) | Native Bildgenerierung in C++ und Modellwerkzeuge |
| [Jarvis-Geraet/wake](Jarvis-Geraet/wake) | Android-Tests für Sprachpausen, lange Eingaben und Farbzustände |
| [Windows](Windows) | Optionale USB-Brücke mit vordefinierten Aktionen |
| [LaborPC](LaborPC) | Experimente mit Training und Auswertung am PC |
| [S10e-Modelle](S10e-Modelle) und [Next](Next) | Hilfsskripte für Modellvergleich und Beschaffung |

## Build unter Windows

1. PowerShell 7, JDK 17 und Python 3.11 bereitstellen. Das Skript erwartet unter `%LOCALAPPDATA%\JarvisSDK` die Android-Plattform `android-35\android.jar` und die Build-Tools in `android-15`.
2. Die in [runtime.sha256](runtime.sha256) aufgeführten Dateien separat unter `Lernmodus/assets`, `Lernmodus/deps` und `Lernmodus/lib` bereitstellen. Dazu gehören die Spracherkennung, Stimmen, Java-Abhängigkeiten und native ARM64-Bibliotheken. Die Prüfliste dokumentiert den getesteten Stand. Sie lädt die Dateien nicht herunter. Einige Binaries sind projektspezifische Builds.
3. Im Projektstamm ausführen, sobald die benötigten Dateien vorliegen.

```powershell
python verify_runtime.py
./Lernmodus/build.ps1
```

Der Build erzeugt `Lernmodus/Jarvis-Lernmodus.apk` mit einer lokalen Debug-Signatur. Updates einer bestehenden Installation setzen denselben Signaturschlüssel voraus. Die großen Text- und Bildmodelle müssen zusätzlich auf das Gerät übertragen werden. Der native Bildgenerator benötigt für einen Neubau das NDK r27c, MNN und ONNX-Header.

## Datenschutz und Grenzen

Das Mikrofon für das Aktivierungswort wird über einen sichtbaren Android-Dienst betrieben. Bedienungshilfe, Standort und App-Verwaltung sind weitreichende optionale Berechtigungen. Aktiviere sie nur für Funktionen, die du nutzen möchtest. Android bestätigt Installationen und Deinstallationen. Für Wetterabfragen können gerundete Koordinaten an Open-Meteo gehen. Der öffentliche Beispielort ist Berlin.

Bei freigeschalteten Cloud-Lehrern oder Webanfragen können Inhalte das Gerät verlassen. Zugangsdaten, Gesprächsprotokolle, Gerätesicherungen, persönliche Einstellungen, Testaufnahmen und Modellgewichte sind vom öffentlichen Stand ausgeschlossen. Für Drittanbieterkomponenten und Modelle gelten die jeweiligen Nutzungsbedingungen.
