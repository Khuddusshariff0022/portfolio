# Hayaath Palace POS

Billing system for Hayaath Palace. It has three parts:

- **Server and counter app.** It runs on the cash-counter computer. The cashier sees every table, prints bills and takes payment.
- **Captain app.** Waiters open it on their phones or tablets over the restaurant Wi-Fi. They take orders at the table and send them to the kitchen.
- **Kitchen screen.** It shows every order ticket (KOT) that hasn't been served yet, and can be split by station.

Built with **Spring Boot 3 (Java 21)** and **React 18 (TypeScript, Vite)**. Every screen updates live over a WebSocket.

| Counter: tables | Counter: one table | Captain (phone) |
|---|---|---|
| ![](docs/screenshots/counter-tables.png) | ![](docs/screenshots/counter-table.png) | ![](docs/screenshots/captain-menu.png) |

| Payment | Kitchen | Taxes setup | Printed bill |
|---|---|---|---|
| ![](docs/screenshots/counter-pay.png) | ![](docs/screenshots/kitchen.png) | ![](docs/screenshots/setup-taxes.png) | ![](docs/screenshots/bill-slip.png) |

---

## How a table works

1. **Captain** logs in on their phone with a PIN, taps a table, adds dishes and sends them. Each sending is one **KOT** (Kitchen Order Ticket). Every price is its own button: Half / Full, Single / 2 Persons…
2. The KOT appears straight away on the **kitchen screen**. It can also be printed at the counter.
3. The captain can send more KOTs to the same table at any time. The counter's table screen lists **every KOT separately**: number, time, who sent it, dishes and notes. It also adds everything up into the bill.
4. The captain can press **Request bill**. The table then shows a "Bill requested" tag at the counter.
5. **Cashier** opens the table, can give a discount, and presses **Print bill**. The table is then locked against new KOTs.
6. **Payment** can be cash, UPI, card or other, or a split (for example ₹500 UPI and the rest cash). The app works out the change. The table becomes free again.

The cashier can also take orders directly at the counter (for parcel orders, for example). They can cancel dishes with a reason, move a running order to another table, reopen a printed bill, and reprint bills and KOTs.

## Roles and first-start PINs

| Role | Can do | Sample login |
|---|---|---|
| Admin | Everything, including Setup (menu, taxes, tables, staff, restaurant details) | Owner, PIN `1111` |
| Cashier | Billing, payment, cancelling dishes, discounts up to a limit, reports | Cashier, PIN `2222` |
| Captain | Taking orders and requesting the bill. Cannot cancel dishes or print bills | Captain 1 `3333`, Captain 2 `4444` |

**Change these PINs on the first day:** Setup › Staff.

## Taxes and charges

Setup › **Taxes & charges** lets you add as many lines as you need. Each one has:

- **Name and rate**, for example CGST 2.5%, SGST 2.5%, VAT 20%, Service charge 5%, Packing 3%.
- **Type:** a *charge* (service, packing) is added first, then *taxes*.
- **On / off switch.** On first start, CGST 2.5% and SGST 2.5% are **on** and Service charge 5% is **off**. Change these to match your GST registration.
- **Included in price:** for menus whose prices already include tax. The bill then shows the tax without adding it.
- **Also on charges:** charge tax on the service charge too, or not.
- **Applies to:** all dishes, or only some categories (for example, a tax on Beverages only).

Other options are in Setup › Restaurant: round off to the nearest rupee, the bill number prefix and next number, and the most discount a cashier may give. A bill that's already printed keeps its own figures even after the rules change. The bill maths is in one class, `BillCalculator`, which has unit tests.

## Prices from Excel

Setup › Menu › **Update prices from Excel**. Upload the price list (columns: Category, Item Name, Amount). Before anything is saved, you see every price that will change and every new dish. The import understands the spellings and suffixes used in the current sheet (`HALF`, `FULL`, `SINGLE`, `3 MEMBERS`, `MUTION`, `GEE ROAST`…).

---

## Installing at the restaurant

**On the cash-counter computer (Windows):**

1. Install **Java 21** (for example Eclipse Temurin 21).
2. Get the built file `hayaath-pos-1.0.0.jar` (see *Building* below). Put it in `backend\target\` next to `start-counter.bat`.
3. Double-click **`start-counter.bat`**. Leave the window open while the restaurant is open.
4. Open **http://localhost:8080** in Chrome and log in.

**On the captains' phones and tablets:**

1. Connect them to the **same Wi-Fi** as the counter computer.
2. On the counter computer, run `ipconfig` and note its IPv4 address, for example `192.168.1.20`. Give the computer a **fixed IP** in the router so this address doesn't change.
3. On each phone, open **http://192.168.1.20:8080** in Chrome, log in with the captain's PIN, then choose **Add to Home screen**. It then opens like an app.
4. If phones can't connect, allow Java through **Windows Firewall** for private networks (port 8080).

**Kitchen screen:** any tablet or TV browser on the same Wi-Fi, at `http://192.168.1.20:8080/kitchen`.

**Printing:** bills and KOTs are laid out for **80 mm thermal printers**. Set the thermal printer as Chrome's printer on the counter. For printing with no dialog, start Chrome with `--kiosk-printing`.

**Data:** everything is saved in the `data` folder next to the app (H2 database file). **Back up that folder every day.** For a bigger setup, use PostgreSQL: create a database, then start with

```bash
java -jar hayaath-pos-1.0.0.jar --spring.profiles.active=postgres
```

with `DB_URL`, `DB_USER` and `DB_PASSWORD` set.

## Try it on your own computer (macOS / Linux)

```bash
cd hayaath-pos
./run-local.sh
```

The script does everything in one go:
1. It uses Java 21, Node and Maven from your computer if they're there. Anything missing is downloaded once into `hayaath-pos/.tools` and checksum-checked. Nothing is installed system-wide and no admin password is needed.
2. It builds the screens and the server, but only when something changed.
3. It starts the server and opens http://localhost:8080 in your browser.

Press **Ctrl+C** to stop. Options:

| Command | What it does |
|---|---|
| `./run-local.sh --dev` | also starts the React dev server on http://localhost:5173, which reloads the page when you edit the code |
| `./run-local.sh --rebuild` | builds again even if nothing changed |
| `./run-local.sh --reset` | starts with an empty database; the old one is kept as `data-backup-…` |
| `PORT=9090 ./run-local.sh` | uses another port |

The first run downloads about 250 MB and takes a few minutes. After that it starts in about 10 seconds. The server log is in `data/pos.log`.

## Building

`run-local.sh` builds for you. To build by hand you need Java 21, Maven 3.9+ and Node 20+.

```bash
./build.sh
```

On Windows use `build.bat`. The result is `backend/target/hayaath-pos-1.0.0.jar`, which holds the server and the React app together.

To run it while developing:

```bash
cd backend && mvn spring-boot:run
```

```bash
cd frontend && npm install && npm run dev
```

The second command starts the app on http://localhost:5173, and it talks to the server on port 8080.

To run the tests:

```bash
cd backend && mvn test
```

## How it is built

```
backend/  Spring Boot 3, Java 21
  auth/     staff, PIN login, roles (ADMIN / CASHIER / CAPTAIN)
  menu/     categories (with kitchen station), dishes with several prices, Excel import
  table/    tables and sections
  order/    table orders → KOTs → KOT items; cancel, move table, kitchen status
  billing/  tax and charge rules, BillCalculator, bills, split payments, settings
  report/   sales summary by date range
  common/   live events (WebSocket /topic/events), errors
frontend/ React 18 + TypeScript + Vite
  pages/counter  tables, table screen, bills, reports, setup
  pages/captain  phone app
  pages/Kitchen  kitchen screen
```

- Every API call needs the `X-Auth-Token` header from `POST /api/auth/login`.
- A bill stores copies of its dish names, prices and tax lines, so old bills never change.
- To add something new, add a package with an entity, a repository, a service and a controller, then a page in `frontend/src/pages`. Events go through `Events.send(...)`, so every screen refreshes.
- To scale: switch to PostgreSQL. The server keeps nothing except login sessions in memory.

Main endpoints:

| | |
|---|---|
| `POST /api/auth/login` | `{pin}` → token |
| `GET /api/tables` | tables with state, running amount, time open |
| `GET /api/tables/{id}/order` | the running order with all its KOTs |
| `POST /api/tables/{id}/kots` | send a KOT `{items:[{menuItemId, variant, qty, note}], guests, note}` |
| `POST /api/orders/{id}/items/{itemId}/cancel` | cancel a dish (counter only) |
| `POST /api/orders/{id}/move` | move to another table |
| `GET /api/orders/{id}/bill-preview` | totals with a discount, without saving |
| `POST /api/orders/{id}/bill` | print the bill |
| `POST /api/bills/{id}/pay` | `{payments:[{mode, amount}]}` |
| `POST /api/bills/{id}/reopen` | cancel an unpaid bill and reopen the order |
| `GET/POST/PUT /api/taxes` | tax and charge rules |
| `POST /api/menu/import?dryRun=true` | Excel price list |
| `GET /api/reports/summary?from=&to=` | sales report |
| `GET /api/kots/active`, `POST /api/kots/{id}/status` | kitchen screen |

---

## Compared with Petpooja

This is an original app. Nothing was copied or taken apart from Petpooja. The list below is what Petpooja advertises on its own website and on review sites, and where this app stands on each item.

✅ built · 🟡 partly · ⬜ not yet

| Petpooja feature | Here |
|---|---|
| Fast billing, table management, KOT | ✅ |
| Captain app: order at the table, KOT to kitchen | ✅ (works in the phone's browser, can be added to the home screen) |
| Station-wise KOT routing | ✅ each category has a station; kitchen screen filters by station |
| KOT change tracking (who changed what, when) | ✅ each cancel records who, why and when; each KOT records sender and time |
| Split payment, multiple payment modes | ✅ cash / UPI / card / other, split, change |
| Split one bill into several bills | ⬜ |
| Merge tables | 🟡 an order can move to a free table; merging two running orders is not built yet |
| GST billing, tax setup | ✅ any number of taxes and charges, inclusive or not, per category |
| Discounts | ✅ % or ₹, with reason; cashier limit |
| Kitchen display (KDS) | ✅ |
| Captain settles bill from phone (cash / QR) | ⬜ captains can request the bill; settling is at the counter |
| Works offline, syncs later | ⬜ captains need the restaurant Wi-Fi; the counter needs no internet at all |
| Dish add-ons / modifiers | 🟡 free-text note per dish; priced add-ons not yet |
| AI upselling | ⬜ |
| Reports (they list 80–100+) | 🟡 sales, taxes, payments, dishes sold, by date range |
| Inventory: recipe-level stock, low-stock alerts | ⬜ |
| Zomato / Swiggy orders in the same screen | ⬜ (needs their partner APIs) |
| Customer list, loyalty | 🟡 customer name and phone on bills; no loyalty points yet |
| Multi-outlet / central kitchen | ⬜ |
| Payroll / attendance | ⬜ |
| E-bill by SMS / WhatsApp | ⬜ |

Sources: [Petpooja POS](https://www.petpooja.com/poss), [Petpooja Captain app](https://www.petpooja.com/captain-app), [Petpooja blog: captain ordering](https://blog.petpooja.com/industry-business-guides/petpooja-captain-ordering-reduces-order-errors/), [Capterra listing](https://www.capterra.com/p/172163/Petpooja-Restaurant-Management-Platform/), [GetApp listing](https://www.getapp.com/all-software/a/petpooja/).
