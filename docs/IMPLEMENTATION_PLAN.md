# Implementation Plan — Electricity Bill Generator (Web Edition)

> Execution tracker for AI-assisted, multi-session development.
> Each phase ends with a verifiable check. Current status: **all core phases complete**.

## Ground rules

1. Small phases; each phase is implemented, then tested, before the next starts.
2. The billing algorithm from the console project is preserved **exactly** — it may
   only be touched inside `BillingService` with the reference test table re-run.
3. No database is introduced unless separately justified and approved.
4. Every change keeps `mvn test` green.

## Phase overview

| # | Phase | Scope | Status |
| --- | --- | --- | --- |
| 0 | Analysis | Read the mini-project report, extract tariff rules, test table, team, terminology | ✅ Done |
| 1 | Project scaffold | Maven `pom.xml` (Java 17, Spring Boot 3.3, Thymeleaf, Validation, OpenPDF), package layout, `application.properties` (incl. `accept-float-as-int=false`) | ✅ Done |
| 2 | Billing core | `BillingService` (progressive slabs ported 1:1), `NumberToWords`, records (`BillRequest`, `BillResponse`, `SlabLine`, `TariffSlab`); unit tests for the exact table (0/100/101/200/201/250 + boundaries) | ✅ Done |
| 3 | Web API | `BillApiController` (`/api/bills/calculate`, `/api/bills/pdf`), `PageController` (dashboard), `ApiExceptionHandler` (400/500 JSON errors); MockMvc tests incl. negative & decimal rejection | ✅ Done |
| 4 | PDF receipts | `PdfReceiptService` with OpenPDF: header band, consumer block, slab table, totals, amount in words, disclaimer; bundled DejaVu fonts for the ₹ glyph | ✅ Done |
| 5 | UI | Thymeleaf dashboard: stats cards, billing form, receipt, tariff card, history; custom CSS design system (light/dark), responsive layout, print styles | ✅ Done |
| 6 | Client logic | `app.js`: theme toggle, form → AJAX, receipt rendering, LocalStorage history (search/filter/sort/delete/clear), toasts, PDF download, print | ✅ Done |
| 7 | Verification | `mvn test` green; app booted and exercised in a real browser (desktop + mobile viewports, both themes); PDF receipt rendered and visually inspected | ✅ Done |
| 8 | Repository readiness | README, INSTALLATION, TEST_CASES, screenshots, `.gitignore`, `.env.example`, initial git commit, distributable zip | ✅ Done |

## Verification checklist (per phase)

- **Phase 2:** `BillingServiceTest.requiredCalculationTable` — 0→50, 100→350,
  101→355, 200→850, 201→857, 250→1200 (plus 1/150/300/100000 boundary extras).
- **Phase 3:** `BillApiControllerTest` — negative units → 400
  `"Units cannot be negative"`; decimal `250.5` → 400
  `"Units must be a whole number…"`; missing name/units → 400 with field errors;
  PDF endpoint returns a `%PDF` document; dashboard renders.
- **Phase 5/6 (manual, via headless browser):** generate a 250-unit bill and see
  ₹1,200; reload → history persists (LocalStorage); search/filter/sort work;
  dark theme toggle persists; 375 px viewport has no horizontal overflow;
  print preview shows receipt only.
- **Phase 7:** generated PDF opened and inspected page-by-page.

## How to continue in a new AI session

1. Read `PROJECT_STATUS.md` (this file) and `docs/ARCHITECTURE.md` first.
2. Run `mvn test` to confirm the baseline is green.
3. Pick an item from the roadmap below; keep changes phase-sized, update this file
   when the phase is done, and keep the tariff contract tests passing.

## Roadmap (not implemented — for future sessions)

| Candidate | Notes |
| --- | --- |
| Server-side history (H2/Postgres) | Needs approval per spec; would add `repository/` layer + migration for existing LocalStorage history. `BillingService` stays unchanged. |
| Editable tariff configuration | Move slab rates/fixed charge to `application.properties` with the same defaults; keep the illustrative values as defaults to satisfy the preservation contract. |
| CSV export of history | Pure client-side addition on top of LocalStorage. |
| Multiple languages | Thymeleaf i18n `messages_*.properties`. |
| Authentication | Only needed if the app is deployed beyond localhost. |
| Late fees / taxes / subsidies | Out of scope of the preserved algorithm; would change the test table. |
