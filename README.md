# InteractiveSystem

InteractiveSystem ist ein digitales Lagerverwaltungssystem zur Verwaltung von Lagerbeständen, Ausleihen und Rückgaben. Durch flexible Speicheranbindungen, automatisierte Abläufe, Packlisten, QR-Code-Etikettierung und verschiedene Exportmöglichkeiten ermöglicht es eine strukturierte und effiziente Organisation mehrerer Lager innerhalb einer einzigen Anwendung.

## ✨ Funktionen

### 📦 Lagerverwaltung & Packlisten
- **Mehrere Lager:** Verwaltung mehrerer Lager innerhalb einer einzigen App.
- **Individuelle Sortierung:** Sortierung der Gegenstände nach Inventarnummer, Kategorie oder Marke.
- **Packlisten (Room-DB):** Erstellung, Verwaltung und persistente Speicherung von Packlisten in einer relationalen Datenbank.
- **Sammel-Ausleihe & Rückgabe:** 1-Klick-Ausleihe und -Rückgabe von gesamten Packlisten für Personen oder Klassen/Gruppen.
- **QR-Code Etiketten-PDF:** Generierung von druckbaren DIN-A4 Etiketten-Druckbögen (3x7 Raster) mit QR-Codes, Artikeldetails und Schnitträndern.
- **NFC- und QR-Code-System:** Identifikation und Verwaltung von Gegenständen mithilfe von NFC-Tags und QR-Codes.

### 🔄 Ausleih-, Rückgabe- und Logsystem
- **Wer hat was & Überfällige Rückgaben:** Nachverfolgung von Ausleihern (Person/Klasse) und ein eigener Tab für überfällige Ausleihen (> 7 Tage) im Log-System.
- **Eigene Ausleihen und Rückgaben:** Übersicht über persönliche Ausleih- und Rückgabevorgänge (mit echten Benutzernamen).
- **Ausführliches Logsystem:** Nachvollziehbare Protokollierung aller Vorgänge.
- **Automatisches Ausblenden von Rückgaben:** Abgeschlossene Rückgaben werden nach drei Tagen aus der Standardübersicht ausgeblendet.

### 💾 Speicherverwaltung & Synchronisation
- **Flexible Speicherorte:** Anbindung von Speicherorten über WebDAV, FTP, SFTP und SMB.
- **Robustes Multi-Device Sync:** Non-destruktives Mergen von Daten bei Parallelarbeit (verhindert Datenverlust bei Offline-Nutzung).
- **Einstellbarer Backup-Rhythmus:** Konfigurierbare Intervalle (6h, 12h, 24h, 48h) für automatische Hintergrund-Backups.
- **Rollbacksystem:** Wiederherstellung vorheriger Zustände über bis zu fünf Cloud-Backups.

### 🔐 Sicherheit & Personalisierung
- **Individuelle Farb-Themes (Google Pixel Style):** Per-User Farbauswahl (Material You / Dynamic Color, Blau, Grün, Orange, Purpur, Schiefer) sowie Hell/Dunkel-Modus.
- **In-App Benutzerverwaltung:** Admins können direkt in der App neue Benutzer anlegen und löschen.
- **Sichere Authentifizierung:** Administratorpasswort mit starken Richtlinien und vierstellige Nutzer-PIN / 2FA.
- **Sicherheitsvorkehrungen:** Strikte TLS-Prüfung, deaktiviertes App-Backup (`allowBackup=false`) und gesicherter CSV-Export (UTF-8 BOM, Formelschutz).

### 📄 Exportmöglichkeiten
- **CSV-Export:** Excel-kompatibler Export (mit UTF-8 BOM und Formula-Injection-Schutz).
- **Lagerbericht PDF:** Detaillierte PDF-Dokumente für Lagerbestände und Protokolle.
- **QR-Code Etiketten-PDF:** Druckbögen für Inventar-Labels.

## 🗂️ Unterstützte Speicherprotokolle

| Protokoll | Beschreibung |
|---|---|
| WebDAV | Zugriff auf kompatible WebDAV-Speicher |
| FTP | Verbindung über das FTP-Protokoll |
| SFTP | Verschlüsselte Dateiübertragung über SSH |
| SMB | Zugriff auf Netzwerkfreigaben |

## 🛠️ Funktionsübersicht

| Bereich | Funktionen |
|---|---|
| Lagerverwaltung | Mehrere Lager, Sortierung, Packlisten, Etiketten-PDF |
| Ausleihe | Sammel-Ausleihe, überfällige Rückgaben, persönliche Übersicht |
| Rückgabe | Sammel-Rückgabe, automatisches Ausblenden |
| Protokollierung | Logsystem mit Benutzernamen und Status-Filtern |
| Sicherheit & Themes | Benutzerverwaltung, starkes Passwort, per-User Farb-Themes (Pixel Style) |
| Sync & Backups | Non-destruktives Multi-Device Sync, einstellbarer Backup-Rhythmus |
| Identifikation | NFC- und QR-Code-System |
| Datenexport | CSV, Lager-PDF und QR-Etiketten-PDF |

## 🎯 Ziel

InteractiveSystem vereint Lagerverwaltung, Ausleihprozesse und Bestandsdokumentation in einer zentralen, modernen Anwendung für Schulen, Vereine und Unternehmen.
