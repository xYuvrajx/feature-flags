# feature-flags

Turn features on or off in a running Java app without redeploying. Each flag has separate DEV and PROD settings. You can target users by ID, attribute or percentage.

<p>
  <img src="docs/demo-desktop.gif" width="75.49%" alt="On the live site in a desktop browser, the demo user logs in, opens Acme Shop and switches new-checkout off and back on in DEV. A running Java app using flag-client, on the right, changes from the new checkout to the old one and back within a second, without a restart."><img src="docs/demo-mobile.gif" width="23.41%" alt="The same steps on the live site in a phone browser, in step with the desktop recording.">
</p>

For the architecture, database, API, main flows and design decisions, open [docs/platform.html](docs/platform.html) in a browser.

## Try your first flag

To look around first, open the [live site](https://feature-flags-by-yuvraj.vercel.app) and choose **Try the demo**. It gives you your own project with five flags, without signing up.

1. [Sign up](https://feature-flags-by-yuvraj.vercel.app/signup) and create a project.
2. Create a flag named `new-checkout`. Leave it off and keep the rules empty.
3. Create a **DEV** API key in the same project. Copy it when it appears and set it as the `FLAGS_API_KEY` environment variable in your app. The dashboard only shows the key once.

## Add the Java client

Use Java 21 or newer. Add this dependency to your `pom.xml`.

```xml
<dependency>
    <groupId>io.github.xyuvrajx</groupId>
    <artifactId>flag-client</artifactId>
    <version>0.1.1</version>
</dependency>
```

### Spring Boot

Add this to `application.yaml`. Spring Boot starts the client and closes it when your app stops.

```yaml
flags:
  api-key: ${FLAGS_API_KEY}
```

Inject `FlagClient` into your service and check the flag for the current user.

```java
FlagContext context = new FlagContext(userId, Map.of("country", country));
boolean newCheckout = flagClient.isEnabled("new-checkout", context);
```

See the [sample checkout service](sample-client-app/src/main/java/com/featureflags/sample/CheckoutService.java) for the full example.

### Plain Java

```java
import com.featureflags.client.FlagClient;
import com.featureflags.client.FlagContext;
import java.util.Map;

public class Example {
    public static void main(String[] args) {
        try (FlagClient client = new FlagClient(System.getenv("FLAGS_API_KEY"))) {
            client.start();
            var context = new FlagContext("42", Map.of("country", "IN"));
            System.out.println(client.isEnabled("new-checkout", context));
        }
    }
}
```

The first check should return `false`. Turn on **DEV** in the dashboard and check again. You should get `true`. PROD stays off.

In a running app, reuse one client. It receives flag updates automatically and checks flags in memory.

## Run locally

You'll need Java 25, Node.js 24 with npm, and Docker Compose. Run these commands from the repository root.

1. Copy `flag-server/.env.example` to `flag-server/.env.local` and fill in the database settings. Use `POSTGRES_HOST=localhost` and a random `JWT_SECRET` of at least 32 bytes.
2. Start PostgreSQL and the server.

   ```sh
   docker compose --env-file flag-server/.env.local up -d
   ./mvnw -pl flag-server spring-boot:run
   ```

3. In another terminal, start the [local dashboard](http://localhost:3000/login).

   ```sh
   npm --prefix dashboard ci
   npm --prefix dashboard run dev
   ```

The "Ask AI about this" button is optional, and hidden until you set it up. It needs [docs-assistant](https://github.com/xYuvrajx/docs-assistant) running: copy `dashboard/.env.example` to `dashboard/.env.local`, and fill in its address and API key.

To try the sample app, create `new-checkout` and a DEV key in the local dashboard. Copy `sample-client-app/.env.example` to `sample-client-app/.env.local` and set `FLAGS_API_KEY` to that key. Run `SampleClientApplication` in IntelliJ. Open [sample checkout](http://localhost:8081/api/checkout?userId=42&country=IN), turn on DEV and refresh. The checkout changes from `old` to `new`.

## Tests

```sh
docker compose --env-file flag-server/.env.local up -d
./mvnw test
```

Create `flag-server/.env.local` first (step 1 of Run locally). The tests that load the whole Spring context need the PostgreSQL from Compose, and leave nothing behind in it; the others are plain unit tests.
