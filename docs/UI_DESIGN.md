# UI Design Plan — Electricity Bill Generator

> Status: **Implemented** — this was the design plan the dashboard was built from;
> it now doubles as the UI reference. Screenshots: [screenshots/](screenshots/).

## 1. Design goals

The UI must look like a **real electricity-billing application**, not a generic
HTML form, and be presentable in a college demonstration:

1. Professional dashboard layout (summary first, action second, records third).
2. A receipt that visually reads like a utility bill (company header, meta grid,
   slab table, bold total, amount in words).
3. Calm, trustworthy palette; generous spacing; restrained typography.
4. Fully responsive (desktop → tablet → phone) with zero horizontal overflow.
5. Light **and** dark themes, persisted per browser.
6. Clear success and error feedback (toasts + inline field errors).

## 2. Layout

```
┌─────────────────────────── top bar (sticky) ───────────────────────────┐
│ ⚡ Electricity Bill Generator        New Bill · History · Tariff · ☀/☾ │
│    Metro Power Supply Co. Ltd.                                         │
├────────────────────────────────────────────────────────────────────────┤
│ hero: "Generate & manage electricity bills"   [Academic-project badge] │
│                                                                        │
│ ┌ stats ┐ ┌ stats ┐ ┌ stats ┐ ┌ stats ┐   bills · units · amount · avg │
│                                                                        │
│ ┌── New Bill (form) ──────┐  ┌── Bill Receipt ─────────────────────┐   │
│ │ name*       number*     │  │  METRO POWER SUPPLY CO. LTD.        │   │
│ │ month*      units*      │  │  bill no · date · month · consumer  │   │
│ │ address (optional)      │  │  consumer block                     │   │
│ │ [Generate Bill][Reset]  │  │  slab table → energy → fixed → TOTAL│   │
│ │ tariff reminder         │  │  amount in words                    │   │
│ └─────────────────────────┘  │  [Download PDF] [Print] [Copy JSON] │   │
│                              └─────────────────────────────────────┘   │
│ ┌── Tariff at a glance (server-rendered) + worked example ───────────┐ │
│ ┌── Bill History: search · month filter · sort · clear all ─────────┐ │
│ │ table rows: bill no · generated · consumer · month · units · total│ │
│ │ row actions: view · PDF · delete                                  │ │
└────────────────────────────────────────────────────────────────────────┘
footer: academic note + original team credit
```

Responsive behavior:

| Breakpoint | Change |
| --- | --- |
| ≤ 980 px | form/receipt grid collapses to one column; stats 4→2 columns |
| ≤ 640 px | form fields single column; stats single column; receipt meta 2×2; tables scroll horizontally inside their container |
| ≥ 1440 px | content capped at 1180 px, centered |

## 3. Design tokens

**Type** — system font stack (no webfont download; works offline):
`-apple-system / Segoe UI / Roboto / Noto Sans…`. Scale: hero
`clamp(1.55rem→2.15rem)`, card titles 1.14rem, body 15.5 px, small 0.76–0.88rem.
Tabular numerals (`font-variant-numeric: tabular-nums`) for every money/unit cell.

**Color (light)** — background `#eef1f7` with soft radial washes, cards `#ffffff`,
text `#16212f`, muted `#5c6b7c`, primary `#1e56c8` (indigo-blue), success `#0c7a43`,
danger `#b42318`. Receipt paper stays white in both themes; its accents are a deep
utility green `#10372a` — the one place the app intentionally looks like "paper".

**Color (dark)** — background `#0b1220`, cards `#121d33`, text `#e7edf6`,
primary `#6b96ff`; shadows deepened; receipt remains white (like a printed sheet).

**Shape & depth** — 14 px card radius, 9 px controls, layered soft shadows,
4 px colored accent bar on stat cards.

**Spacing** — 8 px rhythm: card padding ~20 px, grid gaps 14–16 px, form gaps
12 px; sticky top bar with backdrop blur.

## 4. Components

- **Stat cards** — label / big value / footnote; values recomputed from history.
- **Billing form** — two-column grid on desktop; required marks; inline
  `.field-error` under each field; unit hint ("Whole numbers only, 0–100,000 kWh");
  primary button with loading spinner state.
- **Receipt** — empty state (dashed illustration card) → full receipt; actions
  row: Download PDF (with spinner), Print, Copy JSON.
- **Tariff card** — server-rendered table (Thymeleaf) of the three progressive
  slabs + fixed-charge row + worked example (250 units → ₹1,200).
- **History table** — toolbar (search, month filter, sort) + table with
  bill-number (monospace), generated timestamp, consumer name + number, month,
  units, total, and three icon actions (view / PDF / delete).
- **Toasts** — bottom-right, colored left border by severity, auto-dismiss ~4.6 s,
  manual close, `role=alert` for errors.
- **Confirm modal** — for destructive actions (delete one bill, clear all),
  Escape/overlay click to cancel.
- **Error page** — simple centered card with status + path + "Back to dashboard".

## 5. Interaction & feedback rules

1. Every server action gives feedback within ~200 ms (spinner) and ends in a toast
   (success) or inline errors + toast (failure).
2. Field errors clear as soon as the user edits the field again.
3. The receipt is always rendered from server JSON — the page never invents money
   values; a stale receipt is re-fetched on view.
4. History actions never block the table: delete/clear re-render locally.
5. Print uses a dedicated `@media print` layer: everything except the receipt
   disappears, backgrounds go white, and the receipt fills the page — so
   "Print bill" produces a clean paper bill from any theme.

## 6. Accessibility

- Semantic landmarks (`header/nav/main/section/footer`), one `h1`.
- Labels tied to inputs (`for`/`id`), `aria-label`s on icon-only buttons,
  `aria-live` toast region, `role=alert` on errors.
- Visible `:focus-visible` rings; `prefers-reduced-motion` disables animations.
- Color contrast ≥ 4.5:1 for body text in both themes.

## 7. File mapping

| Plan item | Implementation |
| --- | --- |
| Dashboard shell | `src/main/resources/templates/index.html` |
| Design tokens & components | `src/main/resources/static/css/style.css` |
| Dashboard behavior | `src/main/resources/static/js/app.js` |
| Receipt design (PDF twin) | `service/PdfReceiptService.java` |
