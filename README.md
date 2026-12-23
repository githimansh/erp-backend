# ERP backend

Spring Boot 3.5.6, Java 25, Maven 3.9+ and PostgreSQL. The source roots are `main/java`, `main/resources` and `test/java`.

1. Set the environment described in [.env.example](.env.example) in your shell. Spring does not automatically load that file. Use a new local database and a private Base64 JWT secret.
2. Run `mvn spring-boot:run` and check `http://localhost:8080/api/v1.0/health`.
3. For a disposable cluster set `TEST_DB_PASSWORD` and run `docker compose up -d --wait db`. Point `DB_URL` to `jdbc:postgresql://127.0.0.1:55438/erp_test`, `DB_USERNAME` to `erp_test` and `DB_PASSWORD` to the temporary password. This database uses tmpfs and loses data on stop.
4. With matching native PostgreSQL clients on PATH, run `mvn clean verify -Dretail.disposableDatabase=true -Dretail.nativeBackup=true -Dsurefire.runOrder=alphabetical`. Use a **fresh** test database each run. The concurrency test commits data. Add `-Dretail.browserFixture=true` to generate a synthetic browser report. Run `docker compose down` when finished.
5. Build the runtime with `docker build -t erp-backend .`. Run with `docker run --rm --env-file .env -p 8080:8080 erp-backend` using a database host reachable from the container.

See [the deployment guide](DEPLOYMENT.md) for Neon, Render, Cloudflare Pages, administrator setup, migration and recovery.
