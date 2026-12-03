# What's new in FoodSaver UM (3 Dec 2026)

## Latest: no logins, photos and free food

### In one line
**Nobody logs in any more.** Students and stalls see the same app. Anyone, including a club with food left over from an event, can take a photo and put food on the board, **for free or for a small price**. Only the campus office still signs in.

### How to run it on Windows
1. Install a JDK if you don't have one: [Temurin 21](https://adoptium.net) (turn on "Add to PATH" in the installer).
2. Extract the zip (right-click → *Extract All…*). Don't run it from inside the zip.
3. Double-click **`run.bat`**. The GUI opens in your browser. Close the black window to stop it.
4. Use **`run-with-fresh-data.bat`** the first time after this update, and on any later day: sample food closes a few hours after it is created, and the sample data has changed.

Sign-in: only the **campus office**, `A001 / 9999` (link at the bottom of every page). The console (`--console`) still has PIN logins: stalls `V001 / 1111` to `V005 / 5555`, students `S001 / 1234`, `S002 / 2345`, `S003 / 3456`.

### What you can try
- **Food:** a *Free* shelf first, then stall food. Every card has a photo. Filter by price or by college (KK2 to KK12). Tap a card: a sheet slides up with the photo, where to collect it, the price line and **Reserve** (type your name the first time). On a phone, drag the sheet down to close it.
- **Share** (new tab): take or pick a photo, name the food, Free or *Sell it*, when pickup closes, and who is sharing: a student or club at a college, or one of the stalls.
- **Mine** (new tab): your pickup codes, and the food you shared with who is coming. Tap *Collected* or *No-show*, change portions, give a deeper discount or ask the AI.
- **Stalls:** the old *Plan ahead*, now open to everyone: pick a stall from the list.
- Try it with **two browsers** (or a laptop and a phone with `--lan`): share in one, reserve in the other, then confirm the code in the first one's *Mine*.

### How "no login" works (for the report and the video)
- The browser makes a random key the first time and sends it with every request. Java saves it with the food you share and the pickups you reserve, so only that browser can change your food or confirm its pickups. Anyone else gets `AccessDeniedException`.
- The first reserve creates a `Student` for that browser with the name you type. The no-show and 3-pending rules still work, per browser.
- **Be honest if asked:** anyone can share *as* a stall (nothing proves who they are), and clearing the browser's data loses *Mine*. Fine for a campus prototype; a real launch would check stalls, for example with a UM staff email.

### What changed in the code
**2 new classes (42 in total):**
| Class | What it does |
|---|---|
| `FoodBoard` | The rules for sharing food, changing it and handing it over. The GUI and the console stall menu both use it. |
| `PhotoStore` | Checks a shared photo really is a JPEG/PNG/WebP (at most 3 MB) and saves it in `data/photos/`. |

**Changed:**
- `FoodItem`: five new fields saved at the end of each `items.txt` line: `sharedBy|place|photo|note|ownerKey`. Free food is price 0. Old 12-field lines still load.
- `Student`: remembers its browser's key (`users.txt`: `noShows|deviceKey`).
- `ApiHandler`: one set of routes for everyone (`/api/share`, `/api/reserve`, `/api/mine`, `/api/shared/...`, `/api/stalls/...`); login is for the office only. `WebServer` serves photos at `/photos/`.
- `SampleData`: five stalls in KK12, KK8, KK5, KK10 and KK3, real UM dishes (nasi campur, shawarma, nasi kukus, chicken rice, kuih…) with photos, and three free listings from club events.
- The GUI: rebuilt in an Apple-like style (system font, photo cards, sheets, light and dark mode).

**For the video:** `AccessDeniedException` is now easy to show: on *Campus office sign-in*, type `V001` / `1111`. `InvalidInputException`: on Share, *Sell it* for `0.20`.

**Photos:** the sample photos are stand-ins from Wikimedia Commons, credited in `web/food/CREDITS.txt` and on the About page. Cite them in the report if you use screenshots.

---

## Earlier today: the prep planner

FoodSaver helps stalls **cook the right amount in the first place**. It knows the public holidays, UM semester breaks and exams, and events near each stall. From that, it tells each stall how many portions of each dish to cook on a given day.

### What you can try
**On Stalls (pick Nasi Campur Mak Cik Ros):**
- A *Heads-up* box, e.g. "Mid-Semester I Break until Sun 6 Dec: about 50% fewer customers".
- **Plan ahead**:
  - A week strip with the expected crowd for each day.
  - What is happening on the day you pick, and why it changes the crowd.
  - How many portions of each dish to cook.
  - *Ask the AI for advice*.
  - The stall's usual dishes, which you can add, change or remove.
- Try *Another day* → 25 Dec: Christmas means cooking about 40% less.

**As the campus office (A001):**
- **Calendar**: every holiday, semester period and event, with which stalls it affects. Try adding an event at **KK8**: only *Ali Shawarma & Western* (KK8 Cafeteria) is affected.
- **Files**: two new files, `calendar.txt` and `dishes.txt`, plus a **Reset to sample data** button.

### How the planner works (for the video and the report)
- **Portions to cook = (usual portions − usually left over) × the crowd that day.**
- *Usually left over* is learned from the stall's own listings: the average of unsold portions and no-shows for that dish over the last 28 days.
- *The crowd* comes from the calendar. Two things on the same day multiply: a −50% break plus a +20% event gives −40%.
- All the numbers are worked out in Java. The AI only writes the advice around them. Without an API key, Java writes the advice itself (`AIServiceException` → offline fallback, same as the other AI features).

### What changed in the code
**8 new classes (40 at the time):**
| Class | What it does |
|---|---|
| `CalendarEntry` *(abstract)* | A date range that changes how many people eat on campus |
| `PublicHoliday`, `SemesterPeriod`, `CampusEvent` | Override `appliesTo`, `getReason`, `getDefaultEffect`. Holidays and semester dates affect every stall; an event only affects stalls near it. **This is a second example of inheritance and polymorphism for the report.** |
| `Dish` | A dish a stall cooks most days, and its usual portions |
| `PrepPlanner`, `PrepPlan` | Work out the plan; ask the AI to explain it |
| `PrepAdvice` | The AI result (extends `AIResult`, like the other three AI features) |

**Changed classes:**
- `DataStore`: two new plain arrays with counters (calendar, dishes) and `clear()`.
- `FileManager`: saves and loads the two new files.
- `SampleData`: the real calendar, sample dishes, and 4 weeks of past leftovers for the planner to learn from.
- `Vendor`, `Admin`: new actions and console menu options (stall 9–10, admin 8–9).
- `ApiHandler`: new routes.
- `Main`: new `--reset` option.

**New data files:**
- `data/calendar.txt`: `TYPE|id|startDate|endDate|name|place|effectPercent|source`
- `data/dishes.txt`: `id|vendorId|name|TYPE|usualPortions`

**New scripts:**
- `run.bat` and `run-with-fresh-data.bat` (Windows), `run.sh` (Mac/Linux).
- `make-zip.sh G07` builds `G07_T4_FoodSaver.zip` for submission, with fresh data and without `config.txt`.

### For the report and the video
- **Screenshots to add:** *Plan ahead*, the *Heads-up* box, admin *Calendar*.
- **Exception to show:** on *Calendar*, add an event whose last day is before its first day → `InvalidInputException`.
- **References (APA):**
  - Universiti Malaya. (2026). *Academic calendar for bachelor's degree programmes, 2026/2027 academic session* (amendment approved by the Senate on 22 July 2026). https://aasd.um.edu.my/academic-calendar
  - Prime Minister's Department, Malaysia. (2026). *Hari kelepasan am persekutuan dan negeri bagi tahun 2027*. https://www.kabinet.gov.my/hari-kelepasan-am/
- **Be honest if asked:**
  - The crowd changes (e.g. −40% on a public holiday) are **our estimates**, not measured data. The admin can change them.
  - The two events named "Sample: …" are made up for the demo.
  - Hari Raya and Deepavali dates may still move by a day.

The full details are in `README.md`.
