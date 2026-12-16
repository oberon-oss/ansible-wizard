FROM postgres:17-alpine

RUN sed -i 's/^postgres:/ansible-wizard:/' /etc/passwd \
    && sed -i 's/^postgres:/ansible-wizard:/' /etc/group

USER ansible-wizard:ansible-wizard

COPY docker-entrypoint-initdb.d/ /docker-entrypoint-initdb.d/