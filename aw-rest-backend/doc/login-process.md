# Login and forced password change

The diagram shows the login flow, including the first-login password change and the token returned after that change.

```mermaid
flowchart TD
    client[Client] -->|POST /auth/login: username and password| login[Auth service]
    login --> verify{Credentials valid and account enabled?}
    verify -->|No| loginError[Return 401 Unauthorized]
    verify -->|Yes| forced{Password change required?}

    forced -->|No| regularToken[Issue short-lived signed JWT with account roles and password_change_required=false]
    regularToken --> regularResponse[Return Bearer token response]
    regularResponse --> useToken[Client sends token to backend]

    forced -->|Yes| restrictedToken[Issue short-lived signed JWT with no roles and password_change_required=true]
    restrictedToken --> forcedResponse[Return Bearer token response with passwordChangeRequired=true]
    forcedResponse --> change[Client prompts for a new password]
    change -->|PUT /auth/password with old and new passwords and current Bearer token| passwordCheck[Auth service validates current password and new-password policy]
    passwordCheck -->|Invalid current password or token| passwordError[Return 401 Unauthorized]
    passwordCheck -->|New password violates policy| policyError[Return 422 Unprocessable Content]
    passwordCheck -->|Valid| save[Save new password and clear must_change_password]
    save --> reauthenticate[Authenticate again using the new password]
    reauthenticate --> freshToken[Issue a fresh JWT with account roles and password_change_required=false]
    freshToken --> freshResponse[Return new Bearer token response]
    freshResponse --> replaceToken[Client replaces the old token with the new token]
    replaceToken --> useToken

    useToken --> backend[Backend validates JWT signature, issuer, audience, and expiry]
    backend --> allowed{Token valid and application role present and password change not required?}
    allowed -->|Yes| access[Allow authorized application request]
    allowed -->|No, but JWT is valid| forbidden[Return 403 Forbidden]
    backend -->|JWT invalid or expired| unauthorized[Return 401 Unauthorized]

    restrictedToken -. remains valid until expiry .-> oldToken[Old token is not revoked, but remains restricted]
    oldToken -.-> forbidden
```

The password-change response contains a newly issued access token. A client should replace the token used for the change with this response token; the original forced-change token is not revoked but cannot authorize backend application requests.