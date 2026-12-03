# FoodSaver UM — leftover food on campus, cheap or free

WIX1002 group assignment and FOP Hackathon entry.
**Track:** Environment & Sustainability · **SDGs:** 12 (Responsible Consumption), 2 (Zero Hunger)

Cafeterias at UM throw away unsold food every night, student events end with trays of food nobody finishes, and many students skip meals to save money. FoodSaver UM puts all of it on one board:

- **Cafeteria stalls** share their leftovers at a discount that **grows automatically as closing time approaches**.
- **Students and clubs** with food left over from an event take a photo and share it, **often for free**.
- **Anyone** reserves portions and collects them with a pickup code.

**Nobody logs in.** Students and stalls all see the same app; only the campus office signs in. An AI helper suggests discounts, finds the best meal for a budget and writes the campus waste report.

**Try the demo:** https://skylightlim.github.io/foodsaver-um/ runs the GUI in demo mode: the same rules in JavaScript, with sample data kept in your own browser (so food you share there is only visible to you). The real app runs on Java; see *Run it*.

FoodSaver also helps stalls **cook less in the first place**. Its campus calendar knows the public holidays, UM semester breaks and exams, and events near each stall. From that and each stall's own leftovers, Java works out how many portions of each dish to cook on a given day, and the AI explains the plan.

## How it addresses the SDGs
- **SDG 12.3, halve food waste at retail level:** every rescued portion is tracked in kg and kg of CO2 avoided, and the waste report shows which stalls waste the most. The prep planner prevents waste before it happens: fewer portions on holidays and semester breaks, more when an event is nearby.
- **SDG 2 Zero Hunger:** students on a tight budget get full meals for 20–60% less, and event leftovers for free.

## Run it

FoodSaver UM has two parts:
- **The Java backend** in `src/foodsaver`. It holds every rule, the arrays and the `.txt` files.
- **A web GUI** in `web/`, already built, which the Java program serves.

Run Java and the GUI opens in your browser. You only need a JDK (8 or newer). Node is not needed unless you change the GUI.

### Windows
1. Install a JDK if you don't have one, for example [Temurin 21](https://adoptium.net). In the installer, turn on "Add to PATH".
2. Extract the zip (right-click → *Extract All…*). Don't run it from inside the zip.
3. Double-click **`run.bat`**. It compiles the Java code and opens the GUI in your browser. Close the black window to stop it.

Double-click **`run-with-fresh-data.bat`** instead to start with fresh sample data. Sample food closes a few hours after it is created, so use it on any later day to get food on sale again.

### macOS / Linux
```bash
./run.sh            # or: ./run.sh --reset  for fresh sample data
```

### Command line
```bash
javac -encoding UTF-8 -d out src/foodsaver/*.java
java -cp out foodsaver.Main
```
Run both commands from the project folder (the one that holds `src/` and `web/`). Java prints the address and opens `http://localhost:8080`.

| Option | What it does |
|---|---|
| `--port 9000` | Use another port. Java also tries the next free port if 8080 is taken. |
| `--lan` | Let phones and laptops on the same Wi-Fi open the GUI at this computer's IP address. |
| `--no-browser` | Don't open the browser. |
| `--console` | Run the original text menu instead of the GUI. |
| `--reset` | Delete `data/` and start with fresh sample data (food on sale now). The admin's *Files* page has the same button. |
| `--reset-only` | Write fresh sample data to `data/` and stop. `make-zip.sh` uses it. |

### NetBeans
1. *File → New Project → Java with Ant → Java Application*, name it `FoodSaver` and untick "Create Main Class".
2. Copy the `src/foodsaver` folder into the project's `src` folder.
3. Copy the `web` folder, `config.example.txt` and `.gitignore` into the project folder (the folder that contains `src`).
4. Right-click the project → *Properties → Run* → Main Class `foodsaver.Main`. To pass an option, put it in *Arguments*.
5. Run. On first run, sample data is created in `data/`.

### Logins and sample data
The GUI has **no student or stall login**. Open it and you can browse, reserve, share food and plan a stall's cooking straight away. The first time, your browser makes up a random key and keeps it; Java saves that key with the food you share and the pickups you reserve (see *No login: how Java knows whose food it is*).

Only the **campus office** signs in: **A001 / PIN 9999**, from the *Campus office sign-in* link at the bottom of every page.

The text menu (`--console`) still has PIN logins for every role:
| Role | ID | PIN |
|---|---|---|
| Admin | A001 | 9999 |
| Stalls | V001 / V002 / V003 / V004 / V005 | 1111 / 2222 / 3333 / 4444 / 5555 |
| Students | S001 / S002 / S003 | 1234 / 2345 / 3456 |

The sample data is made up but local: five stalls in the residential colleges (Nasi Campur Mak Cik Ros at KK12, Ali Shawarma & Western at KK8, Nasi Kukus Kak Yati at KK5, Lim's Chicken Rice at KK10, Siti Kuih & Bakery at KK3), nine stall dishes on sale, and three free listings from club events (spaghetti from the KK4 Cooking Club, pizza slices left from a KK11 welcome night, curry puffs from a KK2 programme). Every listing has a photo. The photos are stand-ins from Wikimedia Commons; their authors and licences are in `web/food/CREDITS.txt` and on the About page.

Times are relative to the first run, so there is food on the board, a few days of recent history, and four weeks of older leftovers that the prep planner learns from. Three pickups are waiting: **R013** (at V001), **R014** (S003 at V004) and **R015** (free food). S003 already has 2 no-shows: in the console, log in as V004 and mark R014 as a no-show, and S003 is blocked until the office unblocks them on *Students*.

The sample calendar has the real UM 2026/2027 semester dates and the 2027 public holidays in Kuala Lumpur, plus two made-up events marked "Sample:" (a KK8 Food Karnival and inter-college futsal finals at KK12) two and three days after the first run.
To reset to the sample data: `run-with-fresh-data.bat`, `--reset`, the office's *Reset to sample data* button, or delete the `data/` folder.

## The GUI
Everyone sees the same five tabs:

| Page | What it does |
|---|---|
| **Food** | Everything on the board: a *Free* shelf first, then stall food, cheapest first. Search, price chips (Free, under RM3, under RM5) and place chips (KK2 to KK12). Tap a card for its photo, price line, where to collect it and **Reserve**. |
| **Share** | Take or pick a photo, then the food's name, cooked or packaged, portions, **free or a price**, when pickup closes, who is sharing (a student or club and where, or one of the stalls) and a note. A preview shows the card as it will look on the board. |
| **Mine** | Your pickup codes (cancel, earlier pickups, no-show count). The food you shared, with who is coming: tap **Collected** or **No-show**, change portions, set a deeper discount or ask the AI, remove it. What you have rescued. |
| **Meal plan** | The AI picks a meal for your budget from what is on the board, free food included. |
| **Stalls** | Plan ahead for any stall: the week's expected crowd, what is on that day, how many portions of each dish to cook, AI advice and the stall's usual dishes. *Share leftovers* opens Share with that stall picked. |

**About** explains how the page talks to Java, shows each custom exception, and lists the photo credits.

The **campus office** (A001) has its own tabs: **Overview** (rescued vs wasted per stall), **Report** (AI waste report saved to `reports/`), **Stalls** (add a stall), **Students** (unblock, clear no-shows), **Calendar** (holidays, semester dates and campus events, and which stalls each one affects) and **Files** (the `.txt` files Java wrote, as they are on disk, and *Reset to sample data*).

Food a stall sells is drawn as a line. Its stops are the price drops, its end is closing time, and a green dot shows where the price is now. Free food has no line: it stays free.

The look follows Apple's apps: the system font, grey grouped pages with white cards, translucent top and tab bars, a photo on every card, and a sheet that slides up for details (drag it down to close). It follows the phone's light or dark mode. See `DESIGN.md`.

### No login: how Java knows whose food it is
- The first time the GUI opens, the browser makes a random 32-character key and keeps it in `localStorage`. Every request sends it in an `X-Device` header. `ApiHandler` only accepts keys of 16 to 64 letters, digits, `-` and `_`.
- **Sharing** saves that key as the listing's owner (`ownerKey` in `items.txt`). Changing the food, or confirming its pickups, checks the key in `FoodBoard` and throws `AccessDeniedException` if it is another browser's food.
- **Reserving** the first time creates a `Student` for that key with the name you type (`FoodSaverApp.reserveForDevice`). Its PIN is `-`, so it can never log in to the console. The rules stay the same for each browser: 3 pending pickups at most, and 3 no-shows block it.
- Listings a stall adds in the console belong to that stall's ID instead, so only the logged-in stall can change them there.
- **Trade-offs, to say in the video if asked:** anyone can share *as* a stall, because nothing proves who they are, and clearing the browser's data loses *Mine* (the food and codes are still in Java, but that browser can no longer reach them). That is fine for a campus prototype. A real launch would check stalls, for example with a UM staff email.

### Photos
- The browser shrinks the photo (longest side 1280 px, JPEG) and sends its bytes to `POST /api/photos`.
- `PhotoStore` checks the first bytes to make sure it really is a JPEG, PNG or WebP (at most 3 MB), saves it as `data/photos/P0001.jpg` and returns its path. The share then sends that path with the food.
- `WebServer` serves saved photos at `/photos/`. A path that tries to leave `data/photos/` gets a 404.
- A listing with no photo shows a plain placeholder with a bowl or package icon.

### How the GUI connects to Java
The PDF allows any GUI tool as long as all the logic runs in Java. Here is how a click reaches Java:

1. `Main` starts `WebServer`, which uses the JDK's own `com.sun.net.httpserver.HttpServer` (no libraries).
2. `WebServer` sends the files in `web/` to the browser, and passes every address that starts with `/api/` to `ApiHandler`.
3. The GUI (JavaScript in the browser) sends a request, for example `POST /api/reserve` with `itemId=F001&portions=2&name=Aina`, plus the browser's key in the `X-Device` header.
4. `ApiHandler` reads it with `Params`, checks the key, and calls the same methods the text menu uses (`Student.reserve`, `FoodBoard`, `DataStore`, `FileManager.saveAll`, ...). Office pages find the signed-in admin through `SessionStore`.
5. Java writes the answer as JSON with `JsonWriter` (by hand, no JSON library), and the GUI draws it.
6. When a method throws one of our exceptions, `ApiHandler` catches it and sends its class name and message with an HTTP error code. The GUI shows it in a red box that names the exception.

The GUI never calculates a price, stock or rule itself. Refresh the page or restart Java and everything comes back from the `.txt` files.

### API routes
All `POST` routes take form fields (`application/x-www-form-urlencoded`), except `POST /api/photos`, which takes the photo's bytes. Every request carries the browser's key in `X-Device`; after the office signs in, the GUI also sends its session token in `X-Session`.

| Route | Who |
|---|---|
| `GET /api/status`, `GET /api/items?q=&max=&place=` (`max=0` is free food only), `GET /api/places`, `GET /api/impact`, `POST /api/ai-meal` | Anyone |
| `POST /api/photos`, `POST /api/share`, `GET /api/mine`, `POST /api/reserve`, `POST /api/cancel` | Anyone, as this browser |
| `POST /api/shared/quantity`, `/remove`, `/pickup`, `/no-show`, `/ai-discount`, `/apply-discount` | The browser that shared the food |
| `GET /api/stalls`, `GET /api/stalls/plan?stall=&date=`, `POST /api/stalls/plan-ai`, `GET /api/stalls/heads-up`, `POST /api/stalls/dishes`, `/dishes/update`, `/dishes/remove` | Anyone (pick a stall) |
| `POST /api/login`, `POST /api/logout`, `GET /api/me` | Campus office sign-in |
| `GET`/`POST /api/admin/vendors`, `GET /api/admin/items`, `GET /api/admin/students`, `POST /api/admin/unblock`, `GET /api/admin/impact?days=`, `POST /api/admin/report`, `GET /api/admin/files`, `GET`/`POST /api/admin/calendar`, `POST /api/admin/calendar/remove`, `POST /api/admin/reset` | Campus office |

| Exception | HTTP code |
|---|---|
| `InvalidInputException` | 400 |
| `AccessDeniedException` | 401 (office page, not signed in) or 403 (someone else's food, or a student or stall trying to sign in) |
| `NotFoundException` | 404 |
| `InsufficientStockException` | 409 |
| `AIServiceException` | caught inside Java. The answer comes back with the offline fallback and the reason. |

### Showing every exception in the video
| Exception | How to trigger it in the GUI |
|---|---|
| `InvalidInputException` | On **Share**, choose *Sell it* and type a price of `0.20` (prices are free, or RM0.50 to RM100). Or, on the office's *Calendar*, add an event whose last day is before its first day. |
| `InsufficientStockException` | Open the same food in two browsers. Reserve all the portions left in one, then reserve in the other without refreshing. |
| `NotFoundException` | As the office, unblock student `S999` on *Students*. |
| `AccessDeniedException` | On *Campus office sign-in*, type a stall's ID and PIN, such as `V001` / `1111`: students and stalls don't sign in any more. Or sign in as the office, restart Java and open an office page: sign-ins live only in memory. |
| `AIServiceException` | Remove or rename `config.txt` and use Meal plan, Ask the AI or Report. The answer says "Offline fallback" and why. |

Then open **Files** as the office to show the `.txt` files Java wrote. Restart Java to show that everything loads again, photos included.

### Suggested 3-minute demo
Use two browsers (or a laptop and a phone with `--lan`), so one person shares and the other reserves.
1. **Food:** free food from club events first, then stall food already discounted. Tap *Free*, then *KK8*.
2. **Share (browser 1):** take a photo of some food, call it "Nasi Lemak (event)", Free, 2 h, shared by "FSKTM Society" at KK11 Main Hall. It is on the board at once.
3. **Reserve (browser 2):** open it, type a name, reserve 2 portions and get a pickup code. Then *Meal plan* for RM8: the AI picks free food too.
4. **Mine (browser 1):** the code is under the food you shared. Tap *Collected*. Share something as a stall with a price, then *Ask the AI* for a discount and apply it.
5. **Stalls:** pick Nasi Campur Mak Cik Ros (KK12). The Mid-Semester break means cooking about half, and the futsal finals at KK12 add some back. Pick Christmas Day in *Another day*.
6. **Campus office:** try `V001` / `1111` first to show `AccessDeniedException`, then sign in as A001. Overview, a 7-day Report saved to `reports/`, and on **Calendar** add an event at KK8: only Ali Shawarma & Western (KK8 Cafeteria) is affected. Then **Files**: `items.txt` now holds who shared each food, where, its photo and its owner key.
7. Restart Java: the data is still there. Remove `config.txt` and repeat one AI feature to show the fallback.

### Put it on GitHub Pages
GitHub Pages cannot run Java, so the Pages copy runs in **demo mode**: the same rules written in JavaScript, with the data kept in your browser. A strip at the top says so, and About has a button to reset the demo data. Use the Java version for the hackathon video.

1. Push the repository to GitHub.
2. *Settings → Pages → Source: GitHub Actions*.
3. Every push to `main` runs `.github/workflows/pages.yml`, which builds the GUI and publishes it.

To use the Pages GUI with Java running on your own computer, open `https://<user>.github.io/<repo>/?api=http://localhost:8080`. `?demo=1` forces demo mode.

### Changing the GUI (needs Node 20.19+ or 22.12+)
The GUI source is React in `frontend/`. `web/` is its build output, committed so the project runs with only a JDK.
```bash
cd frontend
npm ci
npm run dev      # http://localhost:5173, passes /api to Java on 8080 (start Java first)
npm run build    # writes ../web; commit it
```
The design rules are in `DESIGN.md`.

## AI setup
1. Copy `config.example.txt` to `config.txt`.
2. Fill in `API_KEY`, `API_URL` and `MODEL` from your provider (e.g. ILMUCode). Any OpenAI-compatible `/v1/chat/completions` endpoint works.
3. `config.txt` is in `.gitignore`, so **never** force-add it.

Without a key or internet, `AIHelper` throws `AIServiceException`. Every feature catches it, prints a clear message and uses an offline fallback.

| AI feature | Who | Offline fallback |
|---|---|---|
| Best meal for my budget | Anyone | Greedy loop: cheapest items that fit the budget |
| Suggest a discount (replies `DISCOUNT: n` / `REASON: ...`, parsed by hand) | Whoever shared the food | Time-based rule, +10% if lots left and under 2 h |
| Waste report | Admin | Template report from the same numbers |
| Prep advice: how much to cook on a day, and why | Any stall | Java writes the advice from the same numbers (`PrepPlan.toAdviceText`) |

Every AI reply shown to a user, and every fallback, is appended to `ai_log.txt`.

## Business rules
- **Sharing:** anyone can share food, for free (RM0) or for RM0.50 to RM100 a portion. It needs a name (60 characters at most), who is sharing and where to collect it (40 at most), and an optional note (140 at most). Cooked food closes 0.5 to 12 hours after it is shared; packaged food needs a best-before date that has not passed.
- **Places** match whole words, so a search for KK1 does not find KK12.
- **Automatic discount**, overridden in each subclass (free food stays free):
  - `CookedMeal`: ≥ 4 h left 20%, ≥ 2 h 35%, ≥ 1 h 50%, otherwise 60%.
  - `PackagedFood`: ≥ 7 days 10%, ≥ 3 days 20%, ≥ 1 day 35%, best-before today 50%.
  - Whoever shared the food can accept a deeper discount or the AI's advice, capped at 80%. The price never goes back up.
- Price is locked when reserved. Each person (each browser in the GUI) has at most 3 pending reservations and 5 portions each. You can't reserve your own food.
- Cancelling returns the portions to stock. **3 no-shows block a student** until an admin unblocks them.
- `InsufficientStockException` is thrown when a student asks for more portions than are left.
- A listing that was never reserved is deleted from the array. One with history is marked `REMOVED`, so reports stay correct. Listings with pending pickups can't be removed.
- **Impact:** kg saved = portions × weight per portion. CO2 avoided = kg × the food type's carbon factor (cooked 2.5, packaged 1.5). Wasted = portions left on expired listings plus no-show portions.
- **Prep planner:** portions to cook = (usual portions − usually left over) × the crowd that day, rounded, never below 0.
  - *Usually left over* is the average of unsold portions plus no-shows on the days that dish (same name) was listed in the last 28 days.
  - *The crowd* comes from the calendar entries that cover that day and apply to the stall. Several entries multiply: a −50% break and a +20% event give 0.5 × 1.2 = 0.6, so −40%.
  - Public holidays and semester periods affect every stall. A campus event affects stalls whose location contains its place as a whole word (e.g. "KK8" → "KK8 Cafeteria", but "KK1" does not match "KK12"), or every stall if its place is "Whole campus" (polymorphism: `appliesTo`).
  - A stall can plan from today up to 31 days ahead. Crowd effects are estimates between −90% and +200% that the admin sets; each type has a default (holiday −40%, semester period −50%, event +25%).

## Files
| File | Format |
|---|---|
| `data/users.txt` | `ROLE\|id\|name\|pin\|field1\|field2`. STUDENT: `noShows\|deviceKey` (`-` for console students; a student made by the GUI has PIN `-`), VENDOR: `stall\|location`, ADMIN: `-\|-` |
| `data/items.txt` | `TYPE\|id\|vendorId\|name\|originalPrice\|quantity\|quantityListed\|weightKg\|listedAt\|expiresAt\|customDiscount\|status\|sharedBy\|place\|photo\|note\|ownerKey`. `vendorId` is `-` for food a student or club shared; `originalPrice` 0 is free; `photo` and `note` are `-` when empty. Old 12-field lines still load. |
| `data/reservations.txt` | `id\|itemId\|studentId\|vendorId\|quantity\|unitPrice\|originalUnitPrice\|reservedAt\|status` |
| `data/calendar.txt` | `TYPE\|id\|startDate\|endDate\|name\|place\|effectPercent\|source`. TYPE: `HOLIDAY`, `TERM` (UM semester dates) or `EVENT` |
| `data/dishes.txt` | `id\|vendorId\|name\|TYPE\|usualPortions`. TYPE: `COOKED` or `PACKAGED` |
| `data/photos/` | Photos people shared, `P0001.jpg` and on |
| `ai_log.txt` | Timestamped AI replies and fallbacks |
| `reports/*.txt` | Saved waste reports |
| `config.txt` | `API_KEY=`, `API_URL=`, `MODEL=` (not committed) |

Dates use ISO format (`2026-11-21T18:30`, or `2026-12-25` for calendar days). `customDiscount` is `-1` for none. Lines starting with `#` are comments. Any `|` a user types is replaced with `/`.

## Classes (42)
| Class | Purpose |
|---|---|
| `Main` | Entry point: starts the web GUI, or the text menu with `--console` |
| `FoodSaverApp` | Main menu, login/register, guest browse, `reserveForDevice` for the GUI, shared print and format helpers |
| `User` *(abstract)* | Menu loop; subclasses override `getRole`, `printMenuOptions`, `handleOption`, `extraFields` |
| `Student`, `Vendor`, `Admin` | One menu and set of rules per role |
| `FoodItem` *(abstract)* | `getRuleDiscount`, `getCarbonFactor`, `getHandlingTip` are overridden by subclasses |
| `CookedMeal`, `PackagedFood` | Different discount schedules and carbon factors |
| `Reservation` | Pickup code, locked price, status changes |
| `FoodBoard` | The shared board's rules: share food (stall, student or club, free or paid), change it, hand it over, discounts. Used by the GUI and the console stall menu |
| `PhotoStore` | Checks and saves shared photos in `data/photos/` |
| `DataStore` | **Plain arrays + counters**; hand-written add, search, bubble sort and delete-by-shifting |
| `FileManager` | Save and load all `.txt` files |
| `InputHelper` | Scanner wrapper that never crashes on bad input |
| `AIHelper` | `ask(String prompt)` via `HttpURLConnection`, manual JSON, `config.txt`, `ai_log.txt` |
| `AIResult`, `MealPlan`, `DiscountAdvice`, `WasteReport`, `PrepAdvice` | What each AI feature returns, used by both the menu and the GUI |
| `CalendarEntry` *(abstract)* | A date range that changes how many people eat on campus; `getType`, `getTypeLabel`, `appliesTo`, `getReason`, `getDefaultEffect` are overridden |
| `PublicHoliday`, `SemesterPeriod`, `CampusEvent` | Holidays and semester dates affect every stall; an event only affects stalls near its place |
| `Dish` | A dish a stall cooks most days and its usual portions |
| `PrepPlanner`, `PrepPlan` | Works out how much to cook from the calendar and the stall's own leftovers; asks the AI to explain it |
| `ImpactStats` | kg, CO2, money and waste totals for a time period, vendor or student |
| `ReportGenerator` | Impact text, vendor table, fallback narrative, saving to `reports/` |
| `SampleData` | Demo data on first run, the UM 2026/2027 calendar and KL public holidays, and sample dishes |
| `WebServer` | JDK `HttpServer`: serves `web/` and saved photos, and passes `/api/` to `ApiHandler` |
| `ApiHandler` | One method per API route; turns our exceptions into HTTP error codes |
| `SessionStore` | Campus office sign-ins, kept in a plain array |
| `Params` | Reads form fields and query strings, with checks that throw `InvalidInputException` |
| `JsonWriter` | Writes JSON by hand |
| `FoodSaverException` → `InvalidInputException`, `InsufficientStockException`, `NotFoundException`, `AccessDeniedException` | Custom business-rule exceptions |
| `AIServiceException` | Required AI fallback exception |

## Requirement checklist
- [x] Weeks 1–10 topics: classes, arrays, loops, methods, file I/O, exceptions
- [x] ≥ 10 classes, text menu with `Scanner` (`--console`)
- [x] GUI: a web GUI served by Java, with every rule in Java (see *How the GUI connects to Java*)
- [x] Plain arrays with separate counters, no `ArrayList`/`LinkedList`/`HashMap`, in the GUI server too
- [x] All data saved to `.txt` and reloaded on restart; reports saved to file
- [x] Menus and business rules for 3 roles (Student, Vendor, Admin); in the GUI, students and stalls share one app without logging in
- [x] One `AIHelper` with `String ask(String prompt)` using `HttpURLConnection` and manual JSON
- [x] API key read from `config.txt`, which is not in the code or the repo
- [x] `AIServiceException` fallback, `ai_log.txt`
- [x] Abstract parents (`User`, `FoodItem`, `CalendarEntry`) with 2+ subclasses, overridden methods, custom exceptions, no crash on invalid input
- [x] Four AI features, each with an offline fallback (meal plan, discount, waste report, prep advice)

## Suggested team split
| Member | Owns |
|---|---|
| A | `AIHelper`, `config.txt`, `ai_log.txt`, the 4 AI features and their fallbacks |
| B | `FileManager`, `DataStore`, `SampleData` |
| C | `FoodItem` hierarchy, `Reservation`, `ImpactStats`, `ReportGenerator`, exceptions, the `CalendarEntry` hierarchy, `Dish`, `PrepPlanner` |
| D | `User`/`Student`/`Vendor`/`Admin` menus, `InputHelper`, demo script, slides |
| E | `WebServer`, `ApiHandler` and the GUI in `frontend/` |

## Sharing the project
`./make-zip.sh G07` (on Linux or macOS) builds `dist/G07_T4_FoodSaver.zip`, named the way the brief asks (`GroupNo_TrackNo_ProjectName`). It holds the Java source, the built GUI, the GUI source, fresh sample data in `data/`, the docs and the run scripts. It never includes `config.txt`, `out/`, `node_modules/`, `reports/` or `ai_log.txt`. Without a group number it makes `dist/FoodSaver.zip`.

## Sources for the sample calendar
- Universiti Malaya. (2026). *Academic calendar for bachelor's degree programmes, 2026/2027 academic session* (amendment approved by the Senate on 22 July 2026). https://aasd.um.edu.my/academic-calendar
- Prime Minister's Department, Malaysia. (2026). *Hari kelepasan am persekutuan dan negeri bagi tahun 2027* [Federal and state public holidays for 2027]. https://www.kabinet.gov.my/hari-kelepasan-am/

Dates of holidays that follow the moon (Hari Raya Aidilfitri, Hari Raya Haji, Deepavali) may still change. The crowd effects (e.g. −40% on a public holiday) are our own estimates, not measured data.
