#!/usr/bin/env bash
# Lädt die Karte, baut den Routing-Graphen und startet OSRM.
# Neu gebaut wird nur, wenn sich Karten-URL, Profil oder OSRM-Version ändern.
set -euo pipefail

profile=/opt/delivery.lua
pbf="/data/$(echo -n "$OSM_PBF_URL" | sha256sum | cut -c1-12).osm.pbf"
wanted=$( { echo "$OSM_PBF_URL"; osrm-routed --version; cat "$profile"; } | sha256sum | cut -d' ' -f1)

if [[ "$(cat /data/graph/.key 2>/dev/null || true)" != "$wanted" ]]; then
  if [[ ! -f "$pbf" ]]; then
    echo "Lade $OSM_PBF_URL"
    rm -f /data/*.osm.pbf
    curl -fL --retry 3 --no-progress-meter -o "$pbf.part" "$OSM_PBF_URL"
    mv "$pbf.part" "$pbf"
  fi

  echo "Baue Routing-Graph"
  rm -rf /data/build
  mkdir /data/build
  ln "$pbf" /data/build/map.osm.pbf
  osrm-extract -p "$profile" -t "$OSRM_THREADS" /data/build/map.osm.pbf
  osrm-partition -t "$OSRM_THREADS" /data/build/map.osrm
  osrm-customize -t "$OSRM_THREADS" /data/build/map.osrm
  rm /data/build/map.osm.pbf
  echo "$wanted" > /data/build/.key

  rm -rf /data/graph
  mv /data/build /data/graph
fi

exec osrm-routed --algorithm mld -t "$OSRM_THREADS" --max-table-size 1100 /data/graph/map.osrm
