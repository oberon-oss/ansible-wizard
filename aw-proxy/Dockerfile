FROM nginx:alpine

RUN apk add --no-cache gettext \
    && addgroup -S ansible-wizard \
    && adduser -S -D -H -G ansible-wizard ansible-wizard

COPY nginx.conf /etc/nginx/nginx.conf
COPY default.conf /etc/nginx/templates/default.conf.template
COPY docker-entrypoint.sh /usr/local/bin/ansible-wizard-entrypoint

RUN chmod 0555 /usr/local/bin/ansible-wizard-entrypoint

USER ansible-wizard:ansible-wizard

EXPOSE 8080
ENTRYPOINT ["/usr/local/bin/ansible-wizard-entrypoint"]
