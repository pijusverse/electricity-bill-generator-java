# ⚡ Electricity Bill Generator (Web Edition)

A professional web-based electricity billing application — the **Spring Boot port of a
Java console mini project**, with the original progressive-slab billing algorithm
preserved exactly. Built as an academic project for college demonstration.

![Java](https://img.shields.io/badge/Java-17-blue)
![Spring Boot](https://img.shields.io/badge/Spring%20Boot-3.3.5-brightgreen)
![Tests](https://img.shields.io/badge/tests-44%20passing-success)
![Thymeleaf](https://img.shields.io/badge/Thymeleaf-3.1-teal)
![License](https://img.shields.io/badge/use-educational-lightgrey)

---

## ✨ Features

| # | Feature | Where |
| --- | --- | --- |
| 1 | Professional dashboard (summary stats, tariff card, form, receipt) | `/` |
| 2 | Consumer information form (name, number, month, address) | dashboard |
| 3 | Electricity unit input with hints and limits (0–100,000 kWh) | dashboard |
| 4 | Automatic bill calculation (server-side, one click) | `POST /api/bills/calculate` |
| 5 | Progressive slab breakdown table (every slab visible) | receipt card |
| 6 | Detailed electricity bill receipt (bill no., consumer block, slabs, totals, amount in words) | receipt card |
| 7 | **Download bill as PDF** (server-generated with OpenPDF) | `POST /api/bills/pdf` |
| 8 | **Print bill** (print stylesheet shows only the receipt) | receipt card |
| 9 | Bill history with **search, month filter, sort, delete, clear all** | browser LocalStorage |
| 10 | Input validation — client-side **and** backend (negative/decimal/text rejected) | both layers |
| 11 | Responsive interface — desktop, tablet and phone (375 px, no horizontal overflow) | custom CSS |
| 12 | **Light and dark themes**, persisted per browser | theme toggle |
| 13 | Clear success and error notifications (toasts + inline field errors) | dashboard |

## 📸 Screenshots

| Dashboard (light) | Generated receipt |
| --- | --- |
| ![Dashboard light](docs/screenshots/dashboard-light.png) | ![Bill receipt](docs/screenshots/bill-receipt-250units.png) |

| Dashboard (dark) | Mobile (375 px) |
| --- | --- |
| ![Dashboard dark](docs/screenshots/dashboard-dark.png) | ![Mobile view](docs/screenshots/mobile-view-375.png) |

## 🧮 Billing algorithm (preserved 1:1 from the console project)

Progressive slab calculation — each portion of consumption is charged at its own
slab rate, plus a fixed charge:

```
first  100 units : ₹3.00 per unit
next   100 units : ₹5.00 per unit
above  200 units : ₹7.00 per unit
fixed charge     : ₹50.00 (always)
```

Worked example — **250 units**: `100×₹3 + 100×₹5 + 50×₹7 = ₹1,150` energy charge
`+ ₹50` fixed charge `= ₹1,200` total.

Reference values (asserted by automated tests):

| Units | Energy charge | Total | Note |
| ---: | ---: | ---: | --- |
| 0 | 0.00 | **₹50.00** | fixed charge only |
| 100 | 300.00 | **₹350.00** | first slab boundary |
| 101 | 305.00 | **₹355.00** | second slab begins |
| 200 | 800.00 | **₹850.00** | second slab boundary |
| 201 | 807.00 | **₹857.00** | third slab begins |
| 250 | 1,150.00 | **₹1,200.00** | multi-slab case |

Negative units and non-integer input (e.g. `250.5`) are **rejected** with clear
messages — never silently truncated or billed.

## 🛠 Technology stack

| Layer | Technology |
| --- | --- |
| Language | Java 17 |
| Framework | Spring Boot 3.3 (Spring MVC, embedded Tomcat) |
| Server-side templates | Thymeleaf |
| Client | HTML5, CSS3 (custom design system), vanilla JavaScript |
| Validation | Jakarta Bean Validation + Jackson strict integer mode |
| PDF receipts | OpenPDF (server-side, bundled DejaVu fonts for the ₹ glyph) |
| Bill history | Browser LocalStorage (no database by design) |
| Build | Maven |
| Tests | JUnit 5, AssertJ, Spring MockMvc — 44 tests |

## 🚀 Quick start

```bash
# 1. requirements: JDK 17+ and Maven 3.6+
java -version
mvn -version

# 2. run the application
mvn spring-boot:run

# 3. open the dashboard
#    http://localhost:8080
```

That's it — no database, no environment variables, no external services.
Detailed instructions (jar packaging, IDE import, troubleshooting) are in
[INSTALLATION.md](INSTALLATION.md).

## 🕹 Usage

1. Fill the **New Bill** form: consumer name, consumer number, billing month,
   address (optional) and units consumed.
2. Press **Generate Bill** — the server validates the input, computes the bill and
   returns the receipt with the full slab breakdown.
3. Use **Download PDF** for a server-rendered PDF receipt, **Print bill** for a
   paper copy (the print view contains only the receipt), or **Copy JSON** for the
   raw bill data.
4. Every generated bill is saved to the browser's LocalStorage — search it, filter
   by month, sort, open a stored receipt again, re-download its PDF (same bill
   number), or delete entries.

> Note: bill history lives **in your browser only** (per the project
> specification). Clearing site data clears the history.

## 🔌 API

| Endpoint | Method | Description |
| --- | --- | --- |
| `/` | GET | Dashboard (Thymeleaf) |
| `/api/bills/calculate` | POST | Validate input + compute bill → JSON |
| `/api/bills/pdf` | POST | Validate + compute + render → `application/pdf` |

Example request:

```bash
curl -X POST http://localhost:8080/api/bills/calculate \
     -H "Content-Type: application/json" \
     -d '{"consumerName":"Pijus Kanti Ghorai","consumerNumber":"27600124138",
          "address":"Berhampore, WB","billingMonth":"2026-11","units":250}'
```

The browser never supplies bill amounts — both endpoints **recompute everything
server-side** from the validated request, so the authoritative calculation always
runs in `BillingService` (see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md)).

## ✅ Testing

```bash
mvn test
```

44 automated tests cover:

- the required calculation table and slab boundaries (0 / 100 / 101 / 200 / 201 / 250 + extras),
- backend rejection of negative, decimal, textual and oversized unit input,
- receipt metadata (bill number format, month default, amount in words),
- the PDF endpoint (content type, `%PDF` signature, non-empty document),
- dashboard rendering.

The full matrix, including the manual browser checks executed against this
build, is documented in [docs/TEST_CASES.md](docs/TEST_CASES.md).

## 📁 Project structure

```
electricity-bill-generator/
├── pom.xml                     Maven build (Java 17, Spring Boot 3.3)
├── README.md / INSTALLATION.md / PROJECT_STATUS.md
├── docs/                       architecture, plan, UI design, test cases, screenshots
└── src/
    ├── main/java/com/electricity/billing/
    │   ├── model/              BillRequest, BillResponse, SlabLine, TariffSlab (records)
    │   ├── service/            BillingService (the algorithm), PdfReceiptService
    │   ├── util/               NumberToWords (Indian numbering)
    │   └── web/                PageController, BillApiController, ApiExceptionHandler
    ├── main/resources/
    │   ├── templates/          index.html, error.html (Thymeleaf)
    │   ├── static/             css/style.css, js/app.js
    │   ├── fonts/              DejaVu Sans (₹ glyph for PDFs)
    │   └── application.properties
    └── test/java/              BillingServiceTest, NumberToWordsTest, BillApiControllerTest
```

## ⚙️ Configuration

Runs with sensible defaults on port 8080. Optional overrides use standard Spring
Boot environment-variable mapping (see [.env.example](.env.example)):

| Variable | Default | Purpose |
| --- | --- | --- |
| `SERVER_PORT` | `8080` | HTTP port |

No secrets are used or required.

## 🗺 Roadmap

Documented in [docs/IMPLEMENTATION_PLAN.md](docs/IMPLEMENTATION_PLAN.md):
server-side history (needs design approval), configurable tariff table, CSV
export, i18n, authentication.

## 👥 Credits

Original **Java console mini project** and its report by the CSE project team:
Sk Md Nur Alam, Pijus Kanti Ghorai, Muhammad Imran Khan, Buddhadeb Ghorai and
Dipraj Singha. This web edition ports the console project's billing logic 1:1
and implements the console report's stated future scope (GUI, PDF receipts,
history, automated tests).

## ⚠️ Disclaimer

Educational demonstration only. The tariff values are **illustrative** — they are
not an official utility tariff — and generated bills are **not** valid utility
invoices. Bundled DejaVu fonts are redistributed under their free license
(see [docs/ARCHITECTURE.md](docs/ARCHITECTURE.md), §PDF).
