# Test Cases — Electricity Bill Generator

> Automated tests live in `src/test/java/...` and run with `mvn test`
> (44 tests). Manual UI checks below were executed against the running app in a
> real browser at desktop (1440×900) and mobile (375×812) viewports.

## 1. Required calculation table (authoritative)

Source: web specification + original report §12. Automated in
`BillingServiceTest` (`requiredCalculationTable`, `energyChargeBreakdown`,
`slabBreakdownFor250Units`) — **all green**.

| Units | Expected energy | Expected total | Result | Purpose |
| ---: | ---: | ---: | --- | --- |
| 0 | 0.00 | **₹50.00** | ✅ Pass | minimum valid value (fixed charge only) |
| 100 | 300.00 | **₹350.00** | ✅ Pass | first slab boundary |
| 101 | 305.00 | **₹355.00** | ✅ Pass | second slab begins |
| 200 | 800.00 | **₹850.00** | ✅ Pass | second slab boundary |
| 201 | 807.00 | **₹857.00** | ✅ Pass | third slab begins |
| 250 | 1,150.00 | **₹1,200.00** | ✅ Pass | multi-slab case (worked example) |
| 1 | 3.00 | ₹53.00 | ✅ Pass | smallest non-zero |
| 150 | 550.00 | ₹600.00 | ✅ Pass | mid first+second slab |
| 300 | 1,500.00 | ₹1,550.00 | ✅ Pass | deep third slab |
| 100000 | 699,400.00 | ₹699,450.00 | ✅ Pass | upper cap |

## 2. Input rejection (backend)

Automated in `BillingServiceTest` (service guard) and `BillApiControllerTest`
(HTTP status + JSON error body).

| Input | Expected | Result | Error message |
| --- | --- | --- | --- |
| units = −5 | HTTP 400, no bill | ✅ Pass | "Units cannot be negative" |
| units = 250.5 (decimal) | HTTP 400, no bill | ✅ Pass | "Units must be a whole number. Decimal or non-numeric values are not allowed." |
| units = "abc" (text) | HTTP 400 | ✅ Pass | units must be a whole number |
| units missing | HTTP 400 | ✅ Pass | "Units consumed is required" |
| units = 100001 | HTTP 400 | ✅ Pass | "Units cannot exceed 100000" |
| consumerName = "" | HTTP 400 | ✅ Pass | "Consumer name is required" |
| consumerNumber invalid | HTTP 400 | ✅ Pass | "Consumer number must be 3-20 characters…" |
| PDF endpoint with units = −1 | HTTP 400, no PDF | ✅ Pass | — |

The decimal case matters most: Spring's Jackson config
(`accept-float-as-int=false`) ensures 250.5 is **rejected, never silently
truncated** — the web equivalent of the console app's
`"Error: units must be a whole number."`

## 3. Number-to-words (receipt companion)

`NumberToWordsTest` — 0, 50, 350, 355, 850, 857, 1150, 1200, 700150, 699450,
12345678 → Indian numbering (e.g. 250 units → "Rupees One Thousand Two Hundred
Only"). ✅ 12 tests green.

## 4. REST API & page tests (`BillApiControllerTest`, MockMvc)

| Case | Expected | Result |
| --- | --- | --- |
| POST /api/bills/calculate, 250 units | 200; 3 slab rows (300/500/350); energy 1150; fixed 50; total 1200; words | ✅ Pass |
| POST /api/bills/pdf, 250 units | 200; `application/pdf`; body starts `%PDF`; > 1 KB | ✅ Pass |
| GET / (dashboard) | 200; contains "Electricity Bill Generator" and "Tariff at a glance" | ✅ Pass |
| Every error case above | 400 + `fieldErrors` map | ✅ Pass |

## 5. Manual UI checks (headless browser, both themes)

| # | Check | Result |
| --- | --- | --- |
| M1 | Dashboard renders: stats, form, tariff card, empty receipt/history states | ✅ Pass |
| M2 | 250-unit bill → receipt with slab table and **total ₹1,200.00** | ✅ Pass |
| M3 | Success toast appears; bill row added to history; stats update | ✅ Pass |
| M4 | Reload page → history, stats and last receipt persist (LocalStorage) | ✅ Pass |
| M5 | Search by name/number/bill no filters rows; month filter works; all four sort orders correct | ✅ Pass |
| M6 | View action restores a stored receipt; PDF action downloads a file with the same bill number | ✅ Pass |
| M7 | Delete row removes one entry; Clear-all shows confirm modal and empties history | ✅ Pass |
| M8 | Negative units (`-50`) → inline field error + error toast; decimal `250.5` → same | ✅ Pass |
| M9 | Empty/short name → inline error, no request sent | ✅ Pass |
| M10 | Theme toggle switches light↔dark and persists across reload | ✅ Pass |
| M11 | 375 px viewport: no horizontal page scroll; form/table usable (table scrolls inside its card) | ✅ Pass |
| M12 | Print preview shows only the receipt (form/history/nav hidden) | ✅ Pass |
| M13 | Downloaded PDF opens; receipt content matches on-screen bill (same bill no., slabs, ₹1,200) | ✅ Pass |

## 6. Known limitations (accepted for academic scope)

- History is per-browser (LocalStorage) by design — clearing site data clears it.
- The API has no authentication; it is a local demo service.
- Tariff rates are compile-time constants (illustrative), not runtime-configurable.
