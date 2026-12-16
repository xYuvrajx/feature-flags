# Decisions

## Flyway + `ddl-auto: validate`
Every database change is a numbered SQL file (`V1`, `V2`…). Flyway runs the new ones once, in order, when the app starts, so my laptop and production always end up with the same tables. Hibernate only checks that my entities match the tables. It never changes the database on its own (`ddl-auto: update` can't rename columns safely and leaves no history).

## Postgres in Docker, app in IntelliJ
Postgres runs from `compose.yaml`, so anyone gets the same database with `docker compose up -d`. The app runs in IntelliJ because Java has to compile and restart after every change. IntelliJ + DevTools does that in about 2 seconds; inside a container it would be slower and harder to debug.

## Maven multi-module
One repo with one parent `pom.xml`. Each module (`flag-server`, later `flag-client` and `sample-client-app`) has its own small `pom.xml` and builds its own jar. `flag-client` has to be a separate plain jar so other apps can add it as a dependency.
