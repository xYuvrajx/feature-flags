# Decisions

## Flyway + `ddl-auto: validate`
Every database change is a numbered SQL file (`V1`, `V2`…). Flyway runs the new ones once, in order, when the app starts, so my laptop and production always end up with the same tables. Hibernate only checks that my entities match the tables. It never changes the database on its own (`ddl-auto: update` can't rename columns safely and leaves no history).

## Postgres in Docker, app in IntelliJ
Postgres runs from `compose.yaml`, so anyone gets the same database with `docker compose up -d`. The app runs in IntelliJ because Java has to compile and restart after every change. IntelliJ + DevTools does that in about 2 seconds; inside a container it would be slower and harder to debug.

## Maven multi-module
One repo with one parent `pom.xml`. Each module (`flag-server`, later `flag-client` and `sample-client-app`) has its own small `pom.xml` and builds its own jar. `flag-client` has to be a separate plain jar so other apps can add it as a dependency.

## Environments are a fixed list
Every project has DEV and PROD. They hold no data of their own, so they're a text column with `CHECK (environment IN ('DEV', 'PROD'))`, not a table.

## `flags` and `flag_configs` are separate
What a flag is (its key and description) is the same in every environment. Whether it's on, and its rules, differ per environment. So `flag_configs` has one row per flag per environment, keyed by `flag_id` + `environment`.

## Rules as JSONB
Rules come in different shapes: a list of user IDs, an attribute check, a percentage. One JSONB column on `flag_configs` holds them all, so a new rule type needs no new table. A `CHECK` makes sure it's always an array.

## Flags are checked in the app's memory
`flagClient.isEnabled()` never calls the server. The client keeps every flag in memory, so a check costs nothing, and if the server goes down the app keeps the last flags it got. An unknown flag is off.

## SSE, with polling as a safety net
After every change the server pushes the full flag list over Server-Sent Events, so apps see it within a second. The client still polls every 30 seconds, and reconnects 5 seconds after the stream drops or goes silent for 60 seconds. SSE rather than WebSocket because data only flows one way, from the server to the app.

## Push only after the commit
The broadcast is a `@TransactionalEventListener`, so it runs after the transaction commits. An app never receives a change that was rolled back.

## Two kinds of login
People log in to the dashboard and get a JWT (HMAC-SHA256; passwords hashed with BCrypt). Apps send an API key. They're two Spring Security filter chains: `/sdk/**` only accepts API keys, everything else only accepts a JWT.

## Rate limits in memory
Every request passes a filter, before any authentication, that allows 20 a second per client IP (bursts of 40) and 100 a second for the whole server (bursts of 200), so one client can't use up the small VM. Tomcat takes the IP from `X-Forwarded-For` (`server.forward-headers-strategy: native`), which Caddy writes itself, so a client can't fake it. Dashboard requests arrive from Vercel's machines, so dashboard users share Vercel's IPs.

Logins get tighter limits. After 5 wrong passwords for an email, that email can't log in until 15 minutes after the first one, and the whole server runs at most 8 BCrypt checks a second (each costs about 200 ms of CPU on the VM). The login limit is per email, not per IP, because dashboard requests all reach the server from Vercel's machines. An unknown email still runs a BCrypt check, against a dummy hash, and counts toward its own limit, so neither the timing nor a 429 shows which emails have accounts. The cost: anyone can lock an email out for 15 minutes by guessing wrong 5 times.

Over any limit the answer is 429 with `Retry-After`. The counters live in memory, which is fine with one server; a restart clears them.

## A new demo account for each visitor
"Try the demo" makes a real account with one project, so visitors can switch anything without seeing each other's changes. It goes through the same services as everything else. Its address ends in `@demo.invalid`, a domain that can never exist, and that's how the dashboard knows it's a demo; there's no extra column. It has no password, so it ends with its first login token, after an hour. New demos share one limit, 6 a minute with bursts of 30, because all visitors reach the server from Vercel's machines.

## API keys stored as hashes
A key is `ff_dev_` or `ff_prod_` plus 32 random bytes. The server shows it once and stores only its SHA-256 hash, so a database leak doesn't leak working keys, and each key can be revoked on its own. SHA-256 instead of BCrypt because the keys are already random and long, and every SDK request has to check one fast.

## CRC32 buckets for percentages
A user's bucket is `CRC32(flagKey + ":" + userId) % 100`. The same user always lands in the same bucket, so they don't flip between old and new, and each flag splits users differently.

## One server, no Redis
One instance pushes to every open stream itself. Running more copies would need Redis pub/sub so every copy hears each change; the broadcaster already has a single entry point for that.

## One .env for Compose and Spring
Every value that differs between machines lives in a git-ignored `.env` that both `compose.yaml` and Spring Boot read. Production sets the same names as real environment variables, so there's no separate production config.

## Oracle VM and Vercel
All free. The server runs as a GraalVM native binary on an Oracle Cloud Always Free VM in Mumbai (1 GB RAM), next to its Postgres, and uses about 120 MB with its heap capped at 128 MB. Caddy in front serves HTTPS on the bare IP with a 6-day Let's Encrypt IP certificate that it renews itself. Nothing sleeps, unlike the first setup on Render and Neon in Singapore, where the first request after a quiet spell took up to a minute; those are kept idle as a standby. The dashboard stays on Vercel and proxies `/api/*` to the VM.

## Deploys started by GitHub Actions
A workflow that only runs when server files change (`flag-server/**`, `pom.xml`, `.mvn/**`) builds the native binary on Ubuntu 24.04, the same glibc as the VM, and pipes it over SSH to an install script there. The script restarts flag-server and puts the previous binary back if the new one doesn't answer within 30 seconds. A dashboard or README change never rebuilds the server.

## flag-client released by bumping its version
The release workflow publishes `flag-client` to Maven Central only when Central doesn't have that version yet. Releases are signed with GPG and can never be replaced, so each version number can only be used once.

## flag-client built for Java 21
It goes into other people's apps, and Java 21 lets most current Spring Boot apps use it; the server itself runs on Java 25. Spring Boot is an optional dependency, so plain Java apps can use the client too.
