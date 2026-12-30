# Saree Store: build roadmap

Work top to bottom. One slice per Claude Code session. Tick a slice when its checks pass and it is committed.

## How to run a slice

Paste this, with the slice number filled in:

```
Implement slice <N> from docs/ROADMAP.md.
Read only CLAUDE.md, that slice, the SPEC sections it lists, and the
STANDARDS section for the side you are working on (§2 backend, §3 frontend).
For UI work, also read docs/DESIGN.md and look at the screens the slice names.
First give me a plan in 10 bullets or fewer and wait for my OK.
Then implement it with tests, and run lint, typecheck and tests.
Then run the standards-reviewer subagent on your changes and fix every blocker
it reports. Repeat until its verdict is PASS.
Finish with: what changed, what you assumed, what is left, and the reviewer's
final report. Tick the slice in the roadmap only after a PASS.
```

The `standards-reviewer` subagent lives in `.claude/agents/standards-reviewer.md`. It is read-only and checks the diff against `docs/STANDARDS.md` and the spec.

Habits that save usage:
- Start each slice in a fresh session (`/clear`), so old context is not re-read.
- Commit after every slice. If a session goes wrong, reset to the last commit instead of arguing with it.
- Review the plan before approving. Fixing a plan is far cheaper than fixing code.
- Use the default model for most slices. Use the strongest model you have for slices 6.1 and 6.2, and for the review slices marked **(review)**.

---

## Phase 0: Foundations

- [x] **0.1 Monorepo scaffold.** SPEC §4. pnpm workspace with `apps/storefront` (Next.js App Router, TypeScript, Tailwind v4), `apps/admin` (Vite, React, TypeScript, Tailwind v4, TanStack Router and Query), `packages/ui`, `packages/api-client`, `packages/config` (shared tsconfig, ESLint, Prettier, Tailwind tokens). Root scripts from CLAUDE.md.
  Also set up the frontend enforcement from STANDARDS §3.1 to §3.3, §3.17 and §4: strict tsconfig flags, ESLint rule sets with zero warnings, path aliases, module-boundary and no-barrel rules, banned native dialogs, Prettier, `.npmrc` with `ignore-scripts`, pinned pnpm, pre-commit hook, commitlint, Vitest coverage gate.
  *Done when:* both apps start, share one component from `packages/ui`, `pnpm lint && pnpm typecheck` pass, and a deliberate violation (an `any`, a cross-app import) fails lint.
- [x] **0.2 Backend scaffold.** SPEC §4, §7.1, §13. Spring Boot with web, validation, JPA, security, Flyway, actuator, OpenAPI. Package layout from CLAUDE.md. Global Problem Details error handler with `code`. Request id logging. `docker-compose.yml` with Postgres and MinIO. Profiles `local`, `test`, `prod`. Testcontainers base test class.
  Also set up the backend enforcement from STANDARDS §2.1, §2.2, §2.8 and §4: Spotless, static analysis with warnings as errors, ArchUnit layering tests, JaCoCo gate, injectable `Clock`.
  *Done when:* `./mvnw verify` passes, `/actuator/health` is up against the Compose database, and a deliberate violation (a controller using a repository) fails the build.
- [x] **0.3 CI.** SPEC §12, STANDARDS §4. GitHub Actions for backend and frontends: lint, typecheck, test, build, coverage gates, dependency and secret scans. `.env.example` files. Protect `main`.
  *Done when:* CI is green on a pull request and red on a pull request that breaks a standard.

## Phase 1: Catalogue backend

- [x] **1.1 Schema, part 1.** SPEC §5.1, §6. Flyway migration for `admin_user`, `refresh_token`, `term`, `product`, `product_variant`, `product_term`, `product_image`, `store_settings`, `audit_log`, with all indexes and constraints. Entities and repositories. Seed data for the `local` profile only.
  *Done when:* migration applies cleanly, repository tests pass, and tests prove the database rejects reserved stock above stock on hand, a duplicate colour on one product, and a second primary image on one variant.
- [x] **1.2 Admin auth.** SPEC §7.3 (Auth), §11. Login, refresh with rotation and reuse detection, logout, me. Bootstrap admin. Role checks. Login rate limit.
  *Done when:* tests cover success, wrong password, expired token, rotated-token reuse, and role denial.
- [x] **1.3 Taxonomy.** SPEC §5.2, §6 (term, product, product_variant), §7.2, §7.3. Admin CRUD, reordering, name search and public `GET /taxonomy`. `STAFF` can view and create; only `OWNER` can change or delete. Every change is audit-logged. Two new term types, `SALE_LABEL` and `CARE`. New migration: allow both types, replace `product_variant.sale_label` with `sale_label_id` and `product.care_instructions` with `care_id`, both foreign keys with an index. Text already in the old columns becomes terms, so nothing is lost. Update the entities and the local seed data.
  *Done when:* tests cover CRUD for all six types, blocked deletion of a term in use (including as a sale label or care option), reordering, the audit entries, the public list leaving out sale labels and care, 401 and 403, both roles, and the migration converting existing text.
- [x] **1.4 Products, admin side.** SPEC §5.1, §5.2, §6 (product_variant, product_variant_colour), §7.3 (Products; Colours and stock, without mark-sold and sales). Create, update with optimistic locking, colours, `InventoryService` with `adjust-stock`, derived availability, publish rules, archive, code and slug generation, audit log. Sale label and care are sent as term ids. Variants with 1 to 5 ordered colours: new migration that replaces `product_variant.colour_id` with `product_variant_colour` and `colour_key` and converts existing rows. Update the entities and the local seed data.
  *Done when:* tests cover publish validation, immutability of codes and slug, version conflicts, every availability case in §5.1, rejected stock adjustments, 1 and 5 colours accepted but 0, 6 and repeated ones rejected, a duplicate `colour_key` on one product rejected, the same colours in a different order accepted, a variant code already in use returning 409, code and `colour_key` following the colour order, and the migration converting existing rows.
- [x] **1.5 Products, public side.** SPEC §5.1, §5.2, §7.2. List with filters (including `featured`), sort (without `popular`), pagination, search; detail; similar; lookup; sitemap; `GET /store`. Computed price fields.
  *Done when:* tests prove drafts, archived products, inactive colours, and piece counts never leak, each product appears once in a listing, the colour filter matches any of a variant's colours and picks the matching variant, values within one filter combine with OR and different filters with AND, colour, price and on-sale match on the same variant, colours come back in order, sold-out visibility rules hold, sold-out colours are ignored unless the whole product is sold out, fully sold-out products come last in every sort, pages never repeat or skip a product, and every search word must match somewhere.
- [x] **1.6 API client generation.** SPEC §4. Export OpenAPI, generate TypeScript types and a typed fetch client into `packages/api-client`, add `pnpm gen:api`, and a CI check that fails when it is stale.

## Phase 2: Images

- [x] **2.1 Image upload.** SPEC §7.3 (Images), §11. Images belong to a colour (variant). Presigned upload URL, confirm with server-side checks, alt text, primary, reorder, delete. MinIO locally, S3-compatible config for production.
  Also from slice 1.4: deleting the last photo of an active colour on a published saree is rejected (409 `PRODUCT_NOT_PUBLISHABLE`), and so is an edit that removes its last alt text. Deleting a colour must also delete its stored files, after commit; until then only the image rows go.
  *Done when:* integration tests run against MinIO in Testcontainers, limits are enforced, and the last photo of an active colour on a published saree cannot be deleted.

## Phase 3: Admin app

Screens are in `docs/design/screens`, each as `<name>-desktop.webp` and `<name>-phone.webp`.

- [x] **3.0a Colour parts and small fields, backend.** SPEC §5.1, §6 (product, product_variant_colour, product_image, store_settings), §7.2, §7.3 (Products, Colours and stock, Images). Without collections, and without the per-colour list. New migration. Parts and exact shades: `colours` replaces `colourIds` in the variant requests and responses, and public `colours` get `part` and the exact `hex`. A list colour repeated as one `BODY` and one `BORDER`. Photo labels, blouse length, and `openingHours` and `holdHours` in `GET /store`. Update the local seed data and run `pnpm gen:api`.
  *Done when:* tests prove that existing data keeps working without a part, shade or label; `hex` is the exact shade when there is one and the list colour's otherwise; a wrong `shadeHex` is rejected; a repeated colour is accepted only as one `BODY` and one `BORDER`; the shade never changes filters, `colour_key` or codes; parts and shades can change after publishing but the colours cannot; a saree can be published without photo labels; a blouse length without a blouse piece is rejected; and `holdHours` follows the setting.
- [ ] **3.0b Per-colour list, backend.** SPEC §5.2, §7.2, §7.3 (Products). `GET /products` returns one card per colour, and similar and lookup return the same card; this reworks the list, sort and search from slice 1.5. The `bodyColour`, `borderColour` and `available` filters, the `onePerSaree` option, `displayVariantId` on the detail, and admin search by colour name. Run `pnpm gen:api`.
  *Done when:* tests prove that every filter, the price sort, the count and paging work per colour; pages never repeat or skip a colour; body and border filters match only on the same colour version; a sold-out colour is listed only when the whole saree is sold out, and then last; a whole variant code lists only that colour; similar has one colour per saree; `available` leaves out held and sold-out colours; `onePerSaree` picks the first available matching colour in the saree's order, with count and paging per saree and none repeated or skipped; and drafts, inactive colours and piece counts still never leak.
- [ ] **3.0c Collections, backend.** SPEC §5.1, §6 (term, collection_variant), §7.2, §7.3 (Products, Taxonomy). New migration. The `COLLECTION` term type with cover photo and "show on home", public and admin `GET /collections`, adding and removing colours, the `collection` filters, `collectionIds` on admin variants. Update the local seed data and run `pnpm gen:api`.
  *Done when:* tests prove that the filter lists only the colours in the collection; a colour added to a saree later is not in it; deleting a collection leaves its sarees and colours unchanged, and deleting a colour or cover photo leaves the collection working; adding and removing twice is harmless; both roles, 401 and 403; `showOnHome` and `coverImageId` are rejected for other term types; and empty and inactive collections, and covers from colours that are not listed, never reach shoppers.
- [ ] **3.1 Shell and auth.** SPEC §9, §16.2. The DESIGN.md tokens and the admin font. The sidebar, and the bottom bar on phones, as in every `admin-*` screen except `admin-reports`. Layout, navigation, login page, in-memory token, silent refresh, route guards by role, API client wiring, error and loading patterns. English message file, translation hook with typed keys, and the lint rule against hardcoded text.
- [ ] **3.2 Taxonomy screens.** SPEC §9, §5.1, §7.3 (Taxonomy). Screen: `admin-collections`. The lists, and the collections page with order, show on home, cover photo, adding and removing single colours, and delete after a confirmation.
- [ ] **3.3 Product list and form.** SPEC §9, §5.1, §5.2, §7.3 (Images), §14 (image CORS). Screens: `admin-sarees`, `admin-add-saree`. Table with search and filters; create and edit form with React Hook Form and Zod; variants with 1 to 5 ordered colours, quantities and stock adjustment; a warning, which staff can continue past, when another variant has the same colours in a different order; sale pricing; adding a sale label or care option from within the form; category; blouse length; collections; publish, unpublish, archive; server validation errors shown on fields.
  Each colour can have a part and an exact shade, picked with a colour picker or by tapping one of the variant's photos. For that, this slice also adds uploading a photo. Before uploading, the browser resizes photos to at most 2400 px, converts them to WebP or JPEG and removes GPS and all other metadata. It shows a clear message if it cannot read a HEIC file. The server check stays.
  *Done when:* tests prove that tapping a photo gives the shade at that point, for a new and for a saved photo; that a photo with GPS data has no metadata left when it is uploaded; and that a motion photo (a JPEG with an attached video) loses the video and its location data when the browser converts it.
- [ ] **3.4 Image manager.** SPEC §9, §7.3 (Images). Screen: `admin-add-saree`. Per colour, on top of the upload from slice 3.3. Progress, drag to reorder, set primary, alt text, optional label, delete. Alt text is prefilled from the saree name, colour title and label.
- [ ] **3.5 (review) Admin review.** Ask Claude to review Phases 1 to 3 against the spec for security, consistency, and missing tests. Fix what it finds.

## Phase 4: Storefront

- [ ] **4.1 Shell and home.** SPEC §8.1, §8.2 (Mobile navigation), §16.1, §16.2. Screen: `store-home`. Layout, header, footer, sticky bottom navigation on phones, storefront font, home page with banner, collections and new arrivals (one colour per saree), hold time from `GET /store`, static pages as placeholders. Language routing, message files, translation hook and its server equivalent, and the header switcher, with only English enabled.
- [ ] **4.2 Listing.** SPEC §8.1, §8.2. Screen: `store-list`. One card per colour with its colour title, filters (several values each, but one price range at a time), "In the shop now", and sort in URL params, pagination, empty states. Mobile filter drawer. When a shopper searches for a full saree code, clear the other filters.
- [ ] **4.3 Detail page.** SPEC §8.2. Screen: `store-saree`. Hold time from `GET /store`. Heading and version picker with colour titles, a small photo of each variant, synced to `?colour=<colourKey>`, gallery with zoom, price and badges, details, similar sarees, sold-out and reserved states per variant.
- [ ] **4.4 SEO and cache refresh.** SPEC §8.3, §8.4. Metadata, Open Graph, JSON-LD, sitemap, robots, `/api/revalidate`, and the backend webhook fired after commit.
  *Done when:* a link-preview debugger shows image, title, and price, and editing a product in admin updates the storefront within seconds. Tests prove that changing a price, a part, an exact shade or a photo label on a published saree calls the webhook.
- [ ] **4.5 Languages, backend.** SPEC §6 (translation tables), §7.2, §7.3 (Translation), §16.3. First choose the translation provider: compare the candidates on real saree descriptions in all four languages, have someone who reads each language judge the results, and wait for approval. Then: migration, `translation` module with the provider behind an interface, draft endpoint, translations in the product and term endpoints, `?lang=` with English fallback, search in translated names.
  *Done when:* tests with the fake provider prove that saving works while it is down, changed English marks translations outdated without replacing them, each field falls back by itself, and search finds a saree by its name in each of the four scripts.
- [ ] **4.6 Languages, screens.** SPEC §9, §16. Translation fields and draft button in the admin product and taxonomy forms, `pnpm i18n:translate` and `pnpm i18n:check` (in CI), language suggestion, fonts per script, `hreflang` and sitemap per language, drafted message files for the four languages. The four stay disabled until reviewed.
  *Done when:* a missing key or broken placeholder in an enabled language fails CI, and with a language enabled in a test, its pages, switcher, `hreflang` and sitemap are correct.

## Phase 5: Interest signals

- [ ] **5.1 Events.** SPEC §6 (event), §7.2, §10. Migration, `POST /events`, bot filter, rate limit, retention job. Storefront tracker utility with batching and visitor id. Track `PRODUCT_VIEW` and `LIST_VIEW`. Add the `popular` sort to `GET /products` (SPEC §7.2), based on real views of each colour. `DELETE /variants/{id}` (slice 1.4) must from now on be refused when the variant has events (SPEC §5.1).
- [ ] **5.2 Wishlist.** SPEC §8.2. Persisted store of variant ids, heart button, `/wishlist` page hydrated by lookup, events.
- [ ] **5.3 Share and WhatsApp.** SPEC §8.2. Share button, "I'm interested on WhatsApp", "Send my wishlist on WhatsApp", events. Unit tests for the message builder.

## Phase 6: Reservations

- [ ] **6.1 Reservation backend.** SPEC §5.3, §6 (reservation, sale), §7.2, §7.3 (Reservations), §11. Migration, state machine service using `InventoryService` with product and variant row locking (SPEC §5.3), public and admin endpoints, anti-abuse rules, phone normalisation, audit log. Quoted price: `quoted_price_paise` in the migration, `expectedPricePaise` in the reserve request, and 409 `PRICE_CHANGED` with `currentPricePaise`, which also goes into the documented error body and `ApiError`. An optional agreed price (`quotedPricePaise`) for manual reservations, recorded in the audit entry. `DELETE /variants/{id}` (slice 1.4) must from now on be refused when the variant has reservations or sales (SPEC §5.1).
  *Done when:* every row of the §5.3 table has a test, invalid transitions return 409, and the concurrency test passes. Tests also prove that the effective price is stored for shopper and manual reservations, including during a sale, and stays the same when the price changes later; a higher or lower expected price returns 409 `PRICE_CHANGED` with the current price and creates nothing; a repeat request returns the existing reservation even after a price change; completing uses the quoted price unless another one is given; and a manual reservation stores the agreed price when one is entered and the effective price when not, rejects 0 and negative prices, and records the price in its audit entry.
- [ ] **6.2 Expiry and cascades.** SPEC §5.3, §5.4. Scheduled expiry job, cancel pending when a colour sells out, `mark-sold`, sales list, and void-sale endpoints.
  *Done when:* tests use a controllable clock to prove expiry and idempotency.
- [ ] **6.3 Storefront reservation flow.** SPEC §8.2. Reserve form, success screen with reference and WhatsApp button, `/reservations` page, shopper cancel, error handling for unavailable products. The quoted price on the success screen and `/reservations`, and a step to confirm the new price on `PRICE_CHANGED`.
  *Done when:* tests prove the form sends the price that was shown, `PRICE_CHANGED` shows both prices and keeps what was typed, nothing is sent again until the shopper confirms, the second request carries the new price, and `/reservations` shows the quoted price.
- [ ] **6.4 Admin reservations.** SPEC §9. Screen: `admin-requests`, with the hold time from `GET /store`. Inbox with tabs, waitlist count, confirm, cancel, complete, extend, notes, manual reservation, new-request badge. The quoted price in the inbox, and filled in when completing. An optional agreed price per piece in the manual reservation form.
  *Done when:* tests prove the inbox shows the quoted price rather than the current one, and that completing starts with it and sends another price when the admin changes it, and that the manual form sends the agreed price when entered and none when left empty.
- [ ] **6.5 (review) Reservation review.** Ask Claude to try to break the reservation rules: races, double submits, expired holds, abuse. Fix what it finds.

## Phase 7: In-store and analytics

- [ ] **7.1 In-store view.** SPEC §9. Screen: `admin-shop`. Available-now grid, search by code, pieces left, quick mark sold and reserve, undo sale, phone-friendly.
- [ ] **7.2 Analytics backend.** SPEC §7.3 (Analytics), §10. Overview, products, sales by channel, inventory, insights.
- [ ] **7.3 Dashboard and analytics screens.** SPEC §9. Screen: `admin-reports`, inside the admin sidebar.
- [ ] **7.4 Settings and users.** SPEC §7.3, §9. Store settings and admin user management, OWNER only.

## Phase 8: Hardening and launch

- [ ] **8.1 Security, accessibility, performance pass.** SPEC §11, §12. Headers, CORS, rate limits, upload checks; keyboard and contrast checks; Lighthouse on mobile.
- [ ] **8.2 End-to-end tests.** SPEC §12. The four Playwright flows.
- [ ] **8.3 Deployment.** SPEC §13, §14. Dockerfile, hosting choice, staging and production environments, domains, backups with a restore test, error tracking, uptime checks.
- [ ] **8.4 Content and launch check.** Review each language's messages and enable the ones that are ready. Real About, Contact, and Privacy text; real products and photos; WhatsApp link previews tested on real phones; remove bootstrap admin variables.

---

## After v1

See SPEC §15. Likely first: new-reservation alerts, home page banners, bulk product import. Later: payments and orders, coupons, customer accounts, reviews, mobile app, WhatsApp automation, admin in other languages.
