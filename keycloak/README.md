# keycloak/

`commerce-realm.json` is a **seed file for local dev**, like `V1__create_product.sql` is for Postgres.
Keycloak imports it once, when the container is created (`start-dev --import-realm`); the app never reads it.
It gives the same realm every time: realm `commerce`, roles USER/ADMIN, client `commerce-cli`, users alice and admin.

**In production:** realm settings, roles and clients are also kept as code (realm export, Terraform's
Keycloak provider or `keycloak-config-cli`), but **users and passwords never are**. Real users sign up,
are created by an admin or an API, or come from LDAP/AD or a social login, and Keycloak keeps them in its own database.
