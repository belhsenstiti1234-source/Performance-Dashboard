# Performance Dashboard

JavaFX-Desktop-App für den Daily Identity Score mit sieben Tagesmodi, Live-Vorschau, Wochen- und Monatsvergleich. Alle Daten liegen lokal im Projektordner.

## Start

- Windows x64 mit JDK 21 im PATH – Start.bat doppelklicken. Beim ersten Start werden JavaFX und SQLite JDBC von Maven Central geladen und anhand ihrer SHA-256-Prüfsummen kontrolliert. Falls Windows die PowerShell-Datei sperrt, verwende Maven.
- Windows, Linux und macOS mit JDK 21 und Maven – im Projektordner `mvn clean test javafx:run` ausführen. In IntelliJ die pom.xml als Maven-Projekt öffnen und das Ziel javafx:run starten.
- Tests separat mit `mvn test` ausführen. Die App benötigt keinen Datenbankserver.

## Tagesablauf

1. „Tag erfassen“ öffnet den heutigen Tag. Für Nachträge zuerst das Datum wählen. Beim Wechsel des Datums werden ungespeicherte Eingaben verworfen.
2. Modus und tatsächliche Zeiten eintragen. Prüfe die vorbelegten Uhrzeiten. Die Schichtmodi verwenden wie das C-Programm feste Minutenstufen bis 120.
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
