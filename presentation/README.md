# PAPO-Präsentationen

Zwei getrennte, gekürzte Präsentationen mit gemeinsamem Theme und lokalem reveal.js.
Die vorherigen 35 Folien sind auf insgesamt 25 reduziert. Die Zeiterfassung bleibt außerhalb der Präsentationen.

## 1. Allgemeiner Projektüberblick — 17 Folien

Öffnen: [Projektüberblick](mvp-deck/index.html).

Für die Vorstellung des Projekts, unabhängig vom aktuellen Sprint. Überarbeitet nach der
Besprechung vom 16.11.2026:

| Kritik 16.11. | Umsetzung |
|---|---|
| Offizieller Titel, B2B und B2C | Titelfolie „Koordinationssoftware für Partner-Vertriebsmodelle“, B2B- und B2C-Bestellportal |
| Team am Anfang vorstellen, Ziel bestmögliche Diplomarbeit | Neue Folie 2 „Team“ mit Rollen und Ziel |
| Kernprozess (Folie 3) anschauen | Ablauf Werben → Bestätigen → Bestellen (Telefon/E-Mail oder Webshop) → Distributor erhält alles elektronisch |
| Homepage fehlt (Folie 5), Landingpage gehört dazu | Funktionsumfang um Webshop und Homepage ergänzt, eigene Landingpage-Folie |
| Folie zu Vorteilen des Webshop-Baukastens, Vergleich mit Jimdo/Wix | Baukasten-Folie mit Screenshot und Vergleichstabelle |
| Digitale Souveränität „Topfen“, nur eine Folie, Punkte einzeln einblenden | Eine Folie: Abhängigkeiten von US-/chinesischen Drittanbietern reduzieren, Open Source, Git und Docker; fünf Punkte als Fragments |
| Tech-Stack schöner | Kacheln statt Tabelle, ergänzt um Caddy, Docker, GitHub Actions |
| End-Folie fehlt | Zusammenfassung der fünf wichtigsten Punkte als letzte Folie |

Zweite Runde (30.11.2026, Chris): Use Case zeigt zwei Wege (Partner im Portal, Endkunde im
Webshop als Gast oder mit Kundenkonto), Tech-Stack als Schichten mit Betriebsspalte,
Architektur als Diagramm inklusive `/shop` und GitHub Actions, Screenshots von
Artikelverwaltung und Partner-Dashboard neu aufgenommen. Öffentliche Shops sind auf der
Demo-VM noch per Schalter deaktiviert; in der Live-Demo daher den Baukasten zeigen.

Dritte Runde (26.12.2026, Protokoll vom 22.12.2026): Wortwiederholung auf der Titelfolie entfernt, neue Folie 2 „Mit PAPO
können Sie …“ mit sechs Punkten, danach Team (nur Chris und Tobias) und Tech-Stack. Der veraltete Provisionsprozentsatz
ist durch Karrierestufen ersetzt. Demo-Unternehmen: Alpenwerk Handels GmbH, siehe [Demo-Drehbuch](demo-drehbuch.md).

Entfernt: zweite Souveränitätsfolie, doppelte Kategorien-Screenshotfolie und der historische
GitHub-Stars-Hinweis. Alle Screenshots liegen unter `mvp-deck/assets/` (paportal.at, 30.11.2026,
Demo-Daten). Offen: Probedurchlauf mit Stoppuhr (Hinweis 16.11.), Formulierungen für die
Live-Demo stehen im [Demo-Drehbuch](demo-drehbuch.md), Abschnitt 7.

## 2. Sprint-Update — 8 Folien

Öffnen: [Sprint-Update vom 06.10.2026](sprint-deck/index.html).

1. Projektstand und aktuelle Demo-Grenzen.
2. Implementierte Stammdaten-/Nachweisfunktionen.
3. Implementierte Migrations-/Deployment-Absicherung.
4. Gewünschte, noch nicht umgesetzte Funktionen.
5. Nächster technischer Schritt und menschliche Abnahmen.
6. Firmenentscheidungen B-09: Geldbasis, Team, Zahlung und Regelversion.
7. Firmenentscheidungen B-09: Rechte, Affiliate, Punkte/Karriere und Bonus.
8. Weitere Firmen-/Betriebsfragen: Staging, BMD, Mails, B-03 und B-07.

Die acht B-09-Fragegruppen bleiben enthalten; vollständige Unterfragen und Belege:
[Projektstand](PROJEKTSTAND_2026-10-06.md) und
[Teamprovisions-Erkundung](../Specification/TEAM_COMMISSION_DISCOVERY.md).
Der Firmentermin ist noch nicht bestätigt; Empfehlungen sind keine Firmenfreigabe.

## Öffnen und Vorführen

Die jeweilige `index.html` im Browser öffnen. Kein Build-Schritt nötig.
Pfeiltasten blättern, `Esc` zeigt die Übersicht, `F` aktiviert Vollbild.
Auf kleinen Displays verwendet reveal.js seine Scrollansicht.

Beide Decks verwenden `mvp-deck/theme.css` und `mvp-deck/reveal/` gemeinsam;
keine neuen Abhängigkeiten, Webfonts oder CDN-Laufzeit. Die Browseraufnahmen liegen
unter `output/playwright/`. Für Weitergabe die Dateien im Repository-Verbund
behalten, nicht nur das einzelne HTML kopieren. Die Live-Anwendung braucht Netzwerk.

Das [Demo-Drehbuch](demo-drehbuch.md) bleibt für die Vorführung verfügbar.
Screenshot-/Fachabnahme durch Chris und Tobias bleibt davon getrennt.

## Nachweisgrenzen

Notiz und Steuerkennung wurden am 14.09. ergänzt; die Uhrzeit der Besprechung ist
nicht dokumentiert. Register/Nachweise und Migrationsfix folgten am 25.09.,
Deployment-Absicherung am 28.09.2026. Es wurden keine neuen Backendfunktionen
implementiert und keine neuen Firmenregeln festgelegt. Das bestehende Theme und
Tobias' Design bleiben unverändert. Keine neue angemeldete Live-Anwendungsabnahme.

## Prüfung der Aufteilung — 06.10.2026

- HTML-Struktur, 13 + 8 Folien und alle acht B-09-Fragegruppen geprüft.
- `node --check` für beide Inline-Skripte und `git diff --check` erfolgreich.
- Sieben lokale Ressourcen im Überblick, drei im Sprintdeck und 24 lokale
  Markdown-Ziele vorhanden; kein Clockify-/Stundeninhalt in beiden Decks.
- Beide Decks bei 1280 × 720 und 390 × 844 ohne Überlauf geprüft; Bilder,
  Pfeilnavigation und Übersicht funktionieren. Geänderte Folien visuell geprüft.
- Keine externen Requests oder JavaScript-Laufzeitfehler beim lokalen Laden.
  Direkte `file:`-Navigation ist im Browsertool gesperrt und nicht separat geprüft.
- Unabhängiger Inhaltsreview: Entscheidung zur Karriere-Geldwirkung korrekt
  gekennzeichnet. Keine neuen Firmenregeln, keine Anwendung implementiert.

## Kontextabgleich und Veröffentlichung — 07.10.2026

Chris hat Commit/Push/Merge der beiden Decks und Kontextdateien beauftragt.
Zuordnung zu PR #35 (Inhaltscommit `67a5acf`) über den Titel
`docs: publish split presentations and session context`; Merge und neuesten
Main-Workflow beim Wiedereinstieg prüfen. Der Sprint-Inhaltsstand bleibt 06.10.2026.
Ein neuer Lehrer-/Firmentermin und weitere fachliche Freigaben sind nicht bestätigt.

Erneut geprüft: `git diff --check`, gültige HTML-Struktur mit 13 + 8 Folien,
acht Firmenfragegruppen, `node --check` beider Inline-Skripte, sieben bzw. drei
lokale Deckressourcen und 31 lokale Markdown-Ziele. Alle drei aktiven Changes
bestehen `openspec validate <change> --strict`. Die globale Spec-Prüfung hatte
am 06.10.2026 24 bestehende Purpose-Platzhalterfehler; keine Spec-Bereinigung
oder neue Live-Anwendungsabnahme Bestandteil dieser Dokumentationsarbeit.
