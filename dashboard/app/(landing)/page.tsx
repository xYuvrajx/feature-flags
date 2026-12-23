import type { Metadata, Viewport } from "next";
import Link from "next/link";
import { hasAssistant } from "@/lib/assistant";
import AskAssistant from "../AskAssistant";
import DemoButton from "../DemoButton";
import RolloutPlay from "./RolloutPlay";
import flagsDark from "./images/flags-dark.webp";
import flagsLight from "./images/flags-light.webp";
import styles from "./page.module.css";

const REPO = "https://github.com/xYuvrajx/feature-flags";

export const metadata: Metadata = {
  title: { absolute: "Feature flags for Java apps" },
  description: "Turn a feature on for one user, one country or 25% of everyone, without redeploying. Try it with a ready-made project, no account needed.",
};

export const viewport: Viewport = {
  themeColor: [
    { media: "(prefers-color-scheme: light)", color: "#d8d8d4" },
    { media: "(prefers-color-scheme: dark)", color: "#2b2b29" },
  ],
};

// Runs before the page is painted, so logged-in people never see it
const SKIP_WHEN_LOGGED_IN = `try { if (localStorage.getItem("token")) location.replace("/projects") } catch {}`;

const CODE = `var user = new FlagContext("42",
    Map.of("country", "IN"));

if (flagClient.isEnabled(
        "new-checkout", user)) {
    showNewCheckout();
} else {
    showOldCheckout();
}`;

const RULES = [
  { who: "The people you name", why: "Your testers, or one customer who asked for it early.", json: `{ "users": ["42", "99"] }` },
  { who: "Everyone who matches", why: "A country, a plan, or anything else your app knows about them.", json: `{ "attribute": "country",\n  "operator": "IN",\n  "values": ["IN"] }` },
  { who: "A share of everyone", why: "Start at 5%, watch your errors, then go up. Nobody who has it loses it.", json: `{ "percent": 25 }` },
];

const JOURNEY = [
  { title: "Save", text: "The flag is locked while it saves, so two people changing it at once can't undo each other." },
  { title: "Push", text: "Once the change is committed, the server sends the new flags to every connected app over an open stream." },
  { title: "Check", text: "Apps keep their flags in memory. Checking one is a lookup, not a network call." },
  { title: "Recover", text: "If the server goes away, apps keep the flags they have, reconnect after 5 seconds and poll every 30." },
];

export default function LandingPage() {
  return (
    <>
      <script dangerouslySetInnerHTML={{ __html: SKIP_WHEN_LOGGED_IN }} />

      <div className={styles.hero}>
        <header className={styles.header}>
          <span className="wordmark">
            <span className="toggle-glyph" />
            feature-flags
          </span>
          <nav className={styles.nav} aria-label="Site">
            <a href={REPO} target="_blank" rel="noopener" className={styles.code}>
              View the code
            </a>
            <Link href="/login" className={styles.login}>
              Log in
            </Link>
          </nav>
        </header>

        <main className={styles.intro}>
          <div className={styles.pitch}>
            <h1>Ship it dark. Switch it on when you&apos;re ready.</h1>
            <p className={styles.lead}>Feature flags for Java apps. Turn a feature on for one user, one country or a share of everyone, without redeploying.</p>
            <Actions />
            <p className={styles.small}>The demo is your own project with five flags. No account needed.</p>
          </div>
          <RolloutPlay />
        </main>
      </div>

      <dl className={styles.figures}>
        <div>
          <dt>&lt; 1 second</dt>
          <dd>for a switch to reach every connected app</dd>
        </div>
        <div>
          <dt>0 network calls</dt>
          <dd>when an app checks a flag</dd>
        </div>
        <div>
          <dt>1% to 100%</dt>
          <dd>of your users, as fast or slow as you like</dd>
        </div>
      </dl>

      <section className={styles.band} aria-labelledby="flip-title">
        <h2 id="flip-title">Flip it here. Your running app follows.</h2>
        <div className={styles.pair}>
          <picture className={styles.screen}>
            <source srcSet={flagsDark.src} media="(prefers-color-scheme: dark)" />
            <img src={flagsLight.src} width={flagsLight.width} height={flagsLight.height} loading="lazy" alt="The Acme Shop project: a list of flags, each with its own DEV and PROD switch and rules" />
          </picture>
          <div className={styles.snippet}>
            <pre>
              <code>{CODE}</code>
            </pre>
            <p>
              Add <a href="https://central.sonatype.com/artifact/io.github.xyuvrajx/flag-client" target="_blank" rel="noopener">flag-client from Maven Central</a>, give it a key, and check flags like this. Spring Boot starts and stops it for you.
            </p>
          </div>
        </div>
      </section>

      <section className={`${styles.band} ${styles.who}`} aria-labelledby="who-title">
        <h2 id="who-title">Decide who gets it first</h2>
        <ul className={styles.rules}>
          {RULES.map((rule) => (
            <li key={rule.who}>
              <h3>{rule.who}</h3>
              <p>{rule.why}</p>
              <pre>
                <code>{rule.json}</code>
              </pre>
            </li>
          ))}
        </ul>
      </section>

      <section className={`${styles.band} ${styles.journey}`} aria-labelledby="journey-title">
        <h2 id="journey-title">From your click to every app</h2>
        <p className={styles.stack}>Java 25 and Spring Boot 4 on PostgreSQL, compiled to a native binary with GraalVM.</p>
        <ol>
          {JOURNEY.map((step) => (
            <li key={step.title}>
              <h3>{step.title}</h3>
              <p>{step.text}</p>
            </li>
          ))}
        </ol>
      </section>

      <footer className={styles.footer}>
        <h2>Switch something on</h2>
        <p className={styles.lead}>Your demo project is a shop with a new checkout at 25%, a dark theme still in DEV, and three more flags to play with.</p>
        <Actions />
        <div className={styles.credits}>
          <p>
            Built by <a href="https://yuvraj-chaudhari.vercel.app" target="_blank" rel="noopener">Yuvraj Chaudhari</a>
          </p>
          <p>
            <a href={REPO} target="_blank" rel="noopener">Code on GitHub</a>
            <a href="https://payments-by-yuvraj.vercel.app" target="_blank" rel="noopener">Payments, another project</a>
          </p>
        </div>
      </footer>

      {hasAssistant && (
        <AskAssistant className={`secondary ${styles.ask}`}>
          Ask AI<span> about this</span>
        </AskAssistant>
      )}
    </>
  );
}

function Actions() {
  return (
    <div className={styles.actions}>
      <DemoButton />
      <Link href="/signup" className={styles.signup}>
        Create account
      </Link>
    </div>
  );
}
