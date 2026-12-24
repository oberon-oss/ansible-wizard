# Ansible Wizard

`.env.example` documents the configurable settings. `.env.local.dev` is a git-ignored, local-development configuration with a generated RSA key pair and a bootstrap account (`devadmin` / `local-dev-only-change-me`). These sample credentials and keys are for local development only; never use or commit them in a shared or production environment.

Docker Compose does not load `.env.local.dev` automatically. Pass it explicitly when starting the stack:

```bash
docker compose --env-file .env.local.dev up --build
```

For another environment, use `.env.example` as a reference, replace the JWT key and BCrypt hash placeholders, set strong database passwords, and pass the resulting untracked env file with `--env-file`. Keep the RSA private key secret; the backend needs only the matching public key. Spring datasource overrides in the example are for running an individual module directly on the host and are not forwarded to Compose containers.

PostgreSQL stores its initialized databases and users in the `postgres_data` volume. Changing passwords in an env file does not update passwords in an existing volume; keep the configured database passwords consistent with the volume's initialization, or intentionally reinitialize local data if you need to change them.

## Component URLs

With the default Docker Compose configuration, the proxy is available on port `8080`:

| Component | Address | Description |
| --- | --- | --- |
| GUI | [http://localhost:8080/ansible-wizard/](http://localhost:8080/ansible-wizard/) | GUI namespace; `/` redirects here. |
| REST backend | [http://localhost:8080/ansible-wizard/api/](http://localhost:8080/ansible-wizard/api/) | Backend endpoints are under `/api/v1/`, such as `/ansible-wizard/api/v1/ansible-user`. |
| Swagger UI | [http://localhost:8080/ansible-wizard/swagger-ui.html](http://localhost:8080/ansible-wizard/swagger-ui.html) | Public API documentation. |
| Authentication | [http://localhost:8080/ansible-wizard/auth/](http://localhost:8080/ansible-wizard/auth/) | Auth requests are forwarded without the `/ansible-wizard` prefix. |
| PostgreSQL | `localhost:5432` | Database connection, bound to localhost. |

The GUI currently has no pages, but its servlet context is configured at `/ansible-wizard`. The backend and authentication addresses are proxy route prefixes; the API keeps its `/api/v1/` path, while the auth proxy strips only `/ansible-wizard` before forwarding. Set `PROXY_PORT` or `POSTGRES_PORT` to change the corresponding host port.

## Authentication

The auth module accepts `POST http://localhost:8080/ansible-wizard/auth/login` with JSON `{"username":"...","password":"..."}` and returns a short-lived RS256 bearer token. Use it on backend requests with `Authorization: Bearer <accessToken>`. In Swagger UI, select **Authorize** and paste the returned `accessToken` to call protected backend operations. The auth service signs tokens with `AUTH_JWT_PRIVATE_KEY_BASE64`; the backend receives only `AUTH_JWT_PUBLIC_KEY_BASE64` and validates the signature, issuer, audience, expiration, and subject. Set `AUTH_JWT_ISSUER` and `AUTH_JWT_AUDIENCE` consistently for both services; tokens live for 900 seconds by default (`AUTH_JWT_LIFETIME_SECONDS`).

The initial configuration supports one bootstrap account with the `USER` role. OAuth, user management, refresh/revocation, and token issuance through the GUI are not included yet. Use HTTPS in deployments; access tokens remain usable until they expire.

## Modules

- [GUI](aw-gui/)
- [REST backend](aw-rest-backend/)
- [Authentication](aw-auth/)
- [Proxy](aw-proxy/)
- [PostgreSQL](aw-db-postgres/)
- [Database migrations](aw-db-migrations/) (one-shot service, no URL)
- [Common library](aw-common/) (no URL)