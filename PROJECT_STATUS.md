# PROJECT STATUS

> Living tracker so development can continue across different AI sessions / humans.
> Last updated: 2026-11-27 · **Version 1.0.0 — feature-complete, all tests green.**

## Snapshot

| Item | Value |
| --- | --- |
| Stack | Java 17 · Spring Boot 3.3.5 · Spring MVC · Thymeleaf · custom CSS · vanilla JS · OpenPDF · Maven |
| Build & test | `mvn test` → **44 tests, 0 failures** (incl. the required calculation table) |
| Run | `mvn spring-boot:run` → http://localhost:8080 |
| Database | None by design (bill history in browser LocalStorage) |
| Docs | [Architecture](docs/ARCHITECTURE.md) · [Implementation plan](docs/IMPLEMENTATION_PLAN.md) · [UI design](docs/UI_DESIGN.md) · [Test cases](docs/TEST_CASES.md) |

## Phase log

| Phase | Deliverable | Status |
| --- | --- | --- |
| 0 | Analyse original console project (uploaded PDF report) | ✅ 2026-11-27 |
| 1 | Maven scaffold, packages, configuration | ✅ 2026-11-27 |
| 2 | `BillingService` + `NumberToWords` + exact-table unit tests | ✅ 2026-11-27 |
| 3 | REST API + validation + error handling + MockMvc tests | ✅ 2026-11-27 |
| 4 | Server-side PDF receipt (OpenPDF, bundled DejaVu fonts for ₹) | ✅ 2026-11-27 |
| 5 | Thymeleaf dashboard + CSS design system (light/dark) | ✅ 2026-11-27 |
| 6 | Client JS: form flow, receipt, history (search/filter/sort), toasts, print | ✅ 2026-11-27 |
| 7 | Full verification: test suite + browser session (desktop/mobile, both themes) + PDF inspection | ✅ 2026-11-27 |
| 8 | Repository readiness (README, guides, screenshots, .gitignore, .env.example, git init) | ✅ 2026-11-27 |

## Design decisions already made (do not relitigate without reason)

1. **Tariff constants live only in `BillingService`** (illustrative values, preserved
   from the console project). The required test table must stay green.
2. **Server-authoritative calculation**: the browser sends only consumer info +
   units; both API endpoints recompute amounts server-side. Never move money math
   into `app.js`.
3. **No database**: history is LocalStorage (`ebg.bills.v1`); a server-side store
   is on the roadmap and needs explicit approval first.
4. **Custom CSS, not Bootstrap** (spec allows either) to stay CDN-free for offline
   demos; theme switching is CSS-variable based.
5. **PDF server-side** with OpenPDF; DejaVu Sans is bundled for the ₹ glyph
   (free license, kept in `src/main/resources/fonts`).
6. Non-integer units are rejected at deserialization
   (`spring.jackson.deserialization.accept-float-as-int=false`) — keep that
   property; it is what produces the "whole number" error.

## In-progress / TODO

Nothing — 1.0.0 scope is complete. See the roadmap in
[docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md) for candidate next
phases (server-side history, configurable tariff, CSV export, i18n, auth).

## Notes for the next session

- After any change to `BillingService`, run `mvn test` first: the exact table
  (0→50, 100→350, 101→355, 200→850, 201→857, 250→1200) is asserted there.
- UI work should follow the tokens and component rules in `docs/UI_DESIGN.md`
  so light/dark and responsive behaviour stay consistent.
- Verify any change on both themes and at a 375 px viewport before committing.
