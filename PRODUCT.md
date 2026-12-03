# Product

<!-- impeccable:product-schema 1 -->

## Platform

web

## Stack

React + Vite frontend (user's choice, 2 Dec 2026), built into `web/` so the Java backend can serve it with no Node installed. The Java backend is the JDK's built-in `com.sun.net.httpserver` with hand-written JSON, no libraries. On GitHub Pages the same build falls back to a clearly labelled browser-only demo with sample data (user's choice); the graded app always runs on the Java backend.

## Users

University of Malaya students, student clubs, cafeteria stall owners and the campus sustainability office. Since 3 Dec 2026 (user's decision) **students and stalls do not log in**: everyone uses the same app, and a random key kept by the browser identifies who shared or reserved what.

- **Students** browse leftovers (free event food and discounted stall food), reserve up to 5 portions per order (3 pending reservations max), and collect with a pickup code. Often on a tight budget, on a phone, between classes.
- **Students and clubs with event leftovers** photograph the food and share it, usually for free, at a college (KK2 to KK12) and a spot.
- **Stall owners** share surplus food near closing time, adjust stock, confirm pickups by code, mark no-shows, ask the AI for a deeper discount, and plan how much to cook.
- **Admin** (Campus Sustainability Office) is the only role that signs in: registers stalls, watches listings and students, unblocks students, edits the campus calendar, and produces impact and waste reports.
- **Graders and the video audience** of the WIX1002 FOP hackathon must see every feature, every custom exception being caught, the .txt data files, and data reloading after a restart.

## Product Purpose

FoodSaver UM rescues leftover food on campus: stalls list unsold food at a discount that grows automatically as closing time approaches, students and clubs share event leftovers for free, and anyone reserves and collects it with a pickup code. It addresses SDG 12.3 (halve food waste at retail level) and SDG 2 (Zero Hunger). Success: every portion that would have been binned is collected, tracked in kg and kg of CO2 avoided.

## Positioning

The discount is not set by hand: it grows on a schedule tied to the food's own clock (cooked food by hours left, packaged food by days to best-before), and the price locks the moment a student reserves.

## Operating Context

- FOP (WIX1002) group project, Track 4 Environment & Sustainability, Universiti Malaya. Report, source zip and a 5–7 minute video are submitted.
- PDF rules: Java-only backend logic; plain arrays with counters (no java.util collections); inheritance and polymorphism; custom exceptions thrown and caught; all data in .txt files reloaded on restart; GUI required and must use the Java backend for all processing.
- Demo script (README): two browsers; share free event food with a photo in one, reserve it in the other, confirm the code in Mine; AI meal plan and AI discount; the stall planner; office sign-in (a stall ID shows AccessDeniedException), report, calendar, Files; restart; remove config.txt to show the AI fallback.

## Capabilities and Constraints

- Roles: Student, Vendor, Admin (abstract `User`); in the GUI only Admin signs in, Students are created per browser on their first reserve, and listings belong to the browser key that shared them. The console keeps PIN logins for all three roles. Food types: Cooked meal, Packaged food (abstract `FoodItem`).
- Sharing: free (RM0) or RM0.50–RM100, with who is sharing, where to collect, an optional photo (saved by Java in data/photos/) and a note.
- Discount rules: cooked ≥4 h 20%, ≥2 h 35%, ≥1 h 50%, else 60%; packaged ≥7 days 10%, ≥3 days 20%, ≥1 day 35%, best-before today 50%; vendor AI discount capped at 80%; price never goes back up.
- 3 no-shows block a student until an admin unblocks. Cancelling returns portions to stock. Listings with history are marked REMOVED, never-reserved ones are deleted; listings with pending pickups can't be removed.
- Impact: kg saved = portions × weight per portion; CO2 = kg × carbon factor (cooked 2.5, packaged 1.5); wasted = portions left on expired listings + no-show portions.
- AI: any OpenAI-compatible endpoint from `config.txt`; three features (best meal for budget, suggest a discount, waste report), each with an offline fallback via `AIServiceException`. Every reply and fallback is logged to `ai_log.txt`.
- Currency RM, UM residential college locations (KK2, KK3, KK4, KK5, KK8, KK10, KK11, KK12).

## Brand Commitments

- Name: "FoodSaver UM". Tagline in README: "rescue cafeteria leftovers, eat for less".
- Voice: plain, friendly, direct English, as in the console app's messages.

## Evidence on Hand

- Sample data (SampleData.java): 5 stalls (KK12, KK8, KK5, KK10, KK3), 3 students, 9 stall listings and 3 free event listings, 15 reservations, all relative to first run; the people, stalls and events are made up. Console PINs and the office PIN are public in the README.
- Sample food photos are stand-ins from Wikimedia Commons with their licences in web/food/CREDITS.txt (and on the About page). No logo, real usage figures or testimonials exist. Do not invent usage numbers, partners or quotes.

## Product Principles

1. Every rule lives in Java; the GUI shows what the backend decided, including its exceptions by name.
2. The price and the time left are the story: always show both, and show why the price is what it is.
3. Everyone sees the same board; sharing food and reserving it are each one or two taps away, with no account.
4. Errors teach: name the rule that was broken and what to do next.
5. Nothing is lost on restart; the data files are visible proof.
