# Architecture Proposal — Electricity Bill Generator (Web Edition)

> Status: **Implemented** (phases tracked in [PROJECT_STATUS.md](../PROJECT_STATUS.md)).
> This document is the design proposal that preceded implementation, updated with the
> as-built details so it can also serve as the system's design reference.

## 1. Analysis of the original project

The uploaded report (`Electricity_Bill_Generator_Mini_Project_Final.pdf`, 20 pages)
describes a **Java console application** (`ElectricityBillGenerator.java`) with:

| Aspect | Original (console) |
| --- | --- |
| Interaction | `Scanner` prompts: consumer name → consumer number → units |
| Tariff | First 100 units @ ₹3.00, next 100 @ ₹5.00, above 200 @ ₹7.00 |
| Fixed charge | ₹50.00, always added |
| Algorithm | `calculateEnergyCharge(int units)` — progressive slabs, O(1) |
| Validation | `hasNextInt()` (rejects non-integers) + negative check |
| Output | Plain-text "ELECTRICITY BILL" with `Rs. %.2f` amounts |
| Storage | None (one bill per run) |
| Known limits (per report §14) | no GUI, no history, no PDF, illustrative tariff |

**What the report explicitly lists as future scope** — GUI, PDF receipts, monthly
history, automated tests — is precisely what this web edition delivers, while keeping
the billing algorithm byte-for-byte equivalent.

### Preservation contract

The web port reproduces the original calculation exactly:

```
if units ≤ 100        energy = units × 3
else if units ≤ 200   energy = 100×3 + (units − 100)×5
else                  energy = 100×3 + 100×5 + (units − 200)×7
total                 = energy + 50
```

Reference values (from the report's own test table, now automated in
`BillingServiceTest`): `0→50, 100→350, 101→355, 200→850, 201→857, 250→1200`,
negative and non-integer input rejected.

## 2. Technology stack (as agreed)

| Layer | Choice | Why |
| --- | --- | --- |
| Language / runtime | Java 17 (compiles to release 17) | required stack |
| Web framework | Spring Boot 3.3 (Spring MVC) | required stack; embedded Tomcat |
| Server-side templates | Thymeleaf | required stack; renders dashboard shell, tariff card, error page |
| Client | HTML5 + CSS3 + vanilla JavaScript (custom CSS, no Bootstrap dependency) | spec allows "Bootstrap 5 **or** custom CSS"; custom CSS = zero CDN/network dependency for demos, full control of the light/dark themes |
| PDF | OpenPDF 1.3.x (server-side) | LGPL/MPL fork of iText 4; receipts generated in Java, not JS |
| Persistence | **None** — browser LocalStorage for bill history | spec: LocalStorage for initial history, no DB unless justified |
| Build | Maven | required stack |
| Tests | JUnit 5 + AssertJ + Spring MockMvc | required: exact calculation table as automated tests |

## 3. MVC architecture

```
┌────────────────────────── Browser ──────────────────────────┐
│  Thymeleaf-rendered dashboard (index.html)                  │
│  static/css/style.css      static/js/app.js                 │
│  ─ form ─► fetch POST /api/bills/calculate ──┐              │
│  ─ receipt ◄── BillResponse JSON ────────────┤              │
│  ─ history (LocalStorage, client-side only)  │              │
│  ─ PDF ◄── fetch POST /api/bills/pdf ────────┘              │
└──────────────────────────────┬──────────────────────────────┘
                               │ JSON (validated request)
┌──────────────────────────────▼──────────────────────────────┐
│ web layer (controllers — no business logic)                 │
│   PageController      GET  /            → "index" (Thymeleaf)│
│   BillApiController   POST /api/bills/calculate            │
│                       POST /api/bills/pdf                  │
│   ApiExceptionHandler → clean 400/500 JSON errors          │
├─────────────────────────────────────────────────────────────┤
│ service layer (business logic only)                         │
│   BillingService      THE authoritative calculation         │
│                       • computeSlabs() (ported 1:1)         │
│                       • fixed charge, total, bill number    │
│   PdfReceiptService   receipt PDF (OpenPDF + bundled fonts) │
├─────────────────────────────────────────────────────────────┤
│ model (immutable Java records, no logic)                    │
│   BillRequest (validated DTO) · BillResponse · SlabLine ·   │
│   TariffSlab          util: NumberToWords (Indian numbering)│
└─────────────────────────────────────────────────────────────┘
```

**Separation rules enforced in this codebase**

1. All money math lives in `BillingService`; controllers only delegate.
2. Templates (`templates/`) and static assets (`static/`) contain no Java; the only
   server-side values they print come from the `Model` (tariff rows, fixed charge).
3. The browser never sends amounts — only consumer info + units. Every endpoint
   **recomputes** the bill server-side, so the display and the PDF can never drift
   from the authoritative algorithm.
4. Validation happens twice on the backend: Jackson (`accept-float-as-int=false`
   rejects `250.5` during deserialization) and Bean Validation (`@Min(0)`,
   `@NotBlank`, …), plus a defensive range guard inside `BillingService`.

## 4. Folder structure (as built)

```
electricity-bill-generator/
├── pom.xml                          Maven build (Java 17, Spring Boot 3.3)
├── README.md                        project overview + screenshots
├── INSTALLATION.md                  step-by-step setup guide
├── PROJECT_STATUS.md                phase tracker for AI-assisted development
├── .gitignore                       build/output exclusions
├── .env.example                     optional environment variables
├── docs/
│   ├── ARCHITECTURE.md              this document
│   ├── IMPLEMENTATION_PLAN.md       phased plan + status
│   ├── UI_DESIGN.md                 UI/UX design plan
│   ├── TEST_CASES.md                full test matrix
│   └── screenshots/                 dashboard, receipt, dark mode, mobile
└── src/
    ├── main/
    │   ├── java/com/electricity/billing/
    │   │   ├── ElectricityBillGeneratorApplication.java
    │   │   ├── model/               BillRequest, BillResponse, SlabLine, TariffSlab
    │   │   ├── service/             BillingService, PdfReceiptService
    │   │   ├── util/                NumberToWords
    │   │   └── web/                 PageController, BillApiController, ApiExceptionHandler
    │   └── resources/
    │       ├── application.properties
    │       ├── fonts/               DejaVu Sans (free license) for the ₹ glyph in PDFs
    │       ├── templates/           index.html, error.html  (Thymeleaf)
    │       └── static/
    │           ├── css/style.css    design system, light/dark themes, print styles
    │           └── js/app.js        dashboard logic (theme, form, receipt, history)
    └── test/java/com/electricity/billing/
        ├── service/BillingServiceTest.java        ← required calculation table
        ├── util/NumberToWordsTest.java
        └── web/BillApiControllerTest.java          ← REST + validation + PDF tests
```

## 5. API contract

### `POST /api/bills/calculate`
Request body (JSON):

```json
{
  "consumerName":  "Pijus Kanti Ghorai",
  "consumerNumber": "27600124138",
  "address":       "Berhampore, WB",
  "billingMonth":  "2026-11",
  "units":         250
}
```

`billNumber` / `generatedAt` are optional extra fields used when re-printing a
stored bill so the PDF carries the same receipt number as the on-screen receipt.

Response `200`:

```json
{
  "billNumber":   "EBG-20261127-0042",
  "consumerName": "Pijus Kanti Ghorai",
  "consumerNumber": "27600124138",
  "address":      "Berhampore, WB",
  "billingMonth": "2026-11",
  "units":        250,
  "slabs": [
    { "description": "First 100 units",            "units": 100, "rate": 3.0, "amount": 300.0 },
    { "description": "Next 100 units (above 100)", "units": 100, "rate": 5.0, "amount": 500.0 },
    { "description": "Above 200 units",            "units": 50,  "rate": 7.0, "amount": 350.0 }
  ],
  "energyCharge": 1150.0,
  "fixedCharge":  50.0,
  "totalAmount":  1200.0,
  "totalInWords": "Rupees One Thousand Two Hundred Only",
  "generatedAt":  "2026-11-27T09:41:02.123+00:00"
}
```

Response `400` (invalid input):

```json
{
  "timestamp":  "...",
  "status":     400,
  "error":      "Bad Request",
  "message":    "Please correct the highlighted fields.",
  "fieldErrors": { "units": "Units cannot be negative" }
}
```

A decimal `units` (`250.5`) yields
`"Units must be a whole number. Decimal or non-numeric values are not allowed."`
— the web equivalent of the console app's *"Error: units must be a whole number."*

### `POST /api/bills/pdf`
Same request body → `200` with `Content-Type: application/pdf` and a
`Content-Disposition: attachment` filename derived from the bill number.
Invalid input → the same JSON error shape as above (validated before rendering).

## 6. Key design decisions

**Why LocalStorage and no database (per spec).** The initial requirement is a
browser-based history for a single-user academic demo. LocalStorage keeps the
project free of a persistence layer, keeps personal data on the student's machine
(no GDPR-style concern in demos) and makes the demo portable. Server-side history
(H2/Postgres) is deliberately **not** implemented; if approved later, it slots in as
a new repository/service without touching `BillingService` (see roadmap in
[IMPLEMENTATION_PLAN.md](IMPLEMENTATION_PLAN.md)).

**Why the PDF is generated server-side.** The spec forbids the authoritative
calculation living only in JavaScript, and a PDF produced from server-computed
values is a faithful, reproducible artifact (same numbers, same receipt number).
OpenPDF embeds a bundled DejaVu Sans font so the ₹ glyph renders identically on
any machine.

**Why custom CSS instead of Bootstrap.** Allowed by the spec ("Bootstrap 5 or
custom CSS"). Custom CSS removes the only runtime CDN dependency, so the app works
offline during a college demo, and gives clean light/dark theming through CSS
variables. The component vocabulary (cards, tables, buttons, toasts) mirrors what
Bootstrap would provide.

**Why records for models.** Java 17 records make the request/response DTOs
immutable and eliminate getter boilerplate, keeping the "no logic in models" rule
visible at a glance.

**Error handling strategy.** One `@RestControllerAdvice` converts bean-validation
failures (`400` + per-field messages) and malformed JSON (`400` + human-readable
message) into a single JSON error shape; anything unexpected becomes a generic
`500` without leaking stack traces. The client maps `fieldErrors` onto the form
and shows a toast.

## 7. Security notes (academic scope)

- Backend validation on every endpoint; negative, decimal, textual and oversized
  unit input rejected with clear messages.
- Output encoding: the dashboard inserts all server/user data via
  `textContent` (no `innerHTML` with user data) — XSS-safe by construction;
  Thymeleaf escapes interpolated values by default.
- No secrets in the repository; configuration is defaults in
  `application.properties`, overridable via documented environment variables.
- Known limitation (accepted, documented): the JSON API is unauthenticated and
  bound to localhost by default — acceptable for a single-user academic demo, and
  listed in the roadmap.
