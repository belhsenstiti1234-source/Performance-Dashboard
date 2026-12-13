# Performance Dashboard

JavaFX-Desktop-App für den Daily Identity Score mit automatischem Wochenplan, Live-Vorschau, Wochen- und Monatsvergleich. Die App speichert lokal. Der optionale Cloud-Dialog ist für das Supabase-Projekt von Belhassen konfiguriert.

## Cloud Sync

Vor der ersten Synchronisierung das vorhandene Supabase-Schema mit Sync.sql ergänzen. Unter Cloud anmelden. Der Abgleich läuft bei gespeicherter Sitzung nach dem Start, beim Speichern und jede Minute. Bei Konflikten bleiben beide Versionen erhalten. Die erste Anmeldung bindet die lokale Datenbank an das Konto. Vollständige Formulare inklusive Schlafzeiten und Gewohnheiten werden synchronisiert. Die Windows-Sitzung wird optional mit DPAPI gesichert. Diese Quellversion ist für das bisherige Supabase-Projekt konfiguriert. Für andere Projekte BASE und KEY in Cloud.java ersetzen. Die folgenden Startanweisungen gelten für den Quellcode.

## Start

- Windows x64 mit JDK 21 im PATH – Start.bat doppelklicken. Beim ersten Start werden JavaFX und SQLite JDBC von Maven Central geladen und anhand ihrer SHA-256-Prüfsummen kontrolliert. Falls Windows die PowerShell-Datei sperrt, verwende Maven.
- Windows, Linux und macOS mit JDK 21 und Maven – im Projektordner `mvn clean test javafx:run` ausführen. In IntelliJ die pom.xml als Maven-Projekt öffnen und das Ziel javafx:run starten.
- Tests separat mit `mvn test` ausführen. Die App benötigt keinen Datenbankserver.

## Planfaktor ab 1.4.1

Für Wochenplantage gilt `0,60 + 0,50 × min(1, (A + B) / (2 × Ziel je Fach))`.
Alle Minuten beider Fächer zählen zusammen. Die getrennten Fachgrenzen, Gemini und Automationen bleiben für die Fokuspunkte erhalten. Die Berechnung verwendet den exakten Bruch. Bereits gespeicherte Scores bleiben bis zur erneuten Bearbeitung unverändert.

## Tagesablauf

1. „Tag erfassen“ öffnet den heutigen Tag. Für Nachträge zuerst das Datum wählen. Beim Wechsel des Datums werden ungespeicherte Eingaben verworfen.
2. Tatsächliche Minuten pro Fach eintragen. Jedes Fach zählt bis zu 40 % des Deep-Work-Ziels. Montag gilt ein Ziel von 120 Minuten je Fach, Donnerstag und Freitag 90 Minuten, sonst 180 Minuten. Gemini und Automationen zählen insgesamt je 10 %. Bereits erfasste Tage behalten beim Bearbeiten ihre damaligen Regeln.
3. Der Bonus wird ab 60 Minuten Fokus, Clean und 60 % korrigiertem Score aktiv. Maximal 10 Bonuspunkte, je 3 Punkte Abzug. Werte über 100 % sind möglich.
4. Speichern bestätigen. Einen bereits erfassten Tag erneut auswählen, um seine Eingaben zu bearbeiten. Stabile Tage erhöhen den Streak um eins, sonst halbiert er sich abgerundet. Eine Korrektur berechnet alle folgenden Fenster erneut.

## Daten und Sicherung

Beim ersten Start wird scores30.txt einmalig als Ausgangsbestand importiert. Ohne Datei startet die App mit 30 Nullwerten als Platzhaltern. Die alten Werte sind undatiert und stehen vor allen neuen Tagen. Die Diagramme verwenden die letzten 7 oder 30 Einträge. Tage ohne Eintrag werden übersprungen.

Die SQLite-Datei dashboard.db enthält den Ausgangsbestand und alle neuen Einträge. Das Datum ist der Primärschlüssel. Vor einer Änderung entsteht dashboard.db.bak. Für die Wiederherstellung App schließen, die aktuelle Datenbank separat sichern und die Kopie der Sicherung in dashboard.db umbenennen. Bei einem Rechnerwechsel die Datenbank bei geschlossener App mitnehmen. Daten sind lokal und unverschlüsselt.

„TXT exportieren“ aktualisiert scores30.txt für das C-Programm und sichert eine bestehende Datei als scores30.txt.bak. Der Export enthält nur die letzten 30 Werte und die Rekorde samt Streak. Die Datenbank bleibt vollständig. Optionale persönliche Texte stehen in private.properties (UTF-8, Schlüssel personal, exercise, supplements). Diese Dateien sind von Git ausgeschlossen.

## Aufbau

- Main.java enthält JavaFX-Fenster und Eingabevalidierung. style.css definiert das Design.
- Score.java berechnet die Punkte in Hundertsteln gemäß tag.c.
- History.java berechnet Statistik, Rekorde und Streak und liest und schreibt das alte Textformat.
- Store.java verwaltet die SQLite-Tabellen legacy, baseline und days sowie Sicherungen.
- DashboardTest.java prüft Grenzwerte, Import, Korrekturen, Neustart und Export.

Grundlage ist das bereitgestellte C-Programm tag.c. Eingesetzt werden [OpenJFX](https://openjfx.io/), [SQLite JDBC](https://github.com/xerial/sqlite-jdbc) und [JUnit](https://junit.org/).

## Windows-Installation und Updates ab 1.1.0

Lade [Performance-Dashboard-Setup.exe](https://github.com/belhsenstiti1234-source/Performance-Dashboard/releases/latest/download/Performance-Dashboard-Setup.exe) aus dem neuesten stabilen Release. Das ältere Setup ohne Update-Funktion benötigt einmalig das neue Setup. Schließe vorher alle Dashboard-Fenster. Das Setup enthält Java und JavaFX für Windows x64, erstellt eine Desktop-Verknüpfung und ist nicht digital signiert.

Bei vorhandener Cloud-Datenbank in `%LOCALAPPDATA%\PerformanceDashboardSync` verwendet der Windows-Launcher diese weiter. Sonst nutzt die installierte App `%LOCALAPPDATA%\PerformanceDashboard\Data` für SQLite, Sicherung und TXT-Export. Dieser Ordner bleibt bei Aktualisierung und Deinstallation erhalten. Beim ersten Start ohne Datenbank kannst du eine Kopie aus dem Projekt übernehmen. Die Entwicklungsversion aus IntelliJ oder Start.bat arbeitet weiterhin im Projektordner. Lokale Dateien bleiben getrennt. Nur bei Anmeldung mit demselben Konto erfolgt ein Abgleich über Supabase.

Die App prüft beim Start im Hintergrund die öffentliche Datei update.properties bei GitHub. Bei Verbindungsproblemen bleibt das Dashboard benutzbar. „Updates prüfen“ wiederholt die Anfrage. Es werden keine Scores übermittelt. Ein neues Setup wird nach Zustimmung aus dem passenden Versionstag geladen und per SHA-256 mit dem Manifest verglichen. Das prüft die Integrität, ersetzt keine unabhängige Signatur. Speichere offene Eingaben vor der zweiten Bestätigung. Sie startet das Setup und beendet die App. Nach einem Abbruch kannst du die Prüfung wiederholen.

## Version veröffentlichen

1. In pom.xml die Projektversion und in src/main/resources/version.txt dieselbe neue Version im Format X.Y.Z eintragen.
2. Änderungen gemeinsam nach main bringen. Der Workflow Windows release reagiert auf die Änderung der Versionsdatei. Alternativ lässt er sich unter Actions manuell starten, solange der Tag noch nicht veröffentlicht wurde.
3. Der Ubuntu-Runner führt Maven-Tests aus, prüft die Prüfsummen von Zulu FX und SQLite JDBC, baut Launcher und Setup mit NSIS und veröffentlicht das Setup mit update.properties. Bereits veröffentlichte Versionen nicht überschreiben.

Für einen lokalen Build unter Linux in einem frischen Checkout mit JDK 21, Maven, NSIS, curl und unzip den Befehl `bash packaging/build.sh` verwenden. Der Build übernimmt nur das kompilierte Programm, SQLite JDBC und die Windows-Runtime.
