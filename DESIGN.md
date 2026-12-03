---
name: FoodSaver UM
description: Leftover food on the UM campus, cheap from the stalls or free from events. One app for everyone, in the manner of Apple's own apps.
colors:
  page: "#f2f2f7"
  surface: "#ffffff"
  fill: "rgba(118, 118, 128, 0.12)"
  separator: "rgba(60, 60, 67, 0.18)"
  material: "rgba(255, 255, 255, 0.72)"
  label: "#1d1d1f"
  secondary-label: "#6e6e73"
  tint: "#1a7f37"
  tint-pressed: "#156d2f"
  tint-soft: "rgba(26, 127, 55, 0.12)"
  sale-red: "#d70015"
  cooked-line: "#c2410c"
  packaged-line: "#0066cc"
  dark-page: "#000000"
  dark-surface: "#1c1c1e"
  dark-tint: "#32d74b"
  dark-on-tint: "#002b0b"
typography:
  large-title:
    fontFamily: "-apple-system, SF Pro Display, Inter, Segoe UI, Roboto, sans-serif"
    fontSize: "clamp(32px, 5.2vw, 48px)"
    fontWeight: 700
    lineHeight: 1.06
    letterSpacing: "-0.028em"
  title:
    fontFamily: "-apple-system, SF Pro Display, Inter, Segoe UI, Roboto, sans-serif"
    fontSize: "22px"
    fontWeight: 700
    lineHeight: 1.2
    letterSpacing: "-0.02em"
  headline:
    fontFamily: "-apple-system, SF Pro Text, Inter, Segoe UI, Roboto, sans-serif"
    fontSize: "17px"
    fontWeight: 600
    lineHeight: 1.25
    letterSpacing: "-0.018em"
  body:
    fontFamily: "-apple-system, SF Pro Text, Inter, Segoe UI, Roboto, sans-serif"
    fontSize: "17px"
    fontWeight: 400
    lineHeight: 1.47
    letterSpacing: "-0.012em"
  footnote:
    fontFamily: "-apple-system, SF Pro Text, Inter, Segoe UI, Roboto, sans-serif"
    fontSize: "13px"
    fontWeight: 400
    lineHeight: 1.4
    letterSpacing: "0"
  code:
    fontFamily: "ui-monospace, SF Mono, JetBrains Mono, Menlo, Consolas, monospace"
    fontSize: "15px"
    fontWeight: 700
rounded:
  s: "8px"
  m: "12px"
  l: "16px"
  xl: "22px"
  pill: "999px"
spacing:
  xs: "8px"
  s: "12px"
  m: "16px"
  l: "24px"
  xl: "36px"
components:
  button-primary:
    backgroundColor: "{colors.tint}"
    textColor: "#ffffff"
    rounded: "{rounded.pill}"
    padding: "0 20px"
    height: "44px"
  button-primary-hover:
    backgroundColor: "{colors.tint-pressed}"
  button-secondary:
    backgroundColor: "{colors.fill}"
    textColor: "{colors.tint}"
    rounded: "{rounded.pill}"
    padding: "0 20px"
    height: "44px"
  chip:
    backgroundColor: "{colors.fill}"
    textColor: "{colors.label}"
    rounded: "{rounded.pill}"
    padding: "0 14px"
    height: "34px"
  chip-selected:
    backgroundColor: "{colors.label}"
    textColor: "{colors.page}"
    rounded: "{rounded.pill}"
  food-card:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.xl}"
  grouped-list:
    backgroundColor: "{colors.surface}"
    rounded: "{rounded.m}"
    padding: "8px 16px"
    height: "48px"
  sheet:
    backgroundColor: "{colors.surface}"
    rounded: "14px 14px 0 0"
  ticket-head-pending:
    backgroundColor: "{colors.tint}"
    textColor: "#ffffff"
    padding: "14px 20px 16px"
---

# Design System: FoodSaver UM

## Overview

FoodSaver looks and moves like one of Apple's own apps, because the people using it already know how those work: a student on a phone between classes, a stall owner at closing time, a club secretary with a tray of leftover pizza. Nobody logs in, so the app has to be obvious at first sight.

- **Grouped pages.** A light grey page (#f2f2f7) with white rounded surfaces on it. Lists and forms are grouped rows with hairline separators, like Settings.
- **Photos first.** Every listing is a photo card. People decide to walk to KK8 for food they can see. A listing without a photo shows a soft placeholder with a bowl or package icon.
- **One tint.** Green (#1a7f37 in light mode, #32d74b in dark) means "do this" and "now": the main button, the selected tab, the price-line marker, the Free badge, a pending ticket. Red is only for "% off", closing soon and errors.
- **Translucent bars.** The top bar and the phone's tab bar are frosted glass (`backdrop-filter: saturate(180%) blur(20px)`), so content scrolls under them. They turn solid under *reduce transparency* and *more contrast*.
- **Sheets, not pages.** Tapping a card opens a sheet: from the bottom on a phone (drag it down to close), centred on a wide screen.
- **Light and dark** follow the system.

## Colours

All colours are tokens in `frontend/src/styles/tokens.css`. Every text colour passes 4.5:1 on the surfaces it sits on, in both modes.

- **Page** #f2f2f7 / dark #000. **Surface** #fff / dark #1c1c1e. **Fill** (search field, chips, segmented track, stepper) is grey at 12% / 24%.
- **Label** #1d1d1f, **secondary label** #6e6e73 (dark: #f5f5f7 and #a1a1a6).
- **Tint** #1a7f37 with white text (5.1:1). In dark mode #32d74b with near-black green text (#002b0b), like Apple's system green.
- **Sale red** #d70015 for "−35%", "Closes in 45 min" and error slips.
- **Line colours** for the two food types, used only on the price line and the photo placeholder: cooked #c2410c, packaged #0066cc.

## Typography

The system font stack (SF Pro on Apple devices, then Inter, Segoe UI, Roboto). No web fonts are loaded. Apple's size-specific tracking is applied by hand: large titles −0.028em, titles −0.02em, body −0.012em, footnotes 0.

| Role | Size / weight |
|---|---|
| Large title (each page) | 32–48px / 700 |
| Food title in the sheet | 28px / 700 |
| Section and shelf titles | 22px / 700 |
| Card title, row label | 17px / 600 |
| Body | 17px / 400 |
| Secondary lines (who shared, place, time) | 13–14px / 400, secondary label |
| Group titles ("WHAT IS IT?") | 13px / 500, uppercase, secondary label |
| Pickup codes | monospace, 15px in rows; 44px display figures on the ticket |

Figures that people compare (prices, portions, codes) use tabular numerals.

## Layout

- Content width up to 1180px with 16 / 24 / 32px side padding.
- **Board:** a search field, one row of chips (price, then place; swipeable on a phone), a count, then shelves: *Free* first, then *From the stalls, discounted*. Cards sit in an auto-fill grid (min 268px), one column under 480px.
- **Share:** grouped form sections on the left. On a wide screen a sticky column on the right shows the card exactly as it will look on the board, with the Share button. On a phone that column becomes a frosted bar above the tab bar holding the button.
- **Mine:** pickups as tickets, then the food you shared (photo, name, who is coming, a disclosure for managing it), then what you rescued as tiles.
- **Tab bar** under 900px (Food, Meal plan, Share, Mine, Stalls); a top navigation above it. The campus office gets its own tabs once signed in.

## Components

### Food card
Rounded 22px, white, soft shadow. Photo at 4:3, `object-fit: cover`, with badges over the top-left corner: green **Free**, white **−35%**, and a dark **You shared this** on your own food. Below: the title and price on one line, who shared it, then the place and the time left (red under an hour), then portions left. Press scales to 0.97; on a mouse, hover lifts the shadow and zooms the photo to 1.03.

### Sheet
On a phone: slides up with a critically damped spring (bounce 0, 0.42s), has a grabber, and can be dragged down from the photo or grabber. It closes if the drag plus its projected momentum passes 45% of its height, or on a fast flick (over 900 px/s); otherwise it springs back. The projection is Apple's: `velocity / 1000 × 0.998 / (1 − 0.998)`. On a wide screen it is a centred card that fades and scales in from 0.96. Both close with Escape, the round × button or a tap on the dim scrim. Focus moves into the sheet, stays there, and returns to the card afterwards. Page scrolling is locked while it is open.

### Price line (signature)
Kept from the first design. A grey track with the travelled part in the food's line colour, a stop per discount step, an end bar at closing time and a green marker for now. It is a slider: drag the marker, tap the line or use the arrow keys to preview the price at a later time; the marker glides back to now after 1.4s. Free food has no price line.

### Ticket
A pending pickup has a green head with "Pickup code" and the code in large figures, and "Collect by" on the right. Then a perforation and the body: portions and food, who shared it and where, the locked price ("Free" for free food) and a handling tip. Right after reserving, the ticket opens downwards with a 520ms clip-path reveal; under reduced motion it fades in.

### Grouped rows
White rounded group, 48px rows, hairline separators inset by the row padding. A row is a label on the left and its control on the right: a bare text field (right-aligned), a stepper, a segmented control, or chips underneath. The row you are typing in gets a faint green wash.

### Segmented control and chips
The segmented control is a grey track with the chosen option raised in white (#636366 in dark mode). Chips are 34px pills; the selected chip is filled with the label colour.

### Photo picker
A dashed rounded box with a green camera tile: "Add a photo. Take one now or pick one from your gallery." Once picked, the photo fills the box at 4:3 with *Change photo* and *Remove* under it. The browser shrinks the photo to 1280px before sending it to Java.

### Error slip
Every backend error is a red-tinted slip naming the Java exception in monospace (`InsufficientStockException`), then the message. It can be dismissed.

## Motion

- Press feedback on pointer-down: buttons and cards scale to 0.97, chips 0.96, tabs 0.94.
- Springs with no bounce for anything you touch or drag (the sheet); ease-out curves (`cubic-bezier(0.23, 1, 0.32, 1)`) for small state changes, at most 250ms.
- Under `prefers-reduced-motion`, the sheet fades instead of sliding, press scaling and photo zoom are off, and the ticket fades in.

## Do's and Don'ts

### Do:
- **Do** give every listing a photo card; show the placeholder rather than an empty box when there is no photo.
- **Do** keep green for the main action and for "now"; keep red for discounts, closing soon and errors.
- **Do** put free food first, and say "Free" in words, never "RM0.00".
- **Do** show every backend error as a slip naming the exception (InvalidInputException, InsufficientStockException, NotFoundException, AccessDeniedException).
- **Do** gate hover effects behind `(hover: hover) and (pointer: fine)` and give every motion a reduced-motion fallback.
- **Do** keep hit targets at 44px or more, and pair every status colour with an icon or a word.

### Don't:
- **Don't** add logins, profiles or account screens for students or stalls. The browser key is the account; the office is the only sign-in.
- **Don't** use a second accent colour, gradients (the AI source tag is the one exception) or decorative shadows.
- **Don't** bounce: springs here are critically damped.
- **Don't** put tinted text on the frosted bars without checking contrast in both modes.
- **Don't** load web fonts; the system font is the design.
