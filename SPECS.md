# Projekt-Spezifikation: Kurzstrecken-Lieferdienst-Software (Letzte Meile)

**Dokumententyp:** Anforderungsbeschreibung (Requirements) & Technisches Konzept

**Zielgruppe:** Interne Kurzstrecken-Lieferdienste (z. B. Picknick, Flaschenpost, Großhandel, Apotheken)

**Tech-Stack:** Angular, Spring Boot, PostgreSQL/PostGIS, OSRM, VROOM, Mapbox

---

## 1. Anforderungsbeschreibung (Requirements)

### 1.1 Funktionale Anforderungen

**A. Routenplanung & Optimierung (Kernfeature)**

* **FR-01 (Stopp-Import):** Das System muss Adressen/Aufträge (inkl. Gewicht, Volumen, optionalem Zeitfenster und Kundenkontakt) per CSV/Excel-Upload oder API importieren können.
* **FR-02 (Reihenfolgen-Optimierung):** Automatische Verteilung der Stopps auf verfügbare Fahrzeuge unter Berücksichtigung von Ladekapazität, Zeitfenstern und maximaler Schichtdauer.
* **FR-03 (Right-Turn-Bias):** Das Routing muss Linksabbiegevorgänge und Wendemanöver (U-Turns) mit künstlichen Zeitstrafen belegen, um Routen mit maximalem Rechtsabbiege-Anteil zu bevorzugen (Zeitersparnis & geringeres Unfallrisiko).
* **FR-04 (LIFO-Packliste):** Ausgabe einer rückwärts sortierten Beladeliste pro Fahrzeug (Stopp #1 muss ganz hinten an der Ladetür stehen).

**B. Disposition & Live-Karte**

* **FR-05 (Live-Tracking):** Darstellung aller aktiven Fahrzeuge in Echtzeit auf einer interaktiven Mapbox-Karte.
* **FR-06 (Fortschritts-Status):** Farbliche Kennzeichnung von Touren/Stopps (z. B. Grün = im Zeitplan, Gelb = leichter Verzug, Rot = Zeitfenster in Gefahr).
* **FR-07 (Dynamisches Re-Routing):** Disponenten müssen Stopps per Drag & Drop oder Klick auf einen anderen Fahrer verschieben können; die betroffenen Routen werden daraufhin automatisch neu berechnet.

**C. Geofencing & Automatisierung**

* **FR-08 (Kunden-Geofences):** Automatische Erstellung eines virtuellen Radius (z. B. 250–300 m) um jede Lieferadresse.
* **FR-09 (Vorab-Benachrichtigung):** Beim *Eintritt* in den Geofence wird eine automatische Benachrichtigung (SMS/Push/E-Mail-Stub) an den Kunden ausgelöst (*„Lieferung in ca. 2 Min. da“*).
* **FR-10 (Auto-Completion):** Beim *Verlassen* des Geofences nach einem Stopp kann die Lieferung automatisch als „abgeschlossen“ markiert werden (Fallback, falls der Fahrer die Bestätigung vergisst).

**D. Fahrer-Ansicht (Minimalistisch)**

* **FR-11 (Ein-Klick-Navigation):** Anzeige des nächsten Stopps mit minimalem UI und direktem Start der Navigation.
* **FR-12 (Status-Meldung):** Zwei große Aktions-Buttons: *„Zugestellt“* (optional mit Foto/Signatur) und *„Nicht angetroffen“*.

### 1.2 Nicht-funktionale Anforderungen

* **NFR-01 (Performance):** Die Routenoptimierung für eine Flotte mit 10 Fahrzeugen und ~500 Stopps sollte typischerweise in unter 5–10 Sekunden abgeschlossen sein.
* **NFR-02 (Echtzeitfähigkeit):** Positions-Updates der Fahrzeuge sollen ohne Page-Reload in der Disponenten-Karte aktualisiert werden (Latenz im Sekundenbereich).
* **NFR-03 (Datenschutz / DSGVO):** Fahrer-Tracking darf nur während aktiver Schichten/Touren stattfinden (kein Tracking außerhalb der Arbeitszeit).

---

## 2. Technische Umsetzungsidee

### 2.1 Systemarchitektur

Die Anwendung folgt einer klassischen Schichten-Architektur mit spezialisierten Docker-Containern für das Routing und die Optimierung:

```
[ Angular Frontend (Mapbox GL) ]
           │  ▲
    REST / │  │ WebSockets (STOMP)
           ▼  │
[ Spring Boot Backend ] ◄──► [ PostgreSQL + PostGIS ]
    │              │
    │ REST         │ REST
    ▼              ▼
[ VROOM ] ────► [ OSRM ]
(Optimierung)   (Routing & Right-Turn-Bias)

```

### 2.2 Rollen der einzelnen Komponenten

* **Angular (Frontend):**
* Nutzt `mapbox-gl` (bzw. einen schlanken Wrapper) für die Darstellung der Karte, Marker (LKWs/Transporter), Routen-Polylines und Geofence-Kreise.
* Verbindet sich per **WebSocket (STOMP)** mit dem Backend, um GPS-Positionen und Geofence-Events live auf der Karte zu bewegen.


* **Spring Boot (Backend / Orchestrator):**
* Zentrale Business-Logik: Auftragsverwaltung, Authentifizierung, Trigger für Geofence-Events und Kommunikation zwischen Datenbank, VROOM und OSRM.
* Nimmt GPS-Pings der Fahrer-App (oder eines Simulators) über einen REST-Endpunkt (`POST /api/tracking/location`) entgegen.


* **PostgreSQL + PostGIS (Datenbank):**
* Speichert Aufträge, Fahrzeuge, Routen und historische GPS-Punkte.
* PostGIS übernimmt die hochperformante Berechnung von Geofences über Funktionen wie `ST_DWithin(fahrer_punkt, kunden_geofence, radius_in_metern)`.


* **OSRM (Routing-Engine, Docker):**
* Berechnet die exakte Straßenführung (Turn-by-Turn) und die Distanz-/Zeitmatrizen für VROOM.
* **Konfiguration für Rechtsabbiegen:** Linksabbiege- und U-Turn-Strafen stehen im Fahrzeugprofil `docker/osrm/delivery.lua`. Sie werden beim Bau des Routing-Graphen eingerechnet und gelten daher für alle Anfragen, auch für die Matrizen von VROOM. Pro Anfrage lassen sie sich nicht ändern.
* Aktuell gibt es nur das Profil `car` (Transporter). LKW mit Höhen- oder Gewichtsgrenzen benötigen ein eigenes Profil.


* **VROOM (Optimierungs-Engine, Docker):**
* Löst das Vehicle Routing Problem (VRP).
* Bekommt von Spring Boot eine Liste von Fahrzeugen und Aufträgen (Jobs) sowie Zeitfenstern und Kapazitäten, nutzt OSRM im Hintergrund für die Zeitmatrix und liefert eine optimierte Stopp-Reihenfolge zurück.



---

### 2.3 Konkrete Umsetzung der Kern-Logiken

#### A. Rechtsabbiege-Präferenz in OSRM

Das Profil `docker/osrm/delivery.lua` erweitert das Standard-Autoprofil von OSRM um zwei Strafen:

```lua
local LEFT_TURN_PENALTY = 30 -- Sekunden für einen vollen Linksabbieger
local U_TURN_PENALTY = 60    -- Sekunden, zusätzlich zur U-Turn-Strafe des Standardprofils

```

Die Strafen fließen nur in die Routenwahl ein (`turn.weight`), nicht in die Fahrzeit (`turn.duration`). ETAs und Zeitfenster bleiben dadurch realistisch. VROOM optimiert die Reihenfolge anhand der Fahrzeiten der so gewählten Routen, die Strafen selbst sieht es nicht.

Eine Route ruft Spring Boot per GET ab (Koordinaten als `lon,lat`):

```
GET http://osrm:5000/route/v1/car/6.9603,50.9375;6.9583,50.9413?steps=true&overview=full

```

Nach einer Änderung am Profil baut `docker compose up -d --build` den Graphen automatisch neu.

*(Hinweis: Die Werte sind Startwerte. In einem Vergleich mit 150 Routen in Köln ergaben sie 26 % weniger Linksabbieger bei 1,8 % mehr Fahrzeit und 3,4 % mehr Strecke. Sie sollten in realen Testfahrten für den jeweiligen Stadtbereich feinjustiert werden, da zu hohe Strafen zu absurden Umwegen führen können.)*

#### B. Geofence-Prüfung in PostGIS

Sobald ein GPS-Ping (`lat`, `lon`, `vehicleId`) im Spring-Boot-Backend eintrifft:

1. Die aktuelle Position wird in der DB gespeichert bzw. aktualisiert.
2. Eine SQL-Abfrage über **PostGIS** prüft, ob der aktuelle Punkt im Geofence (z. B. 300 m) des *nächsten offenen Stopps* dieser Tour liegt:

```sql
SELECT s.id, s.customer_phone, s.status
FROM (
  SELECT *
  FROM stops
  WHERE tour_id = :tourId
    AND status IN ('PENDING', 'APPROACHING')
  ORDER BY sequence_order
  LIMIT 1
) s
WHERE s.status = 'PENDING'
  AND ST_DWithin(
    s.location::geography,
    ST_SetSRID(ST_MakePoint(:lon, :lat), 4326)::geography,
    300
  );

```

Die innere Abfrage wählt den ersten noch nicht abgeschlossenen Stopp der Tour. Solange dieser `APPROACHING` ist, wird der darauffolgende Kunde noch nicht benachrichtigt, auch wenn er im selben Radius liegt.

3. **State-Transition:** Wenn ein Treffer zurückkommt und noch keine Benachrichtigung versendet wurde, setzt Spring Boot den Status auf `APPROACHING`, triggert den SMS-/Notification-Service und pusht ein Event per WebSocket an Angular.

---

### 2.4 Minimalistisches Datenmodell (Kern-Tabellen)

* **`vehicles`**: `id`, `name`, `max_weight_kg`, `max_volume`, `current_location (Geometry/Point)`
* **`tours`**: `id`, `vehicle_id`, `date`, `status (PLANNED, ACTIVE, DONE)`, `polyline (Text/Encoded)`
* **`stops`**: `id`, `tour_id`, `sequence_order` (für Reihenfolge & LIFO), `address`, `location (Geometry/Point)`, `customer_phone`, `weight_kg`, `volume` (gleiche Einheit wie `max_volume`), `time_window_start`, `time_window_end`, `status (PENDING, APPROACHING, DELIVERED, FAILED)`, `notified_at`

---

### 2.5 Empfohlener Umsetzungs-Fahrplan (MVP)

1. **Infrastruktur (Tag 1–2):** `docker-compose.yml` aufsetzen mit PostgreSQL (PostGIS-Image), OSRM (mit kleinem Kartenausschnitt, z. B. Regierungsbezirk Düsseldorf von Geofabrik) und VROOM.
2. **Backend-Kern (Woche 1):** Spring Boot Projekt mit Entitäten, REST-Endpunkt für Stopp-Import, Anbindung an VROOM (Reihenfolge berechnen) und OSRM (Route mit Right-Turn-Bias abrufen).
3. **Frontend & Mapbox (Woche 2):** Angular-App mit Mapbox GL, Anzeige der berechneten Route und Stopp-Marker.
4. **Live-Tracking & Geofencing (Woche 3):** WebSocket-Verbindung bauen, einen kleinen **GPS-Simulator** (Python oder Java-Cronjob) schreiben, der einen LKW entlang der OSRM-Route bewegt, und dabei live den 300m-Geofence in PostGIS triggern.
5. **LIFO & Feinschliff (Woche 4):** Rückwärts sortierte Beladeliste für den Fahrer generieren und Status-Buttons ergänzen.
