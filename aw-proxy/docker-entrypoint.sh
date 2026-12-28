#!/bin/sh
set -eu

envsubst '${GUI_UPSTREAM} ${BACKEND_UPSTREAM} ${AUTH_UPSTREAM}' \
    </etc/nginx/templates/default.conf.template \
    >/tmp/default.conf

exec nginx -c /etc/nginx/nginx.conf -g 'daemon off;'
