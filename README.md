# Ansible Wizard

`.env.example` documents the configurable settings. `.env.local.dev` is a git-ignored, local-development configuration with a generated RSA key pair and an
initial auth bootstrap password. These sample credentials and keys are for local development only; never use or commit them in a shared or production
environment.

Docker Compose does not load `.env.local.dev` automatically. Pass it explicitly when starting the stack:

```bash
docker compose --env-file .env.local.dev up --build
```

For another environment, use `.env.example` as a reference, replace the JWT key placeholders, set strong database passwords, configure the Argon2 parameters,
and pass the resulting untracked env file with `--env-file`. Keep the RSA private key secret; the backend needs only the matching public key. Spring datasource
overrides in the example are for running an individual module directly on the host and are not forwarded to Compose containers.

PostgreSQL stores its initialized databases and users in the `postgres_data` volume. Changing passwords in an env file does not update passwords in an existing
volume; keep the configured database passwords consistent with the volume's initialization, or intentionally reinitialize local data if you need to change them.

## Component URLs

With the default Docker Compose configuration, the proxy is available on port `8080`:

| Component          | Address                                                                                                                | Description                                                                            |
|--------------------|------------------------------------------------------------------------------------------------------------------------|----------------------------------------------------------------------------------------|
| GUI                | [http://localhost:8080/ansible-wizard/](http://localhost:8080/ansible-wizard/)                                         | GUI namespace; `/` redirects here.                                                     |
| REST backend       | [http://localhost:8080/ansible-wizard/api/](http://localhost:8080/ansible-wizard/api/)                                 | Backend endpoints are under `/api/v1/`, such as `/ansible-wizard/api/v1/ansible-user`. |
| Backend Swagger UI | [http://localhost:8080/ansible-wizard/swagger-ui.html](http://localhost:8080/ansible-wizard/swagger-ui.html)           | Public REST backend API documentation.                                                 |
| Authentication     | [http://localhost:8080/ansible-wizard/auth/](http://localhost:8080/ansible-wizard/auth/)                               | Auth requests are forwarded without the `/ansible-wizard` prefix.                      |
| Auth Swagger UI    | [http://localhost:8080/ansible-wizard/auth/swagger-ui.html](http://localhost:8080/ansible-wizard/auth/swagger-ui.html) | Browser-based testing for login, password, user, and role endpoints.                   |
| PostgreSQL         | `localhost:5432`                                                                                                       | Database connection, bound to localhost.                                               |

The GUI provides a Thymeleaf sign-in page at `/ansible-wizard/`. It completes the forced first-login password change and stores the replacement access token in
the server-side session. The GUI calls the auth service directly inside Compose; when running it independently, `AUTH_SERVICE_URL` defaults to the local proxy
base URL. The backend and authentication addresses are proxy route prefixes; the API keeps its `/api/v1/` path, while the auth proxy strips only
`/ansible-wizard` before forwarding. Set `PROXY_PORT` or `POSTGRES_PORT` to change the corresponding host port.

The auth Swagger UI uses the OpenAPI 3.1.0 contract at `aw-auth/src/main/resources/static/auth/openapi/aw-auth.yaml`. Log in through `POST /auth/login`, then
use **Authorize** with the returned `accessToken` to test protected endpoints. The bootstrap account's first token is restricted to password change; after
changing the password, use the new `accessToken` from that response for further requests.

## Authentication

The auth module accepts `POST http://localhost:8080/ansible-wizard/auth/login` with `username` and `password` headers and returns a short-lived RS256 bearer
token. Use it on backend requests with `Authorization: Bearer <accessToken>`. In Swagger UI, select **Authorize** and paste the returned `accessToken` to call
protected backend operations. The auth service signs tokens with `AUTH_JWT_PRIVATE_KEY_BASE64`; the backend receives only `AUTH_JWT_PUBLIC_KEY_BASE64` and
validates the signature, issuer, audience, expiration, and subject. Set `AUTH_JWT_ISSUER` and `AUTH_JWT_AUDIENCE` consistently for both services; tokens live
for 900 seconds by default (`AUTH_JWT_LIFETIME_SECONDS`).

On first startup, the auth service creates `aw-admin` with the `user-admin` role and `mustChangePassword=true`. The default initial password is
`aw-admin-replace-password`; when using this repository's `.env.local.dev` with Compose, its `AUTH_BOOTSTRAP_PASSWORD` override is `local-dev-only-change-me`
instead. Set `AUTH_BOOTSTRAP_PASSWORD` before first startup to choose another value. The account is created only if it does not already exist, so changing this
setting later does not reset its password. Change the initial password immediately after the first login.

### Resetting the `aw-admin` password

Use the reset utility when the existing `aw-admin` password is lost or needs to be replaced. Start the Docker Compose stack as usual, then run this command
against the running auth container:

```bash
docker exec -it ansible-wizard-auth-1 /app/reset-aw-admin-password
```

`docker exec` avoids re-interpolating the Compose configuration. If you prefer `docker compose exec`, pass the same env file used to start the stack, for
example `docker compose --env-file .env.local.dev exec auth /app/reset-aw-admin-password`; without it, Compose may report required JWT variables as missing
before the reset command starts. If you use a custom Compose project name, replace `ansible-wizard-auth-1` with the name of your auth container.

The utility runs inside the auth container, updates the existing `aw-admin` account, and prints a newly generated password to the command output. Copy the
password from the output and use it to log in as `aw-admin`; the account will require a password change at the next login. Treat the displayed password as a
secret and do not save it in shell scripts, logs, or shared terminals.

This command requires an existing `aw-admin` account and the auth container to be running with database access. It is installed only in the auth Docker image;
it is not a host-side command. If the account does not exist, start the auth service normally so its bootstrap process can create it first.

New and changed passwords are hashed with Argon2 using the `AW_AUTH_ENCRYPTION_ARGON2_*` settings. Existing BCrypt password hashes are not compatible and must
be reset before those accounts can authenticate.

Only accounts with the `user-admin` role can call the account-management routes. The supported roles are fixed (`user` and `user-admin`) and can be listed with
`GET /ansible-wizard/auth/roles`. User routes are `GET /ansible-wizard/auth/users`, `POST /ansible-wizard/auth/users`,
`PUT /ansible-wizard/auth/users/{username}`, and `POST /ansible-wizard/auth/users/{username}/disable`. Create requests accept `username` and `password` as
headers, with optional `roles` in a JSON body (defaults to `user`); update requests can include `roles` and `enabled` in a JSON body and/or a reset `password`
header. New and reset passwords require a change at the next login. Self-registration is not provided.

Users change their own password through `PUT /ansible-wizard/auth/password` with a bearer token and `currentPassword`/`newPassword` headers. A login response
includes `passwordChangeRequired`; while it is true, the issued token has no roles and can only access the password-change endpoint, including at the REST
backend.

Use HTTPS in deployments and set `SESSION_COOKIE_SECURE=true` for the GUI so its session cookie is sent only over HTTPS. Configure proxies and application logs
to redact credentials in request bodies and password headers (`password`, `currentPassword`, and `newPassword`); the `password` header is used for login,
account creation, and reset. Access tokens last 900 seconds by default; role changes, account disablement, and password resets do not invalidate tokens that
have already been issued, so those tokens may remain usable until expiration.

## Modules

- [GUI](aw-gui/)
- [REST backend](aw-rest-backend/)
- [Authentication](aw-auth/)
- [Proxy](aw-proxy/)
- [PostgreSQL](aw-db-postgres/)
- [Database migrations](aw-db-migrations/) (one-shot service, no URL)
- [Common library](aw-common/) (no URL)