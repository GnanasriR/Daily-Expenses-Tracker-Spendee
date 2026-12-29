#!/bin/sh
set -e

# Render Nginx config using cloud-assigned PORT (defaults to 8080)
envsubst '${PORT}' < /etc/nginx/templates/default.conf.template > /etc/nginx/http.d/default.conf

# Start Spring Boot internally on 127.0.0.1:9090
java -jar /app/app.jar \
  --server.address=127.0.0.1 \
  --server.port=9090 \
  --server.forward-headers-strategy=framework &

# Start Nginx in the foreground on $PORT
exec nginx -g "daemon off;"
