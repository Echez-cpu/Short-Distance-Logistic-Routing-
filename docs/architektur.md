# Software-Architektur

Stand des aktuellen Setups. Die geplanten Teile (Live-Tracking, Geofencing, Fahrer-Ansicht) beschreibt [SPECS.md](../SPECS.md).

## Container und Schnittstellen

Alle Dienste laufen über `docker-compose.yml`. Die Ports sind die Standardwerte aus `.env.example` und nur auf `127.0.0.1` freigegeben.

```mermaid
flowchart TB
  subgraph browser["Browser"]
    spa["Angular-App<br/>Tourenplanung, Disposition<br/>Simulation läuft hier"]
  end

  subgraph compose["Docker Compose"]
    frontend["frontend :8088<br/>nginx"]
    backend["backend :8080<br/>Spring Boot, Java 25"]
    vroom["vroom :3000<br/>Verteilung und Reihenfolge"]
    osrm["osrm :5001<br/>Routing, Profil delivery.lua"]
    postgres[("postgres :5432<br/>PostGIS")]
    osrmdata[("Volume osrm-data<br/>Routing-Graph")]
    pgdata[("Volume postgres-data")]
  end

  subgraph extern["Externe Dienste"]
    mapbox["Mapbox"]
    geofabrik["Geofabrik"]
  end

  spa -->|"App laden, /api"| frontend
  spa -->|"Kartendaten"| mapbox
  frontend -->|"Proxy /api"| backend
  backend -->|"Adressen geocodieren"| mapbox
  backend -->|"Stopps und Fahrzeuge"| vroom
  backend -->|"Route und Fahrzeiten"| osrm
  vroom -->|"Zeitmatrix"| osrm
  backend -.->|"verbunden, noch ohne Tabellen"| postgres
  osrm --- osrmdata
  postgres --- pgdata
  osrm -->|"OSM-Karte beim ersten Start"| geofabrik

  classDef app fill:#dbeafe,stroke:#1d4ed8,color:#111827
  classDef engine fill:#dcfce7,stroke:#15803d,color:#111827
  classDef store fill:#f3f4f6,stroke:#6b7280,color:#111827
  classDef ext fill:#ffedd5,stroke:#c2410c,color:#111827
  class spa,frontend,backend app
  class vroom,osrm engine
  class postgres,osrmdata,pgdata store
  class mapbox,geofabrik ext
```

Blau: eigene Anwendung. Grün: Routing und Optimierung. Grau: Datenhaltung. Orange: externe Dienste. Pfeile zeigen vom Aufrufer zum aufgerufenen Dienst; gestrichelt heißt vorbereitet, aber noch nicht genutzt.

## Ablauf: vom CSV-Import zur Simulation

```mermaid
sequenceDiagram
  actor D as Disponent
  participant A as Angular-App
  participant B as Backend
  participant M as Mapbox
  participant V as VROOM
  participant O as OSRM

  D->>A: CSV importieren
  A->>B: POST /api/addresses/import
  B->>M: Adressen geocodieren
  M-->>B: Koordinaten und Trefferqualität
  B-->>A: Adressen und Fehler
  A->>B: POST /api/tours (Stopps, 6 Fahrzeuge)
  B->>O: Liegen alle Stopps im Kartengebiet?
  O-->>B: Abstand zur nächsten Straße
  B->>V: Stopps verteilen
  V->>O: Zeitmatrix abfragen
  O-->>V: Fahrzeiten
  V-->>B: Reihenfolge pro Fahrzeug
  loop pro Fahrzeug
    B->>O: Route berechnen
    O-->>B: Straßenverlauf und Fahrzeiten
  end
  B-->>A: Touren mit Zeitstempeln
  A->>A: Fahrzeuge im Browser simulieren
```

nginx leitet alle `/api`-Aufrufe an das Backend weiter und ist hier der Übersicht halber weggelassen.
