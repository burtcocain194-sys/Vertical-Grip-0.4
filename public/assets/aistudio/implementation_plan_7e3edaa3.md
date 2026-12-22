# Vertical GRIP — Freies Klettern, Realistische Felsen, Lebensechte Charaktere & Ablass-Sequenz

Vertical GRIP wird komplett auf **freies Outdoor-Klettern** ohne Karrieremodus, Spielplatz, Bucht, Halle oder Vorstiegschein umgestellt. Neben den **4 individuellen Charakteren** (Julia, Sunny, Johnny, Gary), dem **Dual-Karussell-Startbildschirm**, der **interaktiven 3D-Felsauswahl**, **nahtlosen Felsen ohne Kachelmuster** und **lebensechten Charakteren (Haut, Textilmechanik, Haar-Physik)** erhält jede Route eine kurze **3D-Ablass-Sequenz** (je nach Erschöpfung schlapp im Seil oder jubelnd bei Erstbegehung/großer Herausforderung) samt fundierter **Leistungs-, UIAA-Empfehlungs- und Trainingsauswertung**.

## User Review & Critical Decisions

> [!IMPORTANT]
> Die direkte Prüfung aller 10 Felstexturen sowie der Haut- und Stofftexturen hat die exakten Ursachen für Kachelmuster und verwaschene Flächen gefunden (siehe Abschnitt *Diagnose der aktuellen Texturen*). Bitte prüfe den überarbeiteten Plan — danach starten wir direkt mit der Umsetzung.

- **Bestätigte Entscheidung 1 — Reines Outdoor-Erlebnis:** Karrieremodus, Spielplatz, Bucht, komplette Kletterhalle und Vorstiegschein entfallen vollständig. Alle 10 Kletterplätze mit 80 Routen sind direkt frei wählbar.
- **Bestätigte Entscheidung 2 — Dual-Karussell & 3D-Routenwahl:** Oben Charakter-Karussell (4 Charaktere mit Live-Skills, aufklappbare 5 Muskelgruppen & Gewicht in kg), darunter Kletterplatz-Karussell (10 Natur-Felsen). Nach Auswahl eines Platzes schaut man sich den Felsen vor Ort in 3D an und tippt seine Route direkt an der Wand an.
- **Bestätigte Entscheidung 3 — 4 Charaktere & Kraftfaktor:** Julia (175 cm / 81 kg), Sunny (169 cm / 62 kg), Johnny (192 cm / 82 kg) und Gary (180 cm / 78 kg). Bei Frauen wird maximale Kraft weiterhin als `100` angezeigt, in der Physik jedoch mit Faktor `0,7` berechnet.
- **Neu aufgenommen — Felsen-Qualität an allen 10 Plätzen:** Beseitigung aller sichtbaren Kachelmuster, harten Fotoschatten und verwaschenen Bereiche durch ent-kachelte Texturen, stochastisches Anti-Tiling im Shader und hochauflösende Mikro-Felsdetails.
- **Neu aufgenommen — Lebensechte Charaktere:** Menschliche Gesichter, echte Hauttextur mit warmem Lichtdurchschein, Stofftexturen mit Falten-/Beugemechanik und Schattenwurf sowie echte Feder-Dämpfer-**Haarphysik** bei Bewegung, Sprüngen, Ablassen und Stürzen.
- **Neu aufgenommen — 3D-Ablass-Sequenz & Leistungsauswertung:** Nach jeder Route wird der Kletterer sichtbar im Seil abgelassen (schlapp bei Erschöpfung, jubelnd bei Erstbegehung oder hoher Herausforderung, entspannt bei Routine). Danach folgt die Auswertung mit **Leistungsnote (Skills vs. Routenschwierigkeit)**, **passender UIAA-Empfehlung** und **kompletter Trainingsfortschritt-Aufschlüsselung**.
- **Offenes Detail — Trainings-Minispiele (Slackline / Reaktion / Laufband):** Sollen diese drei optional über einen dezenten Button erreichbar bleiben? *Empfehlung:* Ja, unauffällig im Header behalten, ohne den Startbildschirm zu überladen.

## Diagnose der aktuellen Texturen (Prüfergebnis)

| Bereich | Gefundene Ursache | Auswirkung im Spiel |
| --- | --- | --- |
| **Sonnenbogen & Salzgrat (letzte 2 Plätze)** | Direkt aus Smartphone-Fotos ausgeschnitten — starke harte Sonnenschatten und **keine nahtlosen Ränder** | Deutliche Gitterkanten und immer gleiche Schattenhöhlen auf 29 m Breite |
| **Gezeitenkarst** | Foto-Ausschnitt mit starkem Hell-/Dunkel-Gefälle und nicht-nahtlosen Rändern | Wiederkehrende dunkle Flecken-Reihen |
| **Südsektor, Mittelpfeiler, Westwand, Ostgrotte** | Die Texturen enthalten **bereits intern ein 2×2-Raster** (vierfach kopiertes kleines Motiv, teils mit dreieckigem Schatten) | Stark künstliches Tapeten-Muster schon auf mittlere Distanz |
| **Alpengranit, Basaltpfeiler, Roter Canyon** | Niedrige Auflösung (`512×512`) und beim Roten Canyon ein auffälliger vertikaler Riss | Aus der Nähe weich/verwaschen bzw. gestreift |
| **Fels-Shader** | Ein einziges starres Kachel-Abfragen ohne Rotation, Versatz oder Großflächen-Variation | Vervielfacht jedes Muster über die gesamte Felswand |
| **Hauttextur & Kleidungstextur** | Beide nur `256×256`: Haut fast flaches Beige ohne Poren; Kleidung ein steifes Karo-Gitter ohne Falten/Gewebe | Wirkt plastikartig und künstlich; Gesichter bestehen aus groben Quadern; Haare sind starr |

## 1. Overview & Core Concept

- **Was die App macht:** Ein direktes, atmosphärisches 3D-Freikletterspiel an 10 realistischen Natur-Felsen (80 Routen) mit 4 einzigartig gestalteten Klettertypen.
- **Zielgruppe & Nutzung:** Alle, die ohne Karriere-Hürden sofort draußen klettern wollen — mit authentischer Felsoptik bis auf wenige Zentimeter Abstand und glaubwürdigen, lebendigen Charakteren.
- **Zentraler Mehrwert:** Echte Foto-Authentizität ohne Wiederholungsmuster, stimmungsvolle Natur (Wasserfälle, Seen, realistische Bäume) und Charaktere, deren Gesichter, Kleidung und Haare sich organisch anfühlen.

## 2. User Experience & Visual Design

### Wichtige Nutzerabläufe

1. **Startbildschirm (Dual-Karussell):**
   - Kompakter Header *Vertical GRIP* (`v0.2`), Hilfe-Icon und dezenter Hinweis nach Trainingspause (> 7 Tage) oder Klettertag.
   - **Oberes Karussell — Charaktere (4 Karten):** Live-Vorschau, Name, Größe in cm, Gewicht in kg, Skillbalken; Tipp auf *Kraft* öffnet die 5 Muskelgruppen, Tipp auf *Gewicht* zeigt Basis / Muskeln / Fettpolster.
   - **Unteres Karussell — Kletterplätze (10 Karten):** Naturfoto, Name, UIAA-Bereich, Natur-Highlight (*Wasserfall*, *Bergsee*, *Küste*, *Kiefernwald*) und geschaffte Routen (`/ 8`).
2. **Vor Ort am Fels (Interaktive 3D-Routenwahl):**
   - Vollbild-3D-Felswand mit kompletter Naturkulisse, frei seitlich schwenk- und zoombar.
   - Projizierte, anklickbare UIAA-Marker (`48×48 dp`) direkt an den 8 Linien; Antippen hebt die Linie hervor, zentriert die Kamera und öffnet die schlanke Startkarte mit **Klettern-Button**.
3. **Klettern am Fels:**
   - Aufgeräumtes HUD mit Höhe, Zeit, Exen und kompaktem Puls (BPM) ohne separates Adrenalin-Element.
4. **3D-Ablass-Sequenz (ca. 3–4,5 Sekunden, per Tipp überspringbar):**
   - Nach Erreichen des Umlenkers (oder beim Beenden/Ablassen einer Route) fährt das Seil sichtbar durch den Haken und die Kamera begleitet den Kletterer sanft hinunter bis zum Boden.
   - **Zustandsabhängige Haltung & Stimmung:**
     - **Schlapp & erschöpft** (niedrige Restenergie / hoher Ø Puls / ausgepumpte Unterarme): zurückgelehnter Oberkörper, locker herabhängende Arme, leicht geneigter Kopf, sanftes Pendeln im Seil.
     - **Jubelnd & stolz** (erste Bezwingung der Route **oder** besonders hohe Herausforderung im Verhältnis zu den eigenen Skills): hochgerissene Arme/Fäuste, aufrechte Haltung, kleine Jubelbewegung bis zur Landung.
     - **Entspannt & routiniert** (souveräne Wiederholung): ruhige Sitzposition im Gurt mit lockerer Handführung am Seil.
   - Haar-Physik und Textilspannung reagieren dabei live auf die Abwärtsbewegung und die Landung.
5. **Erweiterte Auswertung nach dem Ablassen:**
   - **Leistungsbewertung (Punkte & Prädikat):** Verrechnet die tatsächliche Begehung (Stürze, Zeit, saubere Züge, Pulsverlauf) gegen das Verhältnis aus **eigenen effektiven Skills (inkl. 0,7×-Kraftfaktor bei Frauen)** und **Schwierigkeitsgrad der Route**.
   - **Persönliche UIAA-Empfehlung:** Klare Einschätzung, welcher Schwierigkeitsgrad aktuell optimal passt (z. B. *„Passend: UIAA 4 bis 5+ · Herausforderung: 6-“*), frisch berechnet mit den neuen Skills.
   - **Trainingsfortschritt-Aufschlüsselung:** Alle 5 Bewertungskategorien (*Bewegungen, Anstrengung, Mut, Ausdauer, Dehnung*), **Ø Puls (BPM)**, **Fett-Änderung in kg** sowie **Vorher → Nachher Zuwächse** für alle Skills und die **5 Muskelgruppen** (Unterarm, Oberarm, Oberschenkel, Waden, Rumpf).
   - Direkte Aktionen: **Zurück zur 3D-Felsansicht**, **Nochmal klettern** oder **Nächste Route**.

### Realistische Felsen an allen 10 Kletterplätzen

- **Textur-Aufbereitung & Ent-Schattung:** Alle 10 Felstexturen werden auf **nahtlose, schattenarme Hochkontrast-Kacheln** (`1024×1024` mit ausgewogener Helligkeit) gebracht — die beiden hochgeladenen Küstenfotos bleiben als echter Look erhalten, verlieren aber ihre harten Schattenblöcke und sichtbaren Ränder; die 2×2-Doppelmuster und `512×512`-Engpässe werden durch saubere, großflächige Einzelsegmente und hochauflösende Mikro-Gesteinsstruktur ersetzt.
- **Anti-Tiling im Fels-Shader:** Statt einer starren Wiederholung mischt der Shader **zwei versetzte, leicht gedrehte Ebenen plus eine großräumige Gesteinsschicht** (Multi-Scale Blending), ergänzt durch subtile mineralische Farbvariation (Flechten, Eisenoxid, Salzspuren, feuchte Bänder) und eine feinkörnige Nah-Struktur, die auch bei Nahaufnahme gestochen scharf bleibt.
- **Saubere Schärfe-Filterung:** Aktivierung von Mipmaps und anisotroper Texturfilterung, damit schräge Wände und Überhänge weder flimmern noch matschig wirken.

### Lebensechte 3D-Charaktere (Gesicht, Haut, Kleidung, Haar-Physik)

- **Menschliche Gesichter & Details:**
  - Weich geformte Augen (Sklera, farbige Iris, Pupille, obere Lidfalte/Wimpernrand), modellierte Nase mit Schattenansatz, natürliche Lippenkontur, sanfte Wangenwärme.
  - **Julia (w · 175 cm · 81 kg):** Etwas rundlichere Statur, weichere Hüft-/Taillenlinie, **braune gelockte Haare**, enganliegendes Oberteil und **matte Stretch-Leggings**. Start: Flex `23`, Kraft `29` (alle 5 Muskeln), Rest einstellig.
  - **Sunny (w · 169 cm · 62 kg):** Beine sichtbar muskulöser als Oberkörper, helle Haut mit **feinen Sommersprossen**, **blonde Haare**, **Brille mit großen Gläsern & dünnem Metallrahmen**, **türkiser Klettergurt**, lässige lockere Kleidung. Start: Balance `31`, Ausdauer `29`, Rest einstellig.
  - **Johnny (m · 192 cm · 82 kg):** Sehr groß, ausgeprägte Oberarme, südamerikanischer Teint, **schwarzer Kurzhaarschnitt**, **getönte Sonnenbrille**, **weißes Feinripp-Unterhemd**, **schwarze Hose mit roten Taschen**, **weißer Klettergurt**. Start: Oberarme `42`, Unterarme `21`, Mut `21`, Beine/Rumpf & Rest einstellig.
  - **Gary (m · 180 cm · 78 kg):** **Breite Schultern**, dezent **gewölbte Stirn**, **dunkelblonde lange Haare als Männer-Dutt**, **dunkelblonder Ziegenbart**, **Brille mit dünnem Rahmen**, **weinrotes T-Shirt**, **lange gelbe Hose mit schwarzen Knieverstärkungen**, **blauer Klettergurt mit gelben Akzenten**, **blaue Schuhe mit weißem Emblem, schwarzer Sohle & neon-orangener Fersenschlaufe**. Start: Mut `23`, Balance `27`, Unterarme `19`, Rest einstellig.
- **Haut-Textur & Subsurface-Wirkung:** Hochauflösende Haut-Mikrotextur (feine Poren & natürliche Tonalität) kombiniert mit warmem Wrap-Diffuse-Licht und sanfter Durchschein-Tönung an Ohren, Armen und Wangen — kein flaches Plastik mehr.
- **Kleidung mit Textilmechanik & Schatten:**
  - Austausch des alten Karo-Gitters durch **echte stoffspezifische Texturen** (Feinripp-Jersey für Johnnys Unterhemd, Baumwoll-Twill für Hosen/T-Shirts, feiner Stretch-Strick für Julias Leggings, abriebfestes Gewebe an Garys Knien).
  - **Falten- & Schatten-Mechanik:** Gelenkwinkel (Ellbogen, Knie, Hüfte, Schulter) erzeugen dynamisch abgedunkelte **Beugefalten, Stoff-Kompressionswellen und Kontaktschatten** unter Gurt, Träger, Kragen und Ärmelsaum. Weiches **Fabric-Sheen-Streiflicht** unterscheidet Matte Baumwolle von Stretch-Leggings und glänzendem Gurtband.
- **Echte Haar-Physik (Feder-Dämpfer-System):**
  - Mehrteilige **Strähnen-/Volumen-Physik** pro Charakter, angetrieben von Schwerkraft, Kopfneigung, Bewegungsgeschwindigkeit, Sprung und Sturz:
    - **Julia:** Weich federnde braune Lockenbüschel seitlich und am Hinterkopf mit individuellem Schwingversatz.
    - **Sunny:** Langes blondes Haar in einer mehrgliedrigen Pendelkette, das beim Vorlehnen leicht über die Schulter fällt und beim Sturz nachzieht.
    - **Gary:** Gebundener Männer-Dutt plus lockere Nacken-/Schläfensträhnen mit gedämpfter Nachbewegung.
    - **Johnny:** Präzise, dichte Kurzhaar-Geometrie mit feiner Strähnenstruktur und natürlichem Glanzlicht.

### Aufgewertete Natur-Kletterplätze

- **Fotorealistische Bäume:** Geschichtete Rindenstämme und verzweigte Kronen mit dichter, texturierter Blatt-/Nadelstruktur statt einfacher Kegel.
- **Wasserfälle & Seen:** Animierte, schäumende Wasserfälle mit Gischt sowie leicht wellige, spiegelnde Berg- und Küstenseen mit Ufersteinen, Schilf und Wildblumen.
- **Individuelle Lichtstimmung:** Angepasste Sonnenhöhe, Nebelbänder und Himmelsfärbung je nach Region (Alpen, Canyon, Küste, Basalt).

## 3. Key Product Decisions & Trade-Offs

- **Kombination aus Textur-Reparatur & Shader-Anti-Tiling:**
  - *Gewählter Ansatz:* Wir bereinigen die Bilddateien direkt (entfernen harte Fotoschatten & 2×2-Doppelmuster, schärfen die Details) **und** ergänzen im Fels-Shader gedrehtes Zweischicht-Sampling mit großräumiger Mineral-Variation.
  - *Warum:* Nur Shader-Tricks retten keine Bilder mit riesigem Schatten-Dreieck — und nur neue Texturen reichen auf einer 29 m breiten Wand nicht gegen Wiederholungsmuster. Die Kombination liefert ruhige, echte Felsflächen auf jeder Entfernung.
- **Geschlechtsabhängiger Kraftfaktor (0,7× für Frauen):**
  - *Gewählter Ansatz:* UI zeigt für alle fair `5..100`; in der Physik-Berechnung gilt bei Frauen `0,7f` für maximale Kraft, Muskel-Ermüdungsresistenz und dynamische Züge.
  - *Warum:* Exakte Umsetzung deiner Vorgabe ohne verwirrende Begrenzung in der Anzeige.
- **Exakte Startgewichte (kg) & Charakter-Basis:**
  - *Gewählter Ansatz:* Individuelle Skelett-/Grundmasse pro Charakter, sodass Julia (`81 kg`), Sunny (`62 kg`), Johnny (`82 kg`) und Gary (`78 kg`) exakt starten und sich durch Muskelaufbau/Fettverbrennung realistisch weiterentwickeln.
- **Echtzeit-Performance auf Smartphones trotz höherer Detailtreue:**
  - *Gewählter Ansatz:* Die Haar-Physik läuft über eine leichte 3- bis 4-Segment-Feder-Dämpfer-Kette pro Strähnengruppe, Textilfalten entstehen direkt im Shader aus Gelenkwinkel + Falten-Normalen, und das Fels-Anti-Tiling nutzt nur zwei geschickt versetzte/gedrehte Zugriffe plus prozedurale Großflächen-Variation.
  - *Warum:* Deutlich lebendigere Optik ohne Ruckler oder Abstürze auf mobilen GPUs.
- **Ablass-Sequenz als überspringbare Physik-/Kamera-Phase:**
  - *Gewählter Ansatz:* Eigene kurze Animationsphase (`LOWERING`) auf derselben 3D-Szene, gesteuert über den tatsächlichen Erschöpfungszustand, den Erstbegehungs-Status und die Challenge-Differenz (Routen-Anspruch minus effektives Skill-Level).
  - *Warum:* Nahtloser Übergang ohne Ladebildschirm, spürbare emotionale Belohnung nach harten Routen und jederzeit per Tipp überspringbar für schnelles Weiterklettern.
- **Faire Leistungsnote & UIAA-Rechner:**
  - *Gewählter Ansatz:* Eine zentrale Bewertungsfunktion verknüpft den **effektiven Gesamt-Skillwert** (inkl. `0,7×` Kraftfaktor bei Frauen, aktuellem Gewicht und 5 Muskelgruppen) mit der UIAA-Schwierigkeit der Route. Daraus entstehen sowohl die Leistungsnote als auch die empfohlene UIAA-Spanne (*Komfort / Optimal / Herausforderung*).
  - *Warum:* Transparente Rückmeldung, welche Routen sich gerade lohnen — ohne Raten im Menü.

## 4. Technical Architecture & Data Strategy

### Architektur- & Komponentenübersicht

```text
┌────────────────────────────────────────────────────────────────────────────┐
│                         Vertical GRIP (Compose)                            │
├─────────────────────┬───────────────────────┬──────────────────────────────┤
│  Start-Bildschirm   │  Vor Ort am Fels (3D) │   Klettern → Ablassen →      │
│ ┌─────────────────┐ │ ┌───────────────────┐ │       Auswertung             │
│ │ Charakter-      │ │ │ 3D-Fels(Anti-Tile)│ │ ┌──────────────────────────┐ │
│ │ Karussell (4)   │ │ │ +Bäume/See/Wasser │ │ │ 3D-Klettern & Puls-HUD   │ │
│ ├─────────────────┤ │ ├───────────────────┤ │ ├──────────────────────────┤ │
│ │ Kletterplatz-   │ │ │ Projizierte UIAA- │ │ │ 3D-Ablass-Sequenz        │ │
│ │ Karussell (10)  │ │ │ Marker+Startkarte │ │ │ (Schlapp / Jubel / Ruhig)│ │
│ └─────────────────┘ │ └───────────────────┘ │ ├──────────────────────────┤ │
│                     │                       │ │ Note · UIAA-Empfehlung · │ │
│                     │                       │ │ Trainings-Aufschlüsselung│ │
│                     │                       │ └──────────────────────────┘ │
└──────────┬──────────┴───────────┬───────────┴──────────────┬───────────────┘
           │                      │                          │
           ▼                      ▼                          ▼
┌────────────────────────────────────────────────────────────────────────────┐
│               ClimbingViewModel & State (StateFlow)                        │
│  Aktiver Charakter · Kraftfaktor (0.7/1.0) · Erstbegehung · Leistungs-Calc │
└──────────┬─────────────────────────────────────────────────┬───────────────┘
           │                                                 │
           ▼                                                 ▼
┌──────────────────────────────┐     ┌───────────────────────────────────────┐
│   Lokale Room-Datenbank      │     │       OpenGL ES 3.0 3D-Engine         │
│  • 4 Charakter-Fortschritte  │     │  • Anti-Tiling Fels-Shader +          │
│    (5 Muskeln, Fett, Pause)  │     │    Mipmaps/Aniso + Makro-Variation    │
│  • Routen-Bestzeiten (80)    │     │  • Haut-SSS, Stoff-Falten-Shader      │
│    inkl. Erstbegehungs-Check │     │    & echte Textil-Texturen            │
│  • Saubere DB-Migration      │     │  • Feder-Dämpfer Haar-Physik          │
└──────────────────────────────┘     │  • Ablass-Pose & Seil-Führung         │
                                     │  • Natur: Bäume, Wasserfall, Seen     │
                                     └───────────────────────────────────────┘
```

### Datenmodell & Zustände

- **Charakter-Profil:** Geschlecht (`strengthFactor` `0.7f`/`1.0f`), exakte Körpergröße (cm), individuelles Basisgewicht (kg), Start-Fettpolster, 5 Muskelgruppen, detaillierte Gesichts-/Frisur-/Brillen-/Bart-/Kleidungs-/Gurt-/Schuh-Parameter.
- **Haar-Physik-Zustand:** Pro Charakter mehrere Strähnen-/Locken-/Zopf-Segmente mit Position, Geschwindigkeit, Rückstellfeder, Dämpfung und Wand-/Schulter-Kollision — aktualisiert in jedem Physik-Frame (auch während Ablassen und Stürzen).
- **Textil-Material-Parameter:** Stofftyp (Feinripp, Baumwolle, Stretch-Leggings, Ripstop), Faltenstärke, Weichheit/Sheen und aktive Beugewinkel für Schulter, Ellbogen, Hüfte und Knie.
- **Ablass- & Bewertungs-Zustand:** `LoweringMood` (`EXHAUSTED_LIMP`, `CELEBRATING`, `CALM_ROUTINE`), Fortschritt `0..1` der Ablass-Sequenz, Erstbegehungs-Flag, berechnete **Leistungsnote** (Skills inkl. `0,7×` vs. Routen-Schwierigkeit), **UIAA-Empfehlung** (*Komfort / Passend / Herausforderung*) und **Trainings-Delta** (Vorher → Nachher für alle Skills & 5 Muskelgruppen + Fett-Delta in kg).
- **Fels- & Natur-Profil (10 Plätze):** Nahtlos aufbereitete Primär-/Sekundär-Texturen, Anti-Tiling-Skalierung, Mineral-Farbtönung, Baumart/Dichte, Wasserfall- & Seeparameter sowie Lichtstimmung.
- **Persistenz:** Saubere Room-Migration auf die 4 neuen Charaktere unter Beibehaltung der 80 Routen-Bestzeiten (inkl. Prüfung auf Erstbegehung).

### Interaktive Zustandsübergänge

- **Charakter wechseln:** Seitliches Wischen/Tippen im oberen Karussell aktualisiert sofort Vorschau, Skills, kg-Gewicht, Haar-/Kleidungs-Style und empfohlene Routen-Farben.
- **Kletterplatz öffnen & Route wählen:** Tipp im unteren Karussell lädt den Felsen mit Anti-Tiling-Textur, Wasserfall/See und Bäumen in 3D; Wischen schwenkt die Kamera entlang der 8 Linien; Tipp auf einen Marker öffnet die untere Startkarte; **Klettern** startet direkt an derselben Wand.
- **Route beenden / Umlenker erreicht:** Startet nahtlos die **3D-Ablass-Sequenz** (per Tipp überspringbar) mit passender Haltung (schlapp/jubelnd/entspannt) und öffnet am Boden automatisch die **erweiterte Auswertungskarte** mit Leistungsnote, UIAA-Empfehlung und Trainingsfortschritt.
- **Zurück:** Saubere Rückkehr von *Auswertung / Klettern* → *3D-Felsansicht* → *Startbildschirm*; keine verwaisten Karriere- oder Hallen-Menüs.
