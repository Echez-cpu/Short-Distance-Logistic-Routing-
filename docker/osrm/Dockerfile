FROM ghcr.io/project-osrm/osrm-backend:v26.11.0-debian

# Für Kartendownload und Healthcheck; im Basis-Image nicht enthalten.
RUN apt-get update \
    && apt-get install -y --no-install-recommends ca-certificates curl \
    && rm -rf /var/lib/apt/lists/*

COPY entrypoint.sh /usr/local/bin/osrm-entrypoint
COPY delivery.lua /opt/delivery.lua

ENTRYPOINT ["bash", "/usr/local/bin/osrm-entrypoint"]
