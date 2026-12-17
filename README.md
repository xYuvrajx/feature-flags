# feature-flags

## Local development

Run PostgreSQL in Docker and the applications locally. Use Java 25, Node.js 24 with npm, and Docker Compose. Run the commands from the repository root.

### 1. Start PostgreSQL

For a fresh checkout, copy `.env.example` to `.env` and fill in the database settings and `JWT_SECRET`. Use `localhost` for `POSTGRES_HOST` and a random JWT secret of at least 32 bytes. Keep an existing `.env` if you already have one.

```sh
docker compose up -d
```

The database persists in `feature-flags-dev-postgres-data`. Stop it with `docker compose down`.

### 2. Start the flag server

Run `FlagServerApplication` in IntelliJ or use the Maven wrapper in a separate terminal.

```sh
./mvnw -pl flag-server spring-boot:run
```

Spring Boot DevTools restarts the server when compiled classes change. Enable automatic builds in IntelliJ or use Build Project after editing Java. For a terminal workflow, run `./mvnw -pl flag-server compile` in another terminal after edits.

### 3. Start the dashboard

```sh
npm --prefix dashboard ci
npm --prefix dashboard run dev
```

Install dependencies once and repeat the install when the lockfile changes. Next.js refreshes the dashboard as you edit. Open [the login page](http://localhost:3000/login). The dashboard forwards API requests to the flag server on port 8080.

### 4. Optional sample app

Create a project, a flag named `new-checkout`, and a DEV API key in the dashboard. Save the key as `FLAGS_API_KEY` in the root `.env`. Run `SampleClientApplication` in IntelliJ and open [sample checkout](http://localhost:8081/api/checkout?userId=42&country=IN). Switch the flag on in DEV and reload checkout to see the change.

## Deployment

| Part | Runs on | Deploys when |
|---|---|---|
| [Dashboard](https://featureflags-dashboard.vercel.app) | Vercel | `dashboard/` changes on `main` |
| [Flag server](https://feature-flags-server-bnsj.onrender.com) | Render, with Neon Postgres | `flag-server/`, `Dockerfile`, `pom.xml` or `.mvn/` changes on `main` |
| `io.github.xyuvrajx:flag-client` | Maven Central | `flag-client/pom.xml` has a version Central doesn't have yet |

The root Dockerfile builds only the flag server. Run the sample app locally for development.

```sh
docker build -t feature-flags-server .
```

Supply `POSTGRES_HOST`, `POSTGRES_PORT`, `POSTGRES_DB`, `POSTGRES_USER`, `POSTGRES_PASSWORD`, and `JWT_SECRET` to the flag server at runtime. Use a database address reachable from the container.

For Vercel, select `dashboard/` as the project root and set `FLAG_SERVER_URL` to the deployed server's HTTPS origin before building.
