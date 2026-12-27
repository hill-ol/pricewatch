# PriceWatch

[![CI](https://github.com/hill-ol/pricewatch/actions/workflows/ci.yml/badge.svg)](https://github.com/hill-ol/pricewatch/actions/workflows/ci.yml)

A self-hosted price tracker for Shopify stores. Paste a product link, name your price, and PriceWatch checks the price on a schedule and emails you when it drops to your target or below. It's invite-only: people sign in with Google, and each person sees and gets alerts for only their own items. Visitors without an invite can try a demo account with sample items.

![The PriceWatch dashboard: an "Add product" form beside two watched items, one at its target price with a Purchase button, one still $25 above its target](docs/dashboard.jpg)

## Features

- **Accounts by invite.** Sign in with Google. The admin makes single-use invite links, optionally locked to one email, sees who used each one, and can revoke them. Everyone's items, codes and alerts are their own.
- **Try the demo.** Visitors without an invite can open a throwaway demo account with sample items, price history and discount codes. Each visitor gets their own, it sends no emails, and it's deleted after a day. It's off unless `PRICEWATCH_DEMO=true`.
- **Track any Shopify product variant.** Paste a product URL (with `?variant=`) and PriceWatch reads the price from the store's public Storefront GraphQL API. No scraping and no API key.
- **Scheduled checks with full history.** A new item is checked as soon as it's added, then every 6 hours (configurable), and every result is kept as price history.
- **One alert per price drop.** You get one email when an item reaches your target, sent to the Google account you signed in with. If the price climbs back above it, the alert re-arms for the next drop; if an email fails, it's retried on the next run.
- **Discount codes.** Add a code to an item and PriceWatch checks it against the store's cart right away. Alerts use the price with the best working code, codes are rechecked on every run, and the Purchase button applies the code for you.
- **Codes from store emails (admin only).** Each store gets its own Gmail address (`you+pw-<store>@gmail.com`). Sign up for the store's emails with it, and PriceWatch reads what arrives, checks any codes it finds, and adds the ones that work. They're read from the admin's Gmail, so only the admin has them.
- **Details view.** Click any item for an interactive price chart (with your target line and a marker on the lowest price seen), lowest and highest prices, and a log of every price change.
- **Edit targets in place.** Change a target price from the details view; the alert state updates to match.
- **Works on phones.** The layout adapts down to 320px wide, with full-width buttons and larger tap areas on touch screens.
- **Thoughtful UI touches.** Loading skeletons shaped like the real content, smooth open and close transitions, and a small confetti celebration the first time an item hits its target. All motion respects the system "reduce motion" setting.

![The details view for one item: current, target, lowest and highest prices, a price-history chart with the target line, and a list of recent price changes](docs/details.jpg)

## Tech stack

| Layer    | Tech |
|----------|------|
| Backend  | Java 21, Spring Boot 4 (Web MVC, Data JPA, Validation, Mail, Scheduling, Actuator), Spring Security with Google sign-in, Spring Session |
| Database | PostgreSQL 17, schema managed by Flyway migrations |
| Frontend | React 19, TypeScript, Vite, Phosphor Icons |
| External | Shopify Storefront GraphQL API, Google sign-in (OpenID Connect), Gmail (SMTP for alerts, IMAP for store emails) |
| Packaging | Docker: one image serves the API and the built frontend |
| CI       | GitHub Actions: backend tests on a real Postgres (Testcontainers), frontend lint and build, Docker image build and health check |

## How it works

```
React UI ──REST──▶ WatchedItemController ──▶ WatchedItemService ──▶ repositories ──▶ Postgres
                   (validation, errors        (business rules,          ▲
                    as RFC 9457 JSON)           transactions)           │
                                                                        │
              @Scheduled PriceCheckService ─────────────────────────────┘
                 │                 │
                 ▼                 ▼
          PriceSource          Notifier
     (ShopifyPriceSource)  (EmailNotifier)
```

- **Layers.** The controller only translates HTTP; `WatchedItemService` owns the business rules and transactions; repositories own persistence.
- **Accounts and access.** Spring Security handles Google sign-in and keeps sessions in Postgres, and requests that change something need a CSRF token. Every item lookup also checks the owner, so someone else's item answers `404` as if it didn't exist. Each person can watch up to 25 items.
- **Demo accounts.** "Try the demo" makes a real account with its own sample data and signs the browser in to it, so a demo runs the same code as everyone else. The scheduled checks skip demo items and never email a demo, a demo can watch 8 items, and at most 200 run at once. An hourly job deletes demos older than a day and ends their sessions, so no browser stays signed in to a deleted account.
- **Pluggable sources and channels.** `PriceCheckService` depends only on the `PriceSource` and `Notifier` interfaces, so another store or notification channel (SMS, Slack) needs no change to the scheduling or alert logic.
- **No lost edits.** A price check and a target change can touch the same item at once. The check fetches the price first and then reloads the item before saving, and JPA optimistic locking (`@Version`) rejects a stale save instead of silently overwriting a newer change. The API answers such a clash with `409 Conflict`.
- **Schema as code.** Flyway applies versioned SQL migrations at startup, and Hibernate only checks that the entities match them, so the database never changes behind your back.
- **Resilient fetching.** Shopify requests have connect and read timeouts, so one slow store can't stall every check, and one failing item never stops the rest.
- **Safe input.** Requests are validated: the store must be a plain public hostname (blocking requests to `localhost`, IP addresses and the like) and product links must be `http(s)` (blocking `javascript:` links).
- **Clear errors.** Every error is an RFC 9457 problem response; validation errors name each failing field, and the UI shows the message next to that field.

## Frontend design system

The UI is built from a small in-app component library in [`frontend/src/ui`](frontend/src/ui):

- **Design tokens** ([`tokens.css`](frontend/src/ui/tokens.css)): every color, radius, shadow, font and timing value lives in one file, so a palette change is a single-file edit. All text colors meet WCAG AA contrast.
- **Components:** `Button`, `IconButton`, `Badge`, `Card`, `Field`, `Input`, `Notice`, `Collapse`, `Skeleton`, `Confetti`, `CopyValue` and `LogoMark`, plus a `useLoad` hook for loading data when a view opens.
- **Accessibility built in:** `IconButton` requires a label, `Field` links its label, hint and error to the input automatically, notices announce themselves to screen readers, and every control has a visible keyboard focus style.
- **Typography:** Bodoni Moda for the page title and Public Sans for everything else, both self-hosted (no calls to Google Fonts).

## Running locally

**Prerequisites:** Java 21+, Node 20+, and Docker (Docker Desktop on Windows and macOS) running.

### 1. Google sign-in

PriceWatch is invite-only, and everyone signs in with Google. You need a Google OAuth client once (about 5 minutes):

1. In [Google Cloud Console](https://console.cloud.google.com/), create a project, e.g. "PriceWatch".
2. Open **Google Auth Platform** and click **Get started**. Enter the app name and your email, choose **External**, and finish.
3. Under **Audience**, click **Publish app**. PriceWatch only asks for your name, email and picture, so Google doesn't need to review it. (Left in *Testing*, only people you add as test users can sign in.)
4. Under **Clients**, create a **Web application** client with these **Authorized redirect URIs**:
   - `http://localhost:8080/login/oauth2/code/google`
   - `http://localhost:5173/login/oauth2/code/google`
5. Copy the client ID and client secret. The secret is only shown once.

Then set, alongside the mail settings below:

| Variable | What it is |
|----------|------------|
| `GOOGLE_CLIENT_ID` / `GOOGLE_CLIENT_SECRET` | The client from step 5 |
| `PRICEWATCH_ADMIN_EMAIL` | Your Google account's email. The admin can always sign in, and invites everyone else |

The first time you sign in as the admin, any items from before accounts become yours.

For Docker, you can put these settings in `backend/.env` instead of your shell: copy [`backend/.env.example`](backend/.env.example). Git ignores `.env`.

### 2. Backend

Set the email settings (optional: without them the app runs, and alerts just log a failure). For Gmail, `MAIL_PASSWORD` must be an [app password](https://support.google.com/accounts/answer/185833), not your normal password.

```bash
export MAIL_USERNAME=you@gmail.com
export MAIL_PASSWORD=your-app-password
```

On Windows PowerShell:

```powershell
$env:MAIL_USERNAME = "you@gmail.com"
$env:MAIL_PASSWORD = "your-app-password"
```

```bash
cd backend
./mvnw spring-boot:run
```

This also starts Postgres from [`backend/compose.yaml`](backend/compose.yaml) in Docker and creates the tables on the first run. Sign-ins are kept in Postgres too, so a restart doesn't sign anyone out. The API runs on `http://localhost:8080`. Data is kept in the `pricewatch_pricewatch-data` Docker volume, so it survives restarts.

**Running from IntelliJ:** use the *PricewatchApplication* run configuration, not Maven's `spring-boot:run` goal, and set two things under *Run → Edit Configurations*:

- **Environment variables:** `GOOGLE_CLIENT_ID`, `GOOGLE_CLIENT_SECRET`, `PRICEWATCH_ADMIN_EMAIL`, `MAIL_USERNAME` and `MAIL_PASSWORD`. Variables set in a terminal don't reach a run configuration. Add `PRICEWATCH_DEMO=true` to try the demo.
- **Working directory:** the `backend` folder (*Modify options → Working directory* if the field is hidden). Otherwise startup fails with `No Docker Compose file found`.

### 3. Frontend

```bash
cd frontend
npm install
npm run dev
```

Open `http://localhost:5173`. The Vite dev server proxies the API and Google sign-in to the backend, so sign in at `http://localhost:5173`.

### 4. Add an item

On any Shopify store, open a product, select a size or option so the URL includes `?variant=...`, and paste that URL into the form.

### 5. Store emails (optional)

Only the admin has store emails, since they use the admin's Gmail. They use the same Gmail login as alerts, so `MAIL_USERNAME` and `MAIL_PASSWORD` must be set. Without them, the item page says so and nothing is read.

1. Open an item. **Store emails** shows that store's address, e.g. `you+pw-the-lola-blanket@gmail.com`. Gmail delivers it to your normal inbox.
2. Sign up for the store's emails or text-and-email offers on its website with that address.
3. If the store sends a confirmation email, a **Confirm subscription** button appears on the item page. It shows which site it opens; check it before clicking.
4. Every 15 minutes, PriceWatch reads unread mail sent to `+pw-` addresses, marks it read, and checks any codes in it. Working codes appear under Discount codes as **From email**, and an item that reaches its target gets its alert right away.

To check it works, send the store's address an email containing `Use code <a real code>` from another account. Within 15 minutes the code should appear, and the backend log shows `Email "…" for <store>: 1 new code(s)`.

### 6. Demo mode (optional)

Set `PRICEWATCH_DEMO=true` before starting the backend, and the sign-in page shows **Try the demo**. Each click makes a new demo account with four made-up items, so nothing reaches a real store or inbox. Product and Purchase links are off in a demo, since the sample stores aren't real sites.

### Running with Docker

To run the same image a server would, with no Java or Node needed:

```bash
docker compose -f backend/compose.yaml --profile app up --build
```

Open `http://localhost:8080`: the UI and the API share one port. The Google, mail and demo settings are read from your shell, as in steps 1 and 2. Stop the other backend first, since both use port 8080. It uses the same Postgres and data as the local setup.

To run the image anywhere else, build it with `docker build -t pricewatch .` and set `SPRING_DATASOURCE_URL` (`jdbc:postgresql://host:5432/db`), `SPRING_DATASOURCE_USERNAME` and `SPRING_DATASOURCE_PASSWORD`, plus the Google and mail settings. Set `SPRING_PROFILES_ACTIVE=prod` so the session cookie is always `Secure`. Put it behind an https proxy on a private network that sends `X-Forwarded-Proto` and `X-Forwarded-Host` (Caddy does by default), so invite links and Google's redirect use https. Add the server's own `https://<host>/login/oauth2/code/google` to the Google client's redirect URIs. `GET /actuator/health` reports whether the app and its database are up.

### Configuration

Set these in `backend/src/main/resources/application.properties`, or pass them as `--name=value` arguments:

| Setting | Default | What it does |
|---------|---------|--------------|
| `pricewatch.check-interval` | `PT6H` | How often prices are checked (ISO-8601 duration, e.g. `PT5M` while testing) |
| `pricewatch.shopify.api-version` | `2026-07` | Shopify Storefront API version; Shopify retires each version after about a year |
| `pricewatch.shopify.connect-timeout` | `5s` | How long to wait to connect to a store |
| `pricewatch.shopify.read-timeout` | `10s` | How long to wait for a store's response |
| `pricewatch.inbox.poll-interval` | `PT15M` | How often store emails are read |
| `pricewatch.inbox.tag` | `pw` | The tag in store addresses (`you+pw-<store>@gmail.com`) |
| `pricewatch.inbox.max-per-poll` | `50` | Most emails read per run; the rest wait for the next |
| `pricewatch.inbox.host` / `port` | `imap.gmail.com` / `993` | The IMAP server to read from |
| `pricewatch.demo.enabled` | `false` | Shows "Try the demo" on the sign-in page. Set it with `PRICEWATCH_DEMO=true` |
| `pricewatch.demo.max-active` | `200` | Most demo accounts at once. Past it, starting a demo answers `503` |

## API

Everything except `/actuator/health`, `/invite/{token}` and `/demo` needs a signed-in session. Without one the answer is `401` with a problem body. Requests that change something also need the CSRF token: the backend sets an `XSRF-TOKEN` cookie, and the page sends it back in an `X-XSRF-TOKEN` header.

| Method   | Path          | Description |
|----------|---------------|-------------|
| `GET`    | `/me`         | Who's signed in: `{ name, email, pictureUrl, admin, demo }` |
| `GET`    | `/oauth2/authorization/google` | Start Google sign-in (a page link, not an API call) |
| `GET`    | `/invite/{token}` | Where invite links point: remembers the invite, then starts Google sign-in. A link that can't be used goes back to `/?signin=<reason>` |
| `POST`   | `/logout`     | Sign out |
| `GET`    | `/demo`       | `204` when the demo is on, `404` when it's off |
| `POST`   | `/demo`       | Start a demo: makes a demo account and signs this browser in to it. Answers `503` when too many demos are running |
| `POST`   | `/invites`    | Admin only. Make a single-use link that lasts 7 days: `{ email? }`; with an email, only that Google account can use it. Returns `{ invite, url }`, the only time the link is shown |
| `GET`    | `/invites`    | Admin only. Every invite, newest first, with its status (`OPEN`, `USED`, `EXPIRED`) and who used it |
| `DELETE` | `/invites/{id}` | Admin only. Delete an invite; someone who already used it keeps their account |
| `GET`    | `/items`      | List watched items, oldest first |
| `POST`   | `/items`      | Add an item: `{ name, productUrl, storeDomain, variantId, targetPrice }`. Answers `409` past 25 items (8 in a demo) |
| `PATCH`  | `/items/{id}` | Change the target: `{ targetPrice }`. If the current price is now above it, the alert re-arms |
| `GET`    | `/items/{id}/history` | Price checks for an item, oldest first: `[{ price, checkedAt }]` |
| `DELETE` | `/items/{id}` | Stop watching an item (also deletes its price history and codes) |
| `GET`    | `/items/{id}/codes` | The item's discount codes and what the store said about each |
| `POST`   | `/items/{id}/codes` | Add a code and check it with the store: `{ code }`. Returns the code and the updated item |
| `DELETE` | `/items/{id}/codes/{codeId}` | Remove a code. Returns the updated item |
| `GET`    | `/items/{id}/store-email` | The store's sign-up address and its latest email. For anyone but the admin: `{ enabled: false }` |
| `GET`    | `/actuator/health` | `{ "status": "UP" }` when the app and its database are up |

Errors use [RFC 9457](https://www.rfc-editor.org/rfc/rfc9457) problem details, for example:

```json
{
  "status": 400,
  "title": "Bad Request",
  "detail": "Some fields are invalid.",
  "errors": { "storeDomain": "must be a store hostname like example.myshopify.com" }
}
```

## Tests

The backend has 158 tests, each at the level that fits what it checks:

| Level | Covers |
|-------|--------|
| Unit tests | Alert rules (one email per drop, re-arming, retries), target changes, email content, code extraction, store addresses, reading emails, invite links, turning a Google sign-in into a PriceWatch user |
| HTTP client tests | Shopify responses and failures against a mock server, plus a real hanging server to prove the timeouts work |
| MockMvc | Every endpoint's status codes, validation (including the security rules above) and error bodies |
| Real database (Postgres 17 in Docker, via Testcontainers) | Service queries and delete cascades, that optimistic locking rejects a stale save, who may sign in (admin, invites, refusals), demo accounts (sample data, cleanup, ending their sessions), and that the whole app starts on the Flyway schema, keeps sessions in Postgres, and lets in only signed-in requests with a CSRF token |

Docker must be running, since the database tests start their own Postgres.

```bash
cd backend
./mvnw test
```

On every push, CI also lints and builds the frontend, and builds the Docker image and checks that it starts healthy:

```bash
cd frontend
npm run lint
npm run build
```

## Project structure

```
backend/src/main/java/io/github/hillol/pricewatch/
  controller/   REST endpoints and the problem-detail error handler
  security/     Google sign-in, sessions and who can reach what
  service/      business rules, scheduled price checks, Shopify client, alerts, store emails, accounts and invites
  model/        JPA entities (items, price checks, discount codes, store emails, users, invites)
  repository/   Spring Data repositories
backend/src/main/resources/db/migration/
                Flyway SQL migrations (never edit one that has run; add the next version)
frontend/src/
  account/      sign-in screen, user menu, invite panel, what each account can use
  ui/           design tokens and the component library
  items/        item card, details view, price chart, target editor
  components/   page header and the add-item form
  api.ts        every call to the backend, with typed errors
Dockerfile      builds the frontend and backend into one image
```

## Known limitations

- **Alerts come from one Gmail account:** every alert is sent from `MAIL_USERNAME` to each person's Google email, so they see that address, and Gmail caps sending at about 500 a day.
- **Admin access is set at sign-in:** after changing `PRICEWATCH_ADMIN_EMAIL`, people already signed in keep their old access until they sign out or their 14-day session ends.
- **Store emails need Gmail:** addresses use Gmail's `+` addressing. Mail that lands in Spam isn't read, only To and Cc are matched, and codes shown only in an image can't be found.
