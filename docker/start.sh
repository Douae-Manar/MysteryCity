#!/bin/sh
exec /opt/jboss/wildfly/bin/standalone.sh \
    -c standalone-full.xml \
    -b 0.0.0.0 \
    -Djboss.http.port="${PORT:-8080}" \
    "$@"
