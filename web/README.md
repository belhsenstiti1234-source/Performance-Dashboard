# Performance Dashboard für Handy und PC

Beide Geräte öffnen dieselbe Webadresse. Die bisherige Windows-App und dashboard.db bleiben separat. Es gibt keinen automatischen Import. Der Verlauf zeigt die letzten 30 erfassten Tage. Für die Eingabe wird Internet benötigt. Die App lädt die neuesten 1000 Tage.

## Einmalige Einrichtung

1. Unter https://supabase.com/dashboard ein neues Free-Projekt in der EU anlegen. Im SQL Editor den gesamten Inhalt von [setup.sql](setup.sql) einmal ausführen. Die Zugriffskontrolle trennt Einträge nach Benutzerkonto.
2. Unter Authentication die öffentliche Registrierung abschalten. Unter Users einen eigenen bestätigten Benutzer mit E-Mail und Passwort anlegen. Keine Zugangsdaten ins Repository schreiben.
3. Unter https://dash.cloudflare.com in Workers & Pages ein Pages-Projekt mit GitHub verbinden. Nur dieses Repository auswählen. Produktionsbranch `web-sync`, Stammordner `web`, Build `npm run build`, Ausgabe `dist`. Node 22.14 oder neuer einsetzen. Free-Tarif wählen.
4. Vor dem ersten Build in Pages die Umgebungsvariablen `VITE_SUPABASE_URL` und `VITE_SUPABASE_PUBLISHABLE_KEY` mit der Projekt-URL und dem Publishable Key aus Supabase Connect setzen. Niemals einen Secret- oder service_role-Schlüssel verwenden. Bei späteren Änderungen erneut deployen.
5. Die pages.dev-Adresse auf beiden Geräten öffnen und mit demselben Konto anmelden. Auf dem iPhone in Safari über Teilen zum Home-Bildschirm hinzufügen.

## Funktion prüfen

Auf beiden Geräten denselben Tag öffnen. Am Handy Minuten eintragen und speichern. Der PC sollte die Änderung über Realtime erhalten. Bei Verbindungsproblemen wird beim Fensterfokus und jede Minute neu geladen. Danach am PC korrigieren und am Handy prüfen. Bei parallelen Änderungen vor dem Laden des Serverstands eigene Eingaben separat notieren. Ungespeicherte Eingaben werden verworfen.

## Entwicklung

Im Ordner web mit Node 22.14+ `npm ci`, `npm test` und `npm run build` ausführen. Für lokale Tests die beiden Variablen in einer nicht eingecheckten .env.local setzen und `npx vite` starten. Ohne Konfiguration erscheint ein Einrichtungshinweis.
