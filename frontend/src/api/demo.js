// DEMO MODE ONLY - used when no Java backend answers (e.g. the GitHub Pages copy).
//
// The real app does every calculation in Java (ApiHandler.java and the classes it
// calls). This file is a JavaScript copy of those rules, written only so the hosted
// page still works for visitors. It answers the same /api routes with the same JSON,
// keeps its data in this browser's localStorage, and has no AI connection, so every
// AI feature shows its offline fallback - exactly like the Java app without config.txt.
// It is never used when the Java backend is running.
//
// Like Java, nobody logs in to share or reserve: each browser sends its device key, and
// food and pickups belong to that key (FoodBoard.java). Photos stay in this browser as
// data URLs instead of files in data/photos/.

const STORE_KEY = 'foodsaver.demo.v2'; // v2: no-login board (v1 data is replaced by the new sample data)
const MAX_DISCOUNT = 80;
const MAX_PENDING = 3;
const MAX_PORTIONS = 5;
const NO_SHOW_LIMIT = 3;
const PLACES = ['KK2', 'KK3', 'KK4', 'KK5', 'KK8', 'KK10', 'KK11', 'KK12']; // FoodBoard.PLACES
const MAX_NAME = 60;
const MAX_PLACE = 40;
const MAX_NOTE = 140;
const MAX_PHOTO_CHARS = 1_400_000; // about 1 MB of photo as a data URL; Java allows 3 MB files
const NONE = '-';
const AI_OFF = 'Demo mode has no AI connection (only the Java backend reads config.txt).';
const MONTHS = ['Jan', 'Feb', 'Mar', 'Apr', 'May', 'Jun', 'Jul', 'Aug', 'Sep', 'Oct', 'Nov', 'Dec'];

class DemoError extends Error {
  constructor(exception, message, status) {
    super(message);
    this.exception = exception;
    this.status = status;
  }
}
const invalid = (msg) => new DemoError('InvalidInputException', msg, 400);
const notFound = (msg) => new DemoError('NotFoundException', msg, 404);

// ---------------- time helpers (minute precision, local time, like LocalDateTime) ----------------

const MIN = 60_000;
const pad = (n, w = 2) => String(n).padStart(w, '0');
function nowMinute() {
  const d = new Date();
  d.setSeconds(0, 0);
  return d.getTime();
}
function iso(ms) {
  if (ms == null) return null;
  const d = new Date(ms);
  return `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())}T${pad(d.getHours())}:${pad(d.getMinutes())}`;
}
function startOfDay(ms) {
  const d = new Date(ms);
  d.setHours(0, 0, 0, 0);
  return d.getTime();
}
function atTime(ms, h, m) {
  const d = new Date(ms);
  d.setHours(h, m, 0, 0);
  return d.getTime();
}
function addDays(ms, days) {
  const d = new Date(ms);
  d.setDate(d.getDate() + days);
  return d.getTime();
}
function daysBetween(a, b) {
  return Math.round((startOfDay(b) - startOfDay(a)) / 86_400_000);
}
const minutesBetween = (a, b) => Math.trunc((b - a) / MIN);
const money = (x) => 'RM' + x.toFixed(2);
const javaDouble = (x) => (Number.isInteger(x) ? x.toFixed(1) : String(x));
const showTime = (ms) => {
  const d = new Date(ms);
  return `${pad(d.getDate())} ${MONTHS[d.getMonth()]} ${pad(d.getHours())}:${pad(d.getMinutes())}`;
};
const clean = (s) => String(s ?? '').replace(/\|/g, '/').replace(/[\r\n]/g, ' ').trim();

// ---------------- food rules (mirror of CookedMeal / PackagedFood) ----------------

const RULES = {
  COOKED: {
    label: 'Cooked meal',
    carbon: 2.5,
    tip: 'Cooked food: eat within 2 hours of pickup, or refrigerate and reheat until steaming hot.',
    percents: [20, 35, 50, 60],
    rule(item, now) {
      const m = minutesBetween(now, item.expiresAt);
      if (m >= 240) return 20;
      if (m >= 120) return 35;
      if (m >= 60) return 50;
      return 60;
    },
    starts: (item) => [item.listedAt, item.expiresAt - 239 * MIN, item.expiresAt - 119 * MIN, item.expiresAt - 59 * MIN],
  },
  PACKAGED: {
    label: 'Packaged food',
    carbon: 1.5,
    tip: 'Packaged food: keep sealed and cool, and finish it before the best-before date.',
    percents: [10, 20, 35, 50],
    rule(item, now) {
      const days = daysBetween(now, item.expiresAt);
      if (days >= 7) return 10;
      if (days >= 3) return 20;
      if (days >= 1) return 35;
      return 50;
    },
    starts: (item) => {
      const day = startOfDay(item.expiresAt);
      return [item.listedAt, addDays(day, -6), addDays(day, -2), day];
    },
  },
};

const isFree = (item) => item.originalPrice === 0;
const discountOf = (item, now) => (isFree(item) ? 0 : Math.min(MAX_DISCOUNT, Math.max(RULES[item.type].rule(item, now), item.customDiscount)));
const priceAt = (item, percent) => Math.round(item.originalPrice * (100 - percent)) / 100;
const priceOf = (item, now) => priceAt(item, discountOf(item, now));
const isExpired = (item, now) => now >= item.expiresAt;
const isAvailable = (item, now) => item.status === 'ACTIVE' && item.quantity > 0 && !isExpired(item, now);
const isOwnedBy = (item, key) => !!key && key !== NONE && item.ownerKey === key;
function displayStatus(item, now) {
  if (item.status === 'REMOVED') return 'REMOVED';
  if (isExpired(item, now)) return 'EXPIRED';
  return item.quantity === 0 ? 'SOLD OUT' : 'AVAILABLE';
}
function currentStep(item, now) {
  const starts = RULES[item.type].starts(item);
  let step = 0;
  for (let i = 1; i < starts.length; i++) if (now >= starts[i]) step = i;
  return step;
}
function nextStep(item, now) {
  const starts = RULES[item.type].starts(item);
  for (let i = 1; i < starts.length; i++) if (now < starts[i] && starts[i] < item.expiresAt) return i;
  return -1;
}

// ---------------- sample data (mirror of SampleData.java) ----------------

function sampleData(now) {
  const users = [
    { role: 'ADMIN', id: 'A001', name: 'Campus Sustainability Office', pin: '9999' },
    { role: 'VENDOR', id: 'V001', name: 'Mak Cik Ros', pin: '1111', stall: 'Nasi Campur Mak Cik Ros', location: 'KK12 Cafeteria' },
    { role: 'VENDOR', id: 'V002', name: 'Encik Ali', pin: '2222', stall: 'Ali Shawarma & Western', location: 'KK8 Cafeteria' },
    { role: 'VENDOR', id: 'V003', name: 'Kak Yati', pin: '3333', stall: 'Nasi Kukus Kak Yati', location: 'KK5 Cafeteria' },
    { role: 'VENDOR', id: 'V004', name: 'Uncle Lim', pin: '4444', stall: "Lim's Chicken Rice", location: 'KK10 Cafeteria' },
    { role: 'VENDOR', id: 'V005', name: 'Puan Siti', pin: '5555', stall: 'Siti Kuih & Bakery', location: 'KK3 Cafeteria' },
    { role: 'STUDENT', id: 'S001', name: 'Aisyah Rahman', pin: '1234', noShows: 0, deviceKey: NONE },
    { role: 'STUDENT', id: 'S002', name: 'Tan Wei Jie', pin: '2345', noShows: 0, deviceKey: NONE },
    { role: 'STUDENT', id: 'S003', name: 'Arjun Nair', pin: '3456', noShows: 2, deviceKey: NONE },
  ];
  const H = 60 * MIN;
  const D = 24 * H;
  const photo = (name) => (name ? `food/${name}.jpg` : NONE);
  const stall = (type, id, vendorId, name, price, quantity, listed, weight, listedAt, expiresAt, ph) => {
    const v = users.find((u) => u.id === vendorId);
    return {
      type, id, vendorId, name, originalPrice: price, quantity, quantityListed: listed, weightKg: weight, listedAt, expiresAt,
      customDiscount: -1, status: 'ACTIVE', sharedBy: v.stall, place: v.location, photo: photo(ph), note: NONE, ownerKey: vendorId,
    };
  };
  const event = (id, name, quantity, listed, weight, listedAt, expiresAt, sharedBy, place, ph, note) => ({
    type: 'COOKED', id, vendorId: NONE, name, originalPrice: 0, quantity, quantityListed: listed, weightKg: weight, listedAt, expiresAt,
    customDiscount: -1, status: 'ACTIVE', sharedBy, place, photo: photo(ph), note, ownerKey: NONE,
  });
  const items = [
    stall('COOKED', 'F001', 'V001', 'Nasi Campur (rice + 3 lauk)', 8.0, 6, 8, 0.45, now - H, now + 3 * H, 'nasi-campur'),
    stall('COOKED', 'F002', 'V001', 'Nasi Ayam Kunyit', 7.0, 4, 5, 0.4, now - 40 * MIN, now + 50 * MIN, 'nasi-ayam-kunyit'),
    stall('COOKED', 'F003', 'V002', 'Chicken Shawarma', 9.0, 5, 6, 0.3, now - 30 * MIN, now + 150 * MIN, 'shawarma'),
    stall('COOKED', 'F004', 'V002', 'Chicken Chop with Fries', 12.0, 3, 3, 0.45, now - 20 * MIN, now + 100 * MIN, 'chicken-chop'),
    stall('COOKED', 'F005', 'V003', 'Nasi Kukus Ayam Berempah', 8.5, 7, 9, 0.45, now - H, now + 270 * MIN, 'nasi-kukus'),
    stall('COOKED', 'F006', 'V003', 'Nasi Goreng Kampung', 6.5, 5, 5, 0.4, now - 15 * MIN, now + 2 * H, 'nasi-goreng-kampung'),
    stall('COOKED', 'F007', 'V004', 'Nasi Ayam (roasted chicken rice)', 7.5, 9, 10, 0.4, now - 50 * MIN, now + 200 * MIN, 'nasi-ayam'),
    stall('PACKAGED', 'F008', 'V005', 'Kuih Box (6 pcs)', 5.0, 8, 8, 0.25, now - H, atTime(now, 23, 59), 'kuih'),
    stall('PACKAGED', 'F009', 'V005', 'Wholemeal Bread Loaf', 5.5, 5, 5, 0.4, now - 2 * H, atTime(addDays(now, 2), 23, 59), 'bread'),
    event('F010', 'Cheese Pizza (slices)', 10, 12, 0.12, now - 25 * MIN, now + 2 * H, 'Hafiz, KK11 Welcome Night', 'KK11 Main Hall', 'pizza',
      'Leftover from our welcome night. Take a slice or two!'),
    event('F011', 'Spaghetti Bolognese', 6, 6, 0.35, now - 10 * MIN, now + 90 * MIN, 'Mei Ling, KK4 Cooking Club', 'KK4 Pantry', 'spaghetti',
      'We cooked too much for our potluck. Please bring a container.'),
    event('F012', 'Curry Puffs', 15, 15, 0.08, now - 45 * MIN, now + 165 * MIN, 'Aina, KK2 Programme Committee', 'KK2 Lobby', 'karipap',
      "Left over from this afternoon's talk."),
    stall('COOKED', 'F013', 'V001', 'Nasi Lemak Bungkus', 4.0, 0, 12, 0.35, now - 3 * D, now - 3 * D + 4 * H, null),
    stall('COOKED', 'F014', 'V003', 'Nasi Goreng Kampung', 6.5, 4, 9, 0.4, now - 2 * D, now - 2 * D + 3 * H, null),
    stall('PACKAGED', 'F015', 'V005', 'Kuih Box (6 pcs)', 5.0, 0, 6, 0.25, now - 5 * D, now - 3 * D, null),
    event('F016', 'Nasi Ayam Kunyit Box', 2, 16, 0.4, now - 4 * D, now - 4 * D + 3 * H, 'Faris, KK12 Sports Day', 'KK12 Main Hall', null,
      'Extra boxes from our sports day lunch.'),
  ];
  const res = (id, itemId, studentId, vendorId, quantity, unitPrice, originalUnitPrice, reservedAt, status) => ({
    id, itemId, studentId, vendorId, quantity, unitPrice, originalUnitPrice, reservedAt, status,
  });
  const reservations = [
    res('R001', 'F013', 'S001', 'V001', 2, 2.0, 4.0, now - 3 * D + 3 * H, 'COLLECTED'),
    res('R002', 'F013', 'S002', 'V001', 3, 2.0, 4.0, now - 3 * D + 3 * H, 'COLLECTED'),
    res('R003', 'F013', 'S003', 'V001', 2, 2.0, 4.0, now - 3 * D + 3 * H, 'NO_SHOW'),
    res('R004', 'F013', 'S002', 'V001', 5, 2.0, 4.0, now - 3 * D + 3 * H, 'COLLECTED'),
    res('R005', 'F014', 'S001', 'V003', 2, 4.23, 6.5, now - 2 * D + H, 'COLLECTED'),
    res('R006', 'F014', 'S003', 'V003', 2, 4.23, 6.5, now - 2 * D + H, 'COLLECTED'),
    res('R007', 'F014', 'S003', 'V003', 1, 4.23, 6.5, now - 2 * D + 2 * H, 'NO_SHOW'),
    res('R008', 'F015', 'S001', 'V005', 3, 3.25, 5.0, now - 4 * D, 'COLLECTED'),
    res('R009', 'F015', 'S002', 'V005', 3, 3.25, 5.0, now - 4 * D, 'COLLECTED'),
    res('R010', 'F016', 'S001', NONE, 5, 0, 0, now - 4 * D + H, 'COLLECTED'),
    res('R011', 'F016', 'S002', NONE, 5, 0, 0, now - 4 * D + H, 'COLLECTED'),
    res('R012', 'F016', 'S003', NONE, 4, 0, 0, now - 4 * D + 2 * H, 'COLLECTED'),
    res('R013', 'F001', 'S001', 'V001', 2, 5.2, 8.0, now - 30 * MIN, 'RESERVED'),
    res('R014', 'F007', 'S003', 'V004', 1, 4.88, 7.5, now - 10 * MIN, 'RESERVED'),
    res('R015', 'F010', 'S002', NONE, 2, 0, 0, now - 5 * MIN, 'RESERVED'),
  ];
  const db = { users, items, reservations, calendar: [], dishes: [], aiLog: '', reports: [] };
  populateCalendar(db, now);
  populateDishes(db, now);
  return db;
}

// ---------------- campus calendar + usual dishes (mirror of the CalendarEntry classes and SampleData.java) ----------------

const WHOLE_CAMPUS = 'Whole campus';
const MIN_EFFECT = -90;
const MAX_EFFECT = 200;
const HISTORY_DAYS = 28;
const PLAN_AHEAD_DAYS = 31;
const LOOK_AHEAD_DAYS = 42;
const MAX_DISH_PORTIONS = 1000;
const UM_SRC = 'UM Academic Calendar 2026/2027, Senate 22 Jul 2026';
const JPM_SRC = 'JPM Hari Kelepasan Am 2027 (Kuala Lumpur)';
const JPM_MOON = JPM_SRC + ', date may change';
const MADE_UP = 'Made-up sample event, replace with real ones';
const WEEKDAYS = ['Sunday', 'Monday', 'Tuesday', 'Wednesday', 'Thursday', 'Friday', 'Saturday'];
const COMMON_WORDS = ['cafe', 'cafeteria', 'court', 'food', 'hall', 'the', 'and', 'dewan', 'block', 'um',
  'main', 'lobby', 'pantry', 'room', 'level', 'kolej', 'kediaman'];

/** CampusEvent.samePlace: the two place names share a whole word of 3+ letters (so "KK1" is not "KK12"). */
function samePlace(a, b) {
  const wordsB = b.toLowerCase().split(/[^a-z0-9]+/);
  return a
    .toLowerCase()
    .split(/[^a-z0-9]+/)
    .some((w) => w.length >= 3 && !COMMON_WORDS.includes(w) && wordsB.includes(w));
}

// Days are 'YYYY-MM-DD' strings, like Java's LocalDate (they also sort correctly as text).
const dayOf = (ms) => iso(ms).slice(0, 10);
const dayNumber = (s) => {
  const [y, m, d] = s.split('-').map(Number);
  return Date.UTC(y, m - 1, d) / 86_400_000;
};
const fromDayNumber = (n) => new Date(n * 86_400_000).toISOString().slice(0, 10);
const plusDays = (s, n) => fromDayNumber(dayNumber(s) + n);
function dayLabelOf(s) {
  const d = new Date(dayNumber(s) * 86_400_000);
  return `${WEEKDAYS[d.getUTCDay()]} ${d.getUTCDate()} ${MONTHS[d.getUTCMonth()]} ${d.getUTCFullYear()}`;
}
const describeEffect = (p) => (p === 0 ? 'no change expected' : `about ${Math.abs(p)}% ${p < 0 ? 'fewer' : 'more'} customers`);
const nextCode = (list, prefix) => prefix + pad(Math.max(0, ...list.map((x) => Number(String(x.id).replace(/\D/g, '') || 0))) + 1, 3);

/** What each calendar type overrides (PublicHoliday, SemesterPeriod, CampusEvent). */
const CAL_TYPES = {
  HOLIDAY: {
    label: 'Public holiday',
    defaultEffect: -40,
    appliesTo: () => true,
    reason: (e) => `${e.name} is a public holiday: many students go home or eat off campus.`,
  },
  TERM: {
    label: 'UM academic calendar',
    defaultEffect: -50,
    appliesTo: () => true,
    reason: (e) =>
      e.effect <= -50
        ? `${e.name}: most students are away from campus.`
        : e.effect < 0
          ? `${e.name}: fewer students are around, and many eat at odd hours.`
          : `${e.name}: more students than usual are on campus.`,
  },
  EVENT: {
    label: 'Campus event',
    defaultEffect: 25,
    appliesTo: (e, v) => e.place.toLowerCase() === WHOLE_CAMPUS.toLowerCase() || samePlace(e.place, v.location),
    reason: (e) => `${e.name} ${e.place === WHOLE_CAMPUS ? 'on campus' : 'at ' + e.place}${e.effect >= 0 ? ' brings extra people nearby.' : ' keeps people away.'}`,
  },
};

/** CalendarEntry.create: validates every field. */
function makeEntry(type, id, name, start, end, place, effect, source) {
  if (!name || !name.trim()) throw invalid('Please give the holiday or event a name.');
  if (!start || !end) throw invalid('Please give a start and an end date.');
  if (end < start) throw invalid(`The end date (${end}) is before the start date (${start}).`);
  if (dayNumber(end) > dayNumber(start) + 120) throw invalid('One calendar entry can last at most 120 days.');
  if (effect < MIN_EFFECT || effect > MAX_EFFECT) throw invalid(`Crowd effect must be between ${MIN_EFFECT}% and +${MAX_EFFECT}%.`);
  if (!CAL_TYPES[type]) throw invalid(`Calendar type must be HOLIDAY, TERM or EVENT, not '${type}'.`);
  const where = type === 'EVENT' && place && place.trim() ? place.trim() : WHOLE_CAMPUS;
  return { type, id, name: name.trim(), start, end, place: where, effect, source };
}

/** DataStore.addCalendarEntry: keeps the list sorted by start date. */
function addEntry(db, e) {
  if (db.calendar.length >= 300) throw invalid('Calendar storage is full (300).');
  let pos = db.calendar.length;
  while (pos > 0 && db.calendar[pos - 1].start > e.start) pos--;
  db.calendar.splice(pos, 0, e);
}

// Real dates: UM bachelor's degree academic calendar 2026/2027 and the JPM public holiday list 2027 (Kuala Lumpur).
// Effects are estimates the admin can change.
const CALENDAR_SEED = [
  ['TERM', 'Mid-Semester I Break', '2026-11-30', '2026-12-06', -50, UM_SRC],
  ['TERM', 'Hybrid classes before Christmas', '2026-12-24', '2026-12-24', -20, UM_SRC],
  ['TERM', 'Revision Week (Semester I)', '2027-01-18', '2027-01-24', -10, UM_SRC],
  ['TERM', 'Semester I Final Examination', '2027-01-25', '2027-02-04', -20, UM_SRC],
  ['TERM', 'Semester I Break', '2027-02-05', '2027-02-28', -70, UM_SRC],
  ['TERM', 'Hybrid classes for Hari Raya', '2027-03-01', '2027-03-12', -30, UM_SRC],
  ['TERM', 'Mid-Semester II Break', '2027-04-19', '2027-04-25', -50, UM_SRC],
  ['TERM', 'Revision Week (Semester II)', '2027-06-14', '2027-06-20', -10, UM_SRC],
  ['TERM', 'Semester II Final Examination', '2027-06-21', '2027-07-04', -20, UM_SRC],
  ['TERM', 'Semester II Break', '2027-07-05', '2027-07-25', -70, UM_SRC],
  ['TERM', 'Special Semester lectures', '2027-07-19', '2027-09-05', -60, UM_SRC],
  ['TERM', 'Special Semester Final Examination', '2027-09-06', '2027-09-12', -60, UM_SRC],
  ['TERM', 'Special Semester Break', '2027-09-13', '2027-09-19', -70, UM_SRC],
  ['EVENT', 'UM iFest 2027', '2027-06-08', '2027-06-11', 20, UM_SRC],
  ['HOLIDAY', 'Christmas Day', '2026-12-25', '2026-12-25', -40, UM_SRC],
  ['HOLIDAY', "New Year's Day", '2027-01-01', '2027-01-01', -40, JPM_SRC],
  ['HOLIDAY', 'Thaipusam', '2027-01-22', '2027-01-22', -40, JPM_SRC],
  ['HOLIDAY', 'Federal Territory Day', '2027-02-01', '2027-02-01', -40, JPM_SRC],
  ['HOLIDAY', 'Chinese New Year', '2027-02-06', '2027-02-07', -60, JPM_SRC],
  ['HOLIDAY', 'Nuzul Al-Quran', '2027-02-24', '2027-02-24', -40, JPM_SRC],
  ['HOLIDAY', 'Hari Raya Aidilfitri', '2027-03-10', '2027-03-11', -60, JPM_MOON],
  ['HOLIDAY', 'Labour Day', '2027-05-01', '2027-05-01', -40, JPM_SRC],
  ['HOLIDAY', 'Hari Raya Haji', '2027-05-17', '2027-05-17', -40, JPM_MOON],
  ['HOLIDAY', 'Wesak Day', '2027-05-20', '2027-05-20', -40, JPM_SRC],
  ['HOLIDAY', 'Awal Muharram', '2027-06-06', '2027-06-06', -40, JPM_SRC],
  ['HOLIDAY', "Agong's Birthday", '2027-06-07', '2027-06-07', -40, JPM_SRC],
  ['HOLIDAY', 'Maulidur Rasul', '2027-08-15', '2027-08-15', -40, JPM_SRC],
  ['HOLIDAY', 'National Day', '2027-08-31', '2027-08-31', -40, JPM_SRC],
  ['HOLIDAY', 'Malaysia Day', '2027-09-16', '2027-09-16', -40, JPM_SRC],
  ['HOLIDAY', 'Deepavali', '2027-10-28', '2027-10-28', -40, JPM_MOON],
  ['HOLIDAY', 'Christmas Day', '2027-12-25', '2027-12-25', -40, JPM_SRC],
];

function populateCalendar(db, now) {
  const add = (type, name, start, end, effect, source, place = WHOLE_CAMPUS) =>
    addEntry(db, makeEntry(type, nextCode(db.calendar, 'C'), name, start, end, place, effect, source));
  for (const row of CALENDAR_SEED) add(...row);
  const today = dayOf(now);
  add('EVENT', 'Sample: KK8 Food Karnival', plusDays(today, 2), plusDays(today, 2), 30, MADE_UP, 'KK8');
  add('EVENT', 'Sample: Inter-college futsal finals', plusDays(today, 3), plusDays(today, 3), 20, MADE_UP, 'KK12');
}

// vendor, name, type, usual portions, price, kg per portion, typical leftovers
const DISH_SEED = [
  ['V001', 'Nasi Campur (rice + 3 lauk)', 'COOKED', 60, 8.0, 0.45, 5],
  ['V001', 'Nasi Ayam Kunyit', 'COOKED', 35, 7.0, 0.4, 3],
  ['V001', 'Nasi Lemak Bungkus', 'COOKED', 40, 4.0, 0.35, 4],
  ['V002', 'Chicken Shawarma', 'COOKED', 40, 9.0, 0.3, 4],
  ['V002', 'Chicken Chop with Fries', 'COOKED', 30, 12.0, 0.45, 3],
  ['V002', 'Spaghetti Bolognese', 'COOKED', 25, 10.0, 0.4, 2],
  ['V003', 'Nasi Kukus Ayam Berempah', 'COOKED', 50, 8.5, 0.45, 5],
  ['V003', 'Nasi Goreng Kampung', 'COOKED', 35, 6.5, 0.4, 3],
  ['V004', 'Nasi Ayam (roasted chicken rice)', 'COOKED', 45, 7.5, 0.4, 4],
  ['V005', 'Kuih Box (6 pcs)', 'PACKAGED', 20, 5.0, 0.25, 4],
  ['V005', 'Wholemeal Bread Loaf', 'PACKAGED', 12, 5.5, 0.4, 2],
];

/**
 * Each stall's usual dishes, plus four weeks of leftover listings (8 to 26 days ago). In each one a student
 * collected 3 to 5 portions and the rest went in the bin; the planner learns from the unsold portions.
 */
function populateDishes(db, now) {
  const students = ['S001', 'S002', 'S003'];
  DISH_SEED.forEach(([vendorId, name, type, usual, price, weight, waste], k) => {
    const v = db.users.find((u) => u.role === 'VENDOR' && u.id === vendorId);
    if (!v) return;
    db.dishes.push({ id: nextCode(db.dishes, 'D'), vendorId, name, type, usual });
    for (let j = 0; j < 5; j++) {
      const daysAgo = 8 + (k % 3) + 4 * j;
      const wasted = Math.max(1, waste + ((j + k) % 3) - 1);
      const sold = 3 + ((j + 2 * k) % 3);
      const studentId = students[(5 * k + j) % 3];
      const hasStudent = db.users.some((u) => u.role === 'STUDENT' && u.id === studentId);
      const day = addDays(now, -daysAgo);
      const cooked = type === 'COOKED';
      const id = nextCode(db.items, 'F');
      db.items.push({
        type, id, vendorId, name, originalPrice: price, quantity: wasted, quantityListed: wasted + (hasStudent ? sold : 0), weightKg: weight,
        listedAt: cooked ? atTime(day, 16, 0) : atTime(addDays(day, -2), 9, 0), expiresAt: cooked ? atTime(day, 21, 0) : atTime(day, 23, 59),
        customDiscount: -1, status: 'ACTIVE', sharedBy: v.stall, place: v.location, photo: NONE, note: NONE, ownerKey: vendorId,
      });
      if (hasStudent) {
        db.reservations.push({
          id: nextCode(db.reservations, 'R'), itemId: id, studentId, vendorId, quantity: sold, unitPrice: Math.round(price * 50) / 100,
          originalUnitPrice: price, reservedAt: cooked ? atTime(day, 19, 30) : atTime(day, 18, 0), status: 'COLLECTED',
        });
      }
    }
  });
}

// ---------------- the backend ----------------

export function createDemoBackend() {
  let db;
  let loadedFromFiles = false;
  let loadMessage = '';
  const startedAt = nowMinute();
  const sessions = new Map();

  function save() {
    try {
      localStorage.setItem(STORE_KEY, JSON.stringify(db));
      return true;
    } catch {
      return false; // storage blocked or full: the demo still works until the tab closes
    }
  }

  function load() {
    try {
      const saved = JSON.parse(localStorage.getItem(STORE_KEY) || 'null');
      if (saved && Array.isArray(saved.users)) {
        db = saved;
        loadedFromFiles = true;
        loadMessage = `Loaded ${db.users.length} users, ${db.items.length} listings, ${db.reservations.length} reservations, ${db.calendar.length} calendar entries and ${db.dishes.length} dishes from this browser's saved demo data.`;
        return;
      }
    } catch {
      /* fall through to sample data */
    }
    db = sampleData(nowMinute());
    loadedFromFiles = false;
    loadMessage = 'First visit: sample data created in this browser.';
    try {
      localStorage.removeItem('foodsaver.demo.v1'); // the old login-based demo data
    } catch {
      /* ignore */
    }
    save();
  }
  load();

  // ----- lookups (DataStore) -----
  const findUser = (id) => db.users.find((u) => u.id.toLowerCase() === String(id).trim().toLowerCase()) || null;
  const findItemOrNull = (id) => db.items.find((i) => i.id.toLowerCase() === String(id).trim().toLowerCase()) || null;
  const findItem = (id) => {
    const item = findItemOrNull(id);
    if (!item) throw notFound(`No food item with ID '${id}' was found.`);
    return item;
  };
  const findReservation = (code) => {
    const r = db.reservations.find((x) => x.id.toLowerCase() === String(code).trim().toLowerCase());
    if (!r) throw notFound(`No reservation with ID '${code}' was found.`);
    return r;
  };
  const vendorOf = (id) => db.users.find((u) => u.role === 'VENDOR' && u.id === id) || null;
  const userName = (id) => findUser(id)?.name ?? `(unknown ${id})`;
  const numberPart = (id) => Number(String(id).replace(/\D/g, '') || 0);
  const nextId = (list, prefix) => prefix + pad(Math.max(0, ...list.map((x) => numberPart(x.id))) + 1, 3);
  const countPending = (studentId) => db.reservations.filter((r) => r.studentId === studentId && r.status === 'RESERVED').length;
  const countForItem = (itemId, pendingOnly) =>
    db.reservations.filter((r) => r.itemId === itemId && (!pendingOnly || r.status === 'RESERVED')).length;

  /** DataStore.search: keyword in the name, who shared it or the place; max 0 = free only; cheapest first. */
  function search(keyword, maxPrice, now, place = '') {
    const key = String(keyword || '').toLowerCase();
    return db.items
      .filter((item) => {
        if (!isAvailable(item, now) || priceOf(item, now) > maxPrice) return false;
        if (place && !samePlace(place, item.place)) return false;
        return !key || [item.name, item.sharedBy, item.place].some((t) => t.toLowerCase().includes(key));
      })
      .sort((a, b) => priceOf(a, now) - priceOf(b, now) || a.expiresAt - b.expiresAt);
  }
  const studentByDevice = (key) => db.users.find((u) => u.role === 'STUDENT' && u.deviceKey === key) || null;

  // ----- impact (ImpactStats.calculate) -----
  function stats(since, now, vendorId, studentId) {
    const s = { listings: 0, portionsListed: 0, portionsSaved: 0, portionsPending: 0, portionsWasted: 0, noShowPortions: 0, kgSaved: 0, co2Avoided: 0, moneySaved: 0, revenue: 0 };
    if (studentId == null) {
      for (const item of db.items) {
        if (item.listedAt < since || (vendorId != null && item.vendorId !== vendorId)) continue;
        s.listings++;
        s.portionsListed += item.quantityListed;
        if (item.status === 'ACTIVE' && isExpired(item, now)) s.portionsWasted += item.quantity;
      }
    }
    for (const r of db.reservations) {
      if (r.reservedAt < since || (vendorId != null && r.vendorId !== vendorId) || (studentId != null && r.studentId !== studentId)) continue;
      if (r.status === 'COLLECTED') {
        s.portionsSaved += r.quantity;
        s.moneySaved += r.quantity * (r.originalUnitPrice - r.unitPrice);
        s.revenue += r.quantity * r.unitPrice;
        const item = findItemOrNull(r.itemId);
        if (item) {
          const kg = r.quantity * item.weightKg;
          s.kgSaved += kg;
          s.co2Avoided += kg * RULES[item.type].carbon;
        }
      } else if (r.status === 'RESERVED') {
        s.portionsPending += r.quantity;
      } else if (r.status === 'NO_SHOW') {
        s.noShowPortions += r.quantity;
        s.portionsWasted += r.quantity;
      }
    }
    const total = s.portionsSaved + s.portionsWasted;
    s.rescueRate = total === 0 ? 0 : (100 * s.portionsSaved) / total;
    return s;
  }
  const round2 = (o) => {
    const out = {};
    for (const [k, v] of Object.entries(o)) out[k] = typeof v === 'number' ? Math.round(v * 100) / 100 : v;
    return out;
  };

  // ----- JSON shapes (same as ApiHandler.java) -----
  function itemJson(item, now, key) {
    const rule = RULES[item.type];
    const starts = rule.starts(item);
    const cur = currentStep(item, now);
    const next = nextStep(item, now);
    return {
      id: item.id, type: item.type, typeLabel: rule.label, name: item.name, vendorId: item.vendorId,
      fromStall: item.vendorId !== NONE, sharedBy: item.sharedBy, place: item.place, stallName: item.sharedBy, location: item.place,
      photo: item.photo === NONE ? null : item.photo, note: item.note === NONE ? null : item.note,
      mine: isOwnedBy(item, key), free: isFree(item),
      originalPrice: item.originalPrice, price: priceOf(item, now), discount: discountOf(item, now),
      ruleDiscount: rule.rule(item, now), customDiscount: item.customDiscount,
      quantity: item.quantity, quantityListed: item.quantityListed, weightKg: item.weightKg,
      listedAt: iso(item.listedAt), expiresAt: iso(item.expiresAt), minutesLeft: minutesBetween(now, item.expiresAt),
      status: displayStatus(item, now), available: isAvailable(item, now), carbonFactor: rule.carbon, handlingTip: rule.tip,
      pendingPickups: countForItem(item.id, true), reservations: countForItem(item.id, false),
      currentStep: cur, nextStep: next, minutesToNextStep: next < 0 ? -1 : minutesBetween(now, starts[next]),
      steps: rule.percents.map((p, i) => ({
        percent: p, startsAt: iso(starts[i]),
        price: priceAt(item, Math.min(MAX_DISCOUNT, Math.max(p, item.customDiscount))), reached: i <= cur,
      })),
    };
  }
  function reservationJson(r, now) {
    const item = findItemOrNull(r.itemId);
    return {
      code: r.id, itemId: r.itemId, itemName: item ? item.name : r.itemId, typeLabel: item ? RULES[item.type].label : '',
      studentId: r.studentId, studentName: userName(r.studentId), vendorId: r.vendorId,
      stallName: item ? item.sharedBy : r.vendorId, location: item ? item.place : '',
      photo: item && item.photo !== NONE ? item.photo : null, free: r.originalUnitPrice === 0, quantity: r.quantity,
      unitPrice: r.unitPrice, originalUnitPrice: r.originalUnitPrice,
      total: Math.round(r.quantity * r.unitPrice * 100) / 100,
      savings: Math.round(r.quantity * (r.originalUnitPrice - r.unitPrice) * 100) / 100,
      reservedAt: iso(r.reservedAt), status: r.status, collectBy: item ? iso(item.expiresAt) : null,
      minutesLeft: item ? minutesBetween(now, item.expiresAt) : 0, handlingTip: item ? RULES[item.type].tip : '',
    };
  }
  function userJson(u) {
    const base = { id: u.id, name: u.name, role: u.role };
    if (u.role === 'STUDENT') {
      return { ...base, noShows: u.noShows, noShowLimit: NO_SHOW_LIMIT, blocked: u.noShows >= NO_SHOW_LIMIT,
        pending: countPending(u.id), maxPending: MAX_PENDING, maxPortions: MAX_PORTIONS };
    }
    if (u.role === 'VENDOR') return { ...base, stallName: u.stall, location: u.location };
    return { ...base, vendors: db.users.filter((x) => x.role === 'VENDOR').length, students: db.users.filter((x) => x.role === 'STUDENT').length };
  }

  // ----- the .txt files, as FileManager.java would write them -----
  function userLine(u) {
    const extra = u.role === 'STUDENT' ? `${u.noShows}|${u.deviceKey || NONE}` : u.role === 'VENDOR' ? `${u.stall}|${u.location}` : '-|-';
    return `${u.role}|${u.id}|${u.name}|${u.pin}|${extra}`;
  }
  const itemLine = (i) =>
    [i.type, i.id, i.vendorId, i.name, javaDouble(i.originalPrice), i.quantity, i.quantityListed, javaDouble(i.weightKg),
      iso(i.listedAt), iso(i.expiresAt), i.customDiscount, i.status, i.sharedBy, i.place,
      i.photo.startsWith('data:') ? 'photos/(kept in this browser)' : i.photo, i.note, i.ownerKey].join('|');
  const resLine = (r) =>
    [r.id, r.itemId, r.studentId, r.vendorId, r.quantity, javaDouble(r.unitPrice), javaDouble(r.originalUnitPrice), iso(r.reservedAt), r.status].join('|');

  function fileJson(name, path, content) {
    return { name, path, exists: true, bytes: new Blob([content]).size, lines: (content.match(/\n/g) || []).length, modified: iso(nowMinute()) + ':00', content };
  }

  // ----- reports (ReportGenerator.java) -----
  function impactText(s) {
    return [
      `  Listings posted      : ${s.listings} (${s.portionsListed} portions)`,
      `  Portions rescued     : ${s.portionsSaved}`,
      `  Awaiting pickup      : ${s.portionsPending}`,
      `  Portions wasted      : ${s.portionsWasted} (incl. ${s.noShowPortions} no-show)`,
      `  Rescue rate          : ${s.rescueRate.toFixed(1)}%`,
      `  Food saved           : ${s.kgSaved.toFixed(2)} kg`,
      `  CO2 avoided          : ${s.co2Avoided.toFixed(2)} kg`,
      `  Students saved       : ${money(s.moneySaved)}`,
      `  Vendor income earned : ${money(s.revenue)} (instead of RM0 in the bin)`,
    ].join('\n') + '\n';
  }
  function vendorTable(since, now) {
    const short = (t, n) => (t.length <= n ? t : t.slice(0, n - 2) + '..');
    let out = `  ${'ID'.padEnd(5)} ${'Stall'.padEnd(24)} ${'Listed'.padStart(7)} ${'Rescued'.padStart(7)} ${'Wasted'.padStart(7)} ${'Income'.padStart(10)}\n`;
    for (const v of db.users.filter((u) => u.role === 'VENDOR')) {
      const s = stats(since, now, v.id, null);
      out += `  ${v.id.padEnd(5)} ${short(v.stall, 24).padEnd(24)} ${String(s.portionsListed).padStart(7)} ${String(s.portionsSaved).padStart(7)} ${String(s.portionsWasted).padStart(7)} ${money(s.revenue).padStart(10)}\n`;
    }
    return out;
  }
  function fallbackNarrative(s, days) {
    let t = `Headline: ${s.portionsSaved} meals rescued in the last ${days} day(s).\n`;
    t += `- ${s.kgSaved.toFixed(2)} kg of food kept out of the bin, avoiding about ${s.co2Avoided.toFixed(2)} kg of CO2.\n`;
    t += `- Students saved ${money(s.moneySaved)} and vendors earned ${money(s.revenue)} from food that would have been thrown away.\n`;
    t += `- Rescue rate: ${s.rescueRate.toFixed(1)}% of surplus portions were collected.\n`;
    if (s.noShowPortions > 0) t += `Suggestion: remind students to cancel instead of not showing up (${s.noShowPortions} no-show portions).\n`;
    t += 'Suggestion: stalls with many wasted portions should list leftovers earlier, when more students are around.\n';
    t += 'This supports UN SDG 12.3: halve food waste at the retail and consumer level.';
    return t;
  }
  function logFallback(userId) {
    const d = new Date();
    const stamp = `${d.getFullYear()}-${pad(d.getMonth() + 1)}-${pad(d.getDate())} ${pad(d.getHours())}:${pad(d.getMinutes())}:${pad(d.getSeconds())}`;
    db.aiLog += `[${stamp}] user=${userId} FALLBACK\nAI unavailable: ${AI_OFF}\n${'-'.repeat(60)}\n`;
  }

  // ----- the admin's session, this browser's device key, stalls (ApiHandler) -----
  const denied = (msg, status = 403) => new DemoError('AccessDeniedException', msg, status);
  function admin(token) {
    const id = sessions.get(token);
    const u = id ? findUser(id) : null;
    if (!u) throw denied('Please sign in as the campus office first (your session may have ended when the backend restarted).', 401);
    if (u.role !== 'ADMIN') throw denied('Only the campus office can do that.');
    return u;
  }
  function device(key) {
    if (!/^[A-Za-z0-9_-]{16,64}$/.test(String(key || ''))) {
      throw denied("This browser did not send its device key, so FoodSaver can't tell which food is yours. Reload the page and try again.");
    }
    return key;
  }
  function stallOf(p) {
    const id = require(p, 'stall', 'Stall');
    const v = vendorOf(String(id).toUpperCase());
    if (!v) throw notFound(`No stall with ID '${id}' was found.`);
    return v;
  }

  // ----- params (Params.java) -----
  const get = (p, n) => clean(p[n]);
  const require = (p, n, label) => {
    const v = get(p, n);
    if (!v) throw invalid(`${label} is missing.`);
    return v;
  };
  const int = (p, n, label) => {
    const v = require(p, n, label);
    if (!/^[-+]?\d+$/.test(v)) throw invalid(`${label} must be a whole number, not '${v}'.`);
    return parseInt(v, 10);
  };
  const num = (p, n, label) => {
    const v = require(p, n, label);
    const x = Number(v);
    if (!Number.isFinite(x) || /^\s*$/.test(v)) throw invalid(`${label} must be a number, not '${v}'.`);
    return x;
  };
  const date = (p, n, label) => {
    const v = require(p, n, label);
    const m = /^(\d{4})-(\d{2})-(\d{2})$/.exec(v);
    const d = m && new Date(+m[1], +m[2] - 1, +m[3]);
    if (!d || d.getMonth() !== +m[2] - 1) throw invalid(`${label} must be a date like 2026-12-05.`);
    return d.getTime();
  };
  /** FoodBoard.findOwned / findOwnedReservation */
  const ownItem = (key, id) => {
    const item = findItem(id);
    if (!isOwnedBy(item, key)) throw denied(`Only the phone or browser that shared ${item.name} can change it.`);
    return item;
  };
  const ownReservation = (key, code) => {
    const r = findReservation(code);
    const item = findItemOrNull(r.itemId);
    if (!item || !isOwnedBy(item, key)) throw denied('Only the phone or browser that shared this food can confirm its pickups.');
    return r;
  };
  const requirePending = (r) => {
    if (r.status !== 'RESERVED') throw invalid(`Reservation ${r.id} is already ${r.status}.`);
  };

  // ----- campus calendar + prep planner (DataStore calendar methods, PrepPlanner.java) -----
  const vendorList = () => db.users.filter((u) => u.role === 'VENDOR');
  const calendarBetween = (v, from, to) =>
    db.calendar.filter((e) => e.end >= from && e.start <= to && (!v || CAL_TYPES[e.type].appliesTo(e, v)));
  function combinedEffect(entries) {
    const factor = entries.reduce((f, e) => f * ((100 + e.effect) / 100), 1);
    return Math.max(MIN_EFFECT, Math.min(MAX_EFFECT, Math.round((factor - 1) * 100)));
  }
  function typicalWaste(v, dish, now) {
    const since = now - HISTORY_DAYS * 24 * 60 * MIN;
    let days = 0;
    let wasted = 0;
    for (const item of db.items) {
      if (item.vendorId !== v.id || item.name.toLowerCase() !== dish.name.toLowerCase()) continue;
      if (isExpired(item, now) && item.expiresAt > since && item.status === 'ACTIVE') {
        days++;
        wasted += item.quantity + db.reservations.filter((r) => r.itemId === item.id && r.status === 'NO_SHOW').reduce((n, r) => n + r.quantity, 0);
      }
    }
    return [days === 0 ? 0 : Math.round((wasted / days) * 10) / 10, days];
  }
  function plan(v, day) {
    const now = nowMinute();
    const entries = calendarBetween(v, day, day);
    const effect = combinedEffect(entries);
    const dishes = db.dishes
      .filter((d) => d.vendorId === v.id)
      .map((dish) => {
        const [waste, samples] = typicalWaste(v, dish, now);
        const expected = Math.max(0, dish.usual - waste);
        return { dish, waste, samples, suggested: Math.max(0, Math.round((expected * (100 + effect)) / 100)) };
      });
    const usualTotal = dishes.reduce((n, x) => n + x.dish.usual, 0);
    const suggestedTotal = dishes.reduce((n, x) => n + x.suggested, 0);
    return { day, entries, effect, dishes, usualTotal, suggestedTotal };
  }
  /** PrepPlan.toAdviceText: the offline advice. */
  function adviceText(p) {
    const dayText = dayLabelOf(p.day);
    let t = '';
    if (p.entries.length === 0) {
      t += `${dayText} looks like a normal day on campus. `;
    } else {
      for (const e of p.entries) t += CAL_TYPES[e.type].reason(e) + ' ';
      t += `${p.entries.length > 1 ? 'Together, expect ' : 'Expect '}${describeEffect(p.effect)} on ${dayText}. `;
    }
    if (p.dishes.length === 0) return (t + 'Add the dishes you cook most days to get portion suggestions.').trim();
    let big = 0;
    p.dishes.forEach((x, i) => {
      if (Math.abs(x.suggested - x.dish.usual) > Math.abs(p.dishes[big].suggested - p.dishes[big].dish.usual)) big = i;
    });
    const b = p.dishes[big];
    if (b.suggested === b.dish.usual) {
      t += 'Cook your usual amounts.';
    } else {
      t += `Cook about ${b.suggested} ${b.dish.name} instead of ${b.dish.usual}`;
      if (b.waste >= 1) t += ` (you usually throw away about ${Math.round(b.waste)})`;
      t += `. In total: ${p.suggestedTotal} portions instead of ${p.usualTotal}.`;
    }
    return t.trim();
  }
  function entryJson(e, today, withStalls) {
    const kind = CAL_TYPES[e.type];
    const j = {
      id: e.id, type: e.type, typeLabel: kind.label, name: e.name, start: e.start, end: e.end, place: e.place, effect: e.effect,
      effectText: describeEffect(e.effect), reason: kind.reason(e), source: e.source, past: e.end < today, daysAway: dayNumber(e.start) - dayNumber(today),
    };
    if (withStalls) j.stalls = vendorList().filter((v) => kind.appliesTo(e, v)).map((v) => v.stall);
    return j;
  }
  function planJson(p, v) {
    const today = dayOf(nowMinute());
    return {
      today, date: p.day, dayLabel: dayLabelOf(p.day), maxDate: plusDays(today, PLAN_AHEAD_DAYS - 1), effect: p.effect, effectText: describeEffect(p.effect),
      historyDays: HISTORY_DAYS, usualTotal: p.usualTotal, suggestedTotal: p.suggestedTotal, adviceText: adviceText(p),
      entries: p.entries.map((e) => entryJson(e, today)),
      upcoming: calendarBetween(v, today, plusDays(today, LOOK_AHEAD_DAYS)).map((e) => entryJson(e, today)),
      days: Array.from({ length: 7 }, (_, i) => {
        const day = plusDays(today, i);
        const on = calendarBetween(v, day, day);
        return { date: day, effect: combinedEffect(on), names: on.map((e) => e.name) };
      }),
      dishes: p.dishes.map((x) => ({
        id: x.dish.id, name: x.dish.name, type: x.dish.type, usual: x.dish.usual, typicalWaste: x.waste, wasteDays: x.samples,
        suggested: x.suggested, change: x.suggested - x.dish.usual,
      })),
    };
  }
  /** Vendor.checkPlanDay: today up to PLAN_AHEAD_DAYS - 1 days ahead. */
  function planDate(p) {
    const today = dayOf(nowMinute());
    if (!get(p, 'date')) return today;
    const day = dayOf(date(p, 'date', 'Day'));
    if (day < today) throw invalid(`You can only plan from today onwards, not ${day}.`);
    const last = plusDays(today, PLAN_AHEAD_DAYS - 1);
    if (day > last) throw invalid(`You can plan up to ${PLAN_AHEAD_DAYS} days ahead (until ${last}).`);
    return day;
  }
  const checkPortions = (n) => {
    if (n < 1 || n > MAX_DISH_PORTIONS) throw invalid(`Usual portions must be between 1 and ${MAX_DISH_PORTIONS}.`);
  };
  const ownDish = (v, id) => {
    const d = db.dishes.find((x) => x.id.toLowerCase() === String(id).trim().toLowerCase());
    if (!d) throw notFound(`No dish with ID '${id}' was found.`);
    if (d.vendorId !== v.id) throw notFound(`No dish ${d.id} at your stall.`);
    return d;
  };

  // ----- routes -----
  const routes = {
    'GET /api/status': () => {
      const now = nowMinute();
      return {
        app: 'FoodSaver UM', mode: 'demo', backend: 'Browser demo (copy of the Java rules)', serverTime: iso(now), startedAt: iso(startedAt),
        loadedFromFiles, loadMessage, aiConfigured: false, aiProblem: AI_OFF,
        counts: { users: db.users.length, items: db.items.length, reservations: db.reservations.length, available: search('', Infinity, now).length },
        rules: { maxPending: MAX_PENDING, maxPortions: MAX_PORTIONS, noShowLimit: NO_SHOW_LIMIT, maxDiscount: MAX_DISCOUNT },
      };
    },
    'POST /api/login': (p) => {
      const u = findUser(require(p, 'id', 'User ID'));
      const pin = require(p, 'pin', 'PIN');
      if (!u || pin === NONE || u.pin !== pin) throw invalid('Wrong user ID or PIN.');
      if (u.role !== 'ADMIN') throw denied("Students and stalls don't need to log in any more: just use the app. Only the campus office signs in here.");
      const token = Array.from(crypto.getRandomValues(new Uint8Array(18)), (b) => b.toString(16).padStart(2, '0')).join('');
      sessions.set(token, u.id);
      return { token, user: userJson(u) };
    },
    'POST /api/logout': (p, t) => {
      sessions.delete(t);
      return { ok: true };
    },
    'GET /api/me': (p, t) => ({ user: userJson(admin(t)) }),
    'GET /api/items': (p, t, key) => {
      const now = nowMinute();
      let max = Infinity;
      if (get(p, 'max')) {
        max = num(p, 'max', 'Max price');
        if (max < 0) throw invalid("Max price can't be below RM0.");
      }
      const items = search(get(p, 'q'), max, now, get(p, 'place'));
      return { serverTime: iso(now), count: items.length, items: items.map((i) => itemJson(i, now, key)) };
    },
    'GET /api/places': () => ({
      places: PLACES, stalls: vendorList().map((v) => ({ id: v.id, stallName: v.stall, location: v.location })),
      maxName: MAX_NAME, maxNote: MAX_NOTE, maxPhotoBytes: 3 * 1024 * 1024,
    }),
    'GET /api/stalls': () => ({ stalls: vendorList().map((v) => ({ id: v.id, stallName: v.stall, location: v.location })) }),
    'GET /api/impact': () => ({ stats: round2(stats(0, nowMinute(), null, null)) }),

    // ----- sharing food (FoodBoard.share) -----
    'POST /api/photos': (p, t, key) => {
      device(key);
      const data = String(p.data || '');
      if (!data) throw invalid('No photo was sent.');
      if (!/^data:image\/(jpeg|png|webp);base64,/.test(data)) throw invalid('That file is not a photo. Please choose a JPEG, PNG or WebP image.');
      if (data.length > MAX_PHOTO_CHARS) throw invalid('That photo is too big for the demo. Try a smaller one.');
      return { photo: data };
    },
    'POST /api/share': (p, t, key) => {
      device(key);
      const now = nowMinute();
      const type = require(p, 'type', 'Food type').toUpperCase();
      if (type !== 'COOKED' && type !== 'PACKAGED') throw invalid('Food type must be COOKED or PACKAGED.');
      const cooked = type === 'COOKED';
      const hours = cooked ? num(p, 'hours', 'Hours until pickup closes') : 0;
      const bestBefore = cooked ? null : date(p, 'bestBefore', 'Best-before date');
      const price = get(p, 'free') ? 0 : num(p, 'price', 'Normal price');
      const quantity = int(p, 'quantity', 'Portions');
      const weight = get(p, 'weight') ? num(p, 'weight', 'Weight per portion') : cooked ? 0.4 : 0.25;
      let vendorId = NONE;
      let sharedBy = get(p, 'sharedBy');
      let place = get(p, 'place');
      if (get(p, 'stall')) {
        const v = stallOf(p);
        vendorId = v.id;
        sharedBy = v.stall;
        place = v.location;
      }
      const name = get(p, 'name');
      const note = get(p, 'note');
      const photo = String(p.photo || '').trim() || NONE;
      if (!name) throw invalid("Please enter the food's name.");
      if (name.length > MAX_NAME) throw invalid(`The food's name can be at most ${MAX_NAME} characters.`);
      if (price !== 0 && (price < 0.5 || price > 100)) throw invalid('Normal price must be RM0 (free) or between RM0.50 and RM100.');
      if (quantity < 1 || quantity > 500) throw invalid('Portions must be between 1 and 500.');
      if (weight < 0.05 || weight > 3) throw invalid('Weight per portion must be between 0.05 and 3 kg.');
      if (!sharedBy || sharedBy === NONE) throw invalid('Please say who is sharing it: your name, your club or your stall.');
      if (sharedBy.length > MAX_NAME) throw invalid(`Who is sharing can be at most ${MAX_NAME} characters.`);
      if (!place || place === NONE) throw invalid('Please say where people can collect it, e.g. KK12 Cafeteria.');
      if (place.length > MAX_PLACE) throw invalid(`The place can be at most ${MAX_PLACE} characters.`);
      if (note.length > MAX_NOTE) throw invalid(`The note can be at most ${MAX_NOTE} characters.`);
      if (photo !== NONE && !photo.startsWith('data:image/') && !/^food\/[a-z0-9-]+\.jpg$/.test(photo)) {
        throw invalid(`The photo ${photo.slice(0, 40)} was not found. Please add the photo again.`);
      }
      let expiresAt;
      if (cooked) {
        if (hours < 0.5 || hours > 12) throw invalid('Pickup must close in 0.5 to 12 hours.');
        expiresAt = now + Math.round(hours * 60) * MIN;
      } else {
        if (bestBefore < startOfDay(now)) throw invalid('That food is already past its best-before date and cannot be listed.');
        expiresAt = atTime(bestBefore, 23, 59);
      }
      const item = {
        type, id: nextId(db.items, 'F'), vendorId, name, originalPrice: price, quantity, quantityListed: quantity, weightKg: weight,
        listedAt: now, expiresAt, customDiscount: -1, status: 'ACTIVE', sharedBy, place, photo, note: note || NONE, ownerKey: key,
      };
      db.items.push(item);
      if (!save()) {
        db.items.pop();
        throw invalid("This browser's storage is full, so the demo can't keep another photo. Reset the demo data on the About page, or share without a photo.");
      }
      return { item: itemJson(item, now, key) };
    },
    'GET /api/mine': (p, t, key) => {
      device(key);
      const now = nowMinute();
      const s = studentByDevice(key);
      const shared = db.items.filter((i) => isOwnedBy(i, key)).reverse();
      return {
        serverTime: iso(now),
        student: s ? userJson(s) : null,
        pickups: s ? db.reservations.filter((r) => r.studentId === s.id).reverse().map((r) => reservationJson(r, now)) : [],
        shared: shared.map((i) => ({
          item: itemJson(i, now, key),
          pickups: db.reservations.filter((r) => r.itemId === i.id).reverse().map((r) => reservationJson(r, now)),
        })),
        stats: s ? round2(stats(0, now, null, s.id)) : null,
      };
    },
    'POST /api/shared/quantity': (p, t, key) => {
      const now = nowMinute();
      const item = ownItem(device(key), require(p, 'itemId', 'Food ID'));
      const quantity = int(p, 'quantity', 'Portions left');
      if (item.status !== 'ACTIVE' || isExpired(item, now)) throw invalid('Only active, unexpired listings can be changed.');
      if (quantity < 0 || quantity > 500) throw invalid('Portions left must be between 0 and 500.');
      if (quantity > item.quantity) item.quantityListed += quantity - item.quantity;
      item.quantity = quantity;
      save();
      return { item: itemJson(item, now, key) };
    },
    'POST /api/shared/remove': (p, t, key) => {
      const item = ownItem(device(key), require(p, 'itemId', 'Food ID'));
      if (countForItem(item.id, true) > 0) throw invalid('People are still coming to collect this food. Mark their pickups as collected or no-show first.');
      const deleted = countForItem(item.id, false) === 0;
      if (deleted) db.items = db.items.filter((i) => i !== item);
      else item.status = 'REMOVED';
      save();
      return { itemId: item.id, deleted, message: deleted ? 'Deleted: nobody had reserved it.' : 'Taken off the board. It stays in the history so the reports remain correct.' };
    },
    'POST /api/shared/pickup': (p, t, key) => {
      const r = ownReservation(device(key), require(p, 'code', 'Pickup code'));
      requirePending(r);
      r.status = 'COLLECTED';
      save();
      return { reservation: reservationJson(r, nowMinute()) };
    },
    'POST /api/shared/no-show': (p, t, key) => {
      const r = ownReservation(device(key), require(p, 'code', 'Pickup code'));
      requirePending(r);
      r.status = 'NO_SHOW';
      const s = findUser(r.studentId);
      if (s && s.role === 'STUDENT') s.noShows++;
      save();
      return { reservation: reservationJson(r, nowMinute()), student: s ? userJson(s) : null };
    },
    'POST /api/shared/ai-discount': (p, t, key) => {
      const now = nowMinute();
      const item = ownItem(device(key), require(p, 'itemId', 'Food ID'));
      if (!isAvailable(item, now)) throw invalid('That listing is not available any more.');
      if (isFree(item)) throw invalid(`${item.name} is already free.`);
      const rule = RULES[item.type].rule(item, now);
      const minutes = minutesBetween(now, item.expiresAt);
      let suggested = rule;
      if (item.quantity > 10 && minutes < 120) suggested = Math.min(MAX_DISCOUNT, rule + 10);
      logFallback(item.vendorId !== NONE ? item.vendorId : 'guest');
      save();
      const current = discountOf(item, now);
      const newPrice = priceAt(item, suggested);
      return {
        feature: 'DISCOUNT', summary: `Suggested discount: ${suggested}% -> ${money(newPrice)}`, source: 'Offline fallback', fromAI: false,
        fallbackReason: AI_OFF, itemId: item.id, suggested,
        reason: 'Rule-based: based on time left' + (suggested > rule ? ' plus a large surplus.' : '.'),
        ruleDiscount: rule, currentDiscount: current, currentPrice: priceOf(item, now), newPrice, deeper: suggested > current,
      };
    },
    'POST /api/shared/apply-discount': (p, t, key) => {
      const now = nowMinute();
      const item = ownItem(device(key), require(p, 'itemId', 'Food ID'));
      const percent = int(p, 'percent', 'Discount');
      if (!isAvailable(item, now)) throw invalid('That listing is not available any more.');
      if (isFree(item)) throw invalid(`${item.name} is free, so there is no price to discount.`);
      const current = discountOf(item, now);
      if (percent <= current) throw invalid(`${percent}% is not deeper than the current ${current}%, so the price stays as it is.`);
      if (percent < 0 || percent > MAX_DISCOUNT) throw invalid(`Discount must be between 0 and ${MAX_DISCOUNT}%.`);
      item.customDiscount = percent;
      save();
      return { item: itemJson(item, now, key) };
    },

    // ----- reserving (FoodSaverApp.reserveForDevice + Student.reserve) -----
    'POST /api/reserve': (p, t, key) => {
      device(key);
      const now = nowMinute();
      const name = get(p, 'name');
      if (name.length > 40) throw invalid('Your name can be at most 40 characters.');
      let s = studentByDevice(key);
      const isNew = !s;
      if (isNew) {
        if (!name) throw invalid('Please enter your name, so the person sharing the food knows who is coming.');
        s = { role: 'STUDENT', id: nextId(db.users.filter((x) => x.id.startsWith('S')), 'S'), name, pin: NONE, noShows: 0, deviceKey: key };
        db.users.push(s);
      } else if (name && name !== s.name) {
        s.name = name;
      }
      try {
        if (s.noShows >= NO_SHOW_LIMIT) throw invalid(`You have ${s.noShows} no-shows and are blocked from reserving. Please contact the campus office.`);
        if (countPending(s.id) >= MAX_PENDING) throw invalid(`You already have ${MAX_PENDING} pending reservations. Collect or cancel one first.`);
        const portions = int(p, 'portions', 'Portions');
        if (portions < 1 || portions > MAX_PORTIONS) throw invalid(`You can reserve 1 to ${MAX_PORTIONS} portions at a time.`);
        const item = findItem(require(p, 'itemId', 'Food ID'));
        if (isOwnedBy(item, key)) throw invalid(`You shared ${item.name} yourself, so you can't reserve it.`);
        const price = priceOf(item, now);
        if (!isAvailable(item, now)) throw invalid(`${item.name} is no longer available.`);
        if (portions > item.quantity) {
          throw new DemoError('InsufficientStockException', `Only ${item.quantity} portion(s) of ${item.name} left, but you asked for ${portions}.`, 409);
        }
        item.quantity -= portions;
        const r = { id: nextId(db.reservations, 'R'), itemId: item.id, studentId: s.id, vendorId: item.vendorId, quantity: portions,
          unitPrice: price, originalUnitPrice: item.originalPrice, reservedAt: now, status: 'RESERVED' };
        db.reservations.push(r);
        save();
        return { reservation: reservationJson(r, now), student: userJson(s) };
      } catch (e) {
        if (isNew) db.users = db.users.filter((u) => u !== s); // nothing reserved: forget this browser again
        throw e;
      }
    },
    'POST /api/cancel': (p, t, key) => {
      const s = studentByDevice(device(key));
      if (!s) throw denied('This browser has not reserved anything yet.');
      const now = nowMinute();
      const r = findReservation(require(p, 'code', 'Pickup code'));
      if (r.studentId !== s.id) throw invalid('That reservation is not yours.');
      requirePending(r);
      r.status = 'CANCELLED';
      const item = findItemOrNull(r.itemId);
      if (item && item.status === 'ACTIVE' && !isExpired(item, now)) item.quantity += r.quantity;
      save();
      return { reservation: reservationJson(r, now) };
    },
    'POST /api/ai-meal': (p, t, key) => {
      const s = key ? studentByDevice(key) : null;
      const budget = num(p, 'budget', 'Budget');
      if (budget < 1 || budget > 100) throw invalid('Budget must be between RM1 and RM100.');
      const now = nowMinute();
      const affordable = search('', budget, now);
      const picks = [];
      let reason = null;
      if (affordable.length > 0) {
        logFallback(s ? s.id : 'guest');
        reason = AI_OFF;
        let left = budget;
        for (const item of affordable) {
          const price = priceOf(item, now);
          if (price <= left) {
            picks.push(item);
            left -= price;
          }
        }
        save();
      }
      const total = picks.reduce((sum, i) => sum + priceOf(i, now), 0);
      const summary = picks.length === 0 ? `Nothing available within ${money(budget)} right now.`
        : `${picks.length} item(s) for ${money(total)}, ${money(budget - total)} left of ${money(budget)}.`;
      return {
        feature: 'MEAL', summary, source: 'Offline fallback', fromAI: false, fallbackReason: reason,
        budget, total: Math.round(total * 100) / 100, left: Math.round((budget - total) * 100) / 100, aiText: null,
        picks: picks.map((i) => itemJson(i, now, key)),
      };
    },

    // ----- stalls: plan ahead (any stall, no login) -----
    'GET /api/stalls/plan': (p) => {
      const v = stallOf(p);
      return planJson(plan(v, planDate(p)), v);
    },
    'POST /api/stalls/plan-ai': (p) => {
      const v = stallOf(p);
      const pl = plan(v, planDate(p));
      logFallback(v.id);
      save();
      return {
        feature: 'PREP', summary: `Plan for ${dayLabelOf(pl.day)}: cook ${pl.suggestedTotal} portions instead of ${pl.usualTotal}.`,
        source: 'Offline fallback', fromAI: false, fallbackReason: AI_OFF, text: adviceText(pl), plan: planJson(pl, v),
      };
    },
    'GET /api/stalls/heads-up': (p) => {
      const v = stallOf(p);
      const today = dayOf(nowMinute());
      return { today, entries: calendarBetween(v, today, plusDays(today, 3)).map((e) => entryJson(e, today)) };
    },
    'POST /api/stalls/dishes': (p) => {
      const v = stallOf(p);
      const name = get(p, 'name');
      const type = require(p, 'type', 'Dish type').toUpperCase();
      const usual = int(p, 'usual', 'Usual portions');
      if (!name) throw invalid("Please enter the dish's name.");
      if (type !== 'COOKED' && type !== 'PACKAGED') throw invalid('Dish type must be COOKED or PACKAGED.');
      checkPortions(usual);
      if (db.dishes.length >= 300) throw invalid('Dish storage is full (300).');
      const dup = db.dishes.find((d) => d.vendorId === v.id && d.name.toLowerCase() === name.toLowerCase());
      if (dup) throw invalid(`You already have a dish called ${dup.name}.`);
      const dish = { id: nextCode(db.dishes, 'D'), vendorId: v.id, name, type, usual };
      db.dishes.push(dish);
      save();
      return { id: dish.id, name: dish.name };
    },
    'POST /api/stalls/dishes/update': (p) => {
      const v = stallOf(p);
      const id = require(p, 'dishId', 'Dish ID');
      const usual = int(p, 'usual', 'Usual portions');
      const dish = ownDish(v, id);
      checkPortions(usual);
      dish.usual = usual;
      save();
      return { id: dish.id, usual: dish.usual };
    },
    'POST /api/stalls/dishes/remove': (p) => {
      const v = stallOf(p);
      const dish = ownDish(v, require(p, 'dishId', 'Dish ID'));
      db.dishes = db.dishes.filter((d) => d !== dish);
      save();
      return { ok: true };
    },

    // ----- admin -----
    'GET /api/admin/vendors': (p, t) => {
      admin(t);
      const now = nowMinute();
      return {
        vendors: db.users.filter((u) => u.role === 'VENDOR').map((v) => {
          const items = db.items.filter((i) => i.vendorId === v.id);
          return { id: v.id, owner: v.name, stallName: v.stall, location: v.location, listings: items.length,
            live: items.filter((i) => isAvailable(i, now)).length, stats: round2(stats(0, now, v.id, null)) };
        }),
      };
    },
    'POST /api/admin/vendors': (p, t) => {
      admin(t);
      const name = get(p, 'name');
      const stall = get(p, 'stall');
      const location = get(p, 'location');
      const pin = get(p, 'pin');
      if (!name || !stall || !location) throw invalid('Owner name, stall name and location are all needed.');
      if (stall.length > MAX_NAME || location.length > MAX_PLACE) {
        throw invalid(`Stall names can be at most ${MAX_NAME} characters and locations at most ${MAX_PLACE}.`);
      }
      if (!/^\d{4}$/.test(pin)) throw invalid('PIN must be exactly 4 digits.');
      const v = { role: 'VENDOR', id: nextId(db.users.filter((x) => x.id.startsWith('V')), 'V'), name, pin, stall, location };
      db.users.push(v);
      save();
      return { user: userJson(v) };
    },
    'GET /api/admin/items': (p, t) => {
      admin(t);
      const now = nowMinute();
      return { serverTime: iso(now), items: [...db.items].reverse().map((i) => itemJson(i, now, null)) };
    },
    'GET /api/admin/students': (p, t) => {
      admin(t);
      return { students: db.users.filter((u) => u.role === 'STUDENT').map(userJson) };
    },
    'POST /api/admin/unblock': (p, t) => {
      admin(t);
      const id = require(p, 'studentId', 'Student ID');
      const s = findUser(id);
      if (!s || s.role !== 'STUDENT') throw notFound(`No student with ID '${id}' was found.`);
      s.noShows = 0;
      save();
      return { user: userJson(s) };
    },
    'GET /api/admin/impact': (p, t) => {
      admin(t);
      const days = get(p, 'days') ? int(p, 'days', 'Days') : 7;
      if (days < 1 || days > 365) throw invalid('Report period must be 1 to 365 days.');
      const now = nowMinute();
      const since = now - days * 24 * 60 * MIN;
      return {
        days, since: iso(since), serverTime: iso(now), stats: round2(stats(since, now, null, null)),
        vendors: db.users.filter((u) => u.role === 'VENDOR').map((v) => ({ id: v.id, stallName: v.stall, location: v.location, stats: round2(stats(since, now, v.id, null)) })),
      };
    },
    'POST /api/admin/report': (p, t) => {
      const a = admin(t);
      const days = int(p, 'days', 'Days');
      if (days < 1 || days > 365) throw invalid('Report period must be 1 to 365 days.');
      const now = nowMinute();
      const since = now - days * 24 * 60 * MIN;
      const s = stats(since, now, null, null);
      const body = impactText(s) + '\n' + vendorTable(since, now);
      const narrative = fallbackNarrative(s, days);
      logFallback(a.id);
      const line = '='.repeat(70);
      const fullText = `${line}\nFOODSAVER UM - FOOD WASTE REPORT - LAST ${days} DAY(S)\nGenerated: ${showTime(now)}\n${line}\n\n${body}\nSummary (template, AI unavailable):\n${narrative}\n${line}\n`;
      const d = new Date();
      const name = `waste_report_${d.getFullYear()}${pad(d.getMonth() + 1)}${pad(d.getDate())}_${pad(d.getHours())}${pad(d.getMinutes())}${pad(d.getSeconds())}.txt`;
      db.reports.unshift({ name, content: fullText });
      db.reports = db.reports.slice(0, 20);
      save();
      return {
        feature: 'REPORT', summary: `Waste report for the last ${days} day(s), saved to reports/${name}`, source: 'Offline fallback', fromAI: false,
        fallbackReason: AI_OFF, days, narrative, fullText, savedPath: `reports/${name}`, stats: round2(s),
      };
    },
    'GET /api/admin/calendar': (p, t) => {
      admin(t);
      const today = dayOf(nowMinute());
      return { today, stallCount: vendorList().length, entries: db.calendar.map((e) => entryJson(e, today, true)) };
    },
    'POST /api/admin/calendar': (p, t) => {
      const a = admin(t);
      const start = dayOf(date(p, 'start', 'Start date'));
      const end = get(p, 'end') ? dayOf(date(p, 'end', 'End date')) : start;
      const effect = get(p, 'effect') ? int(p, 'effect', 'Crowd effect') : null;
      const type = require(p, 'type', 'Type').toUpperCase();
      const name = get(p, 'name');
      const place = get(p, 'place');
      const crowd = effect ?? CAL_TYPES[makeEntry(type, '-', name, start, end, place, 0, '').type].defaultEffect;
      const e = makeEntry(type, nextCode(db.calendar, 'C'), name, start, end, place, crowd, `Added by ${a.name}`);
      addEntry(db, e);
      save();
      return { entry: entryJson(e, dayOf(nowMinute()), true) };
    },
    'POST /api/admin/calendar/remove': (p, t) => {
      admin(t);
      const id = require(p, 'entryId', 'Calendar entry ID');
      const i = db.calendar.findIndex((e) => e.id.toLowerCase() === id.toLowerCase());
      if (i < 0) throw notFound(`No calendar entry with ID '${id}' was found.`);
      const [removed] = db.calendar.splice(i, 1);
      save();
      return { removed: removed.name };
    },
    'POST /api/admin/reset': (p, t) => {
      admin(t);
      const keep = { aiLog: db.aiLog, reports: db.reports }; // like Java: only the data/ files are replaced
      db = { ...sampleData(nowMinute()), ...keep }; // photos people added live inside the items, so they go too
      loadedFromFiles = false;
      loadMessage = 'Reset: created fresh sample data in this browser.';
      save();
      return { message: loadMessage };
    },
    'GET /api/admin/files': (p, t) => {
      admin(t);
      const users = '# FoodSaver UM data file - format: ROLE|id|name|pin|field1|field2  (STUDENT: noShows|deviceKey   VENDOR: stallName|location   ADMIN: -|-; pin - = no login)\n' + db.users.map(userLine).join('\n') + '\n';
      const items = '# FoodSaver UM data file - format: TYPE|id|vendorId(-=student or club)|name|originalPrice(0=free)|quantity|quantityListed|weightKg|listedAt|expiresAt|customDiscount(-1=none)|status|sharedBy|place|photo|note|ownerKey\n' + db.items.map(itemLine).join('\n') + '\n';
      const res = '# FoodSaver UM data file - format: id|itemId|studentId|vendorId|quantity|unitPrice|originalUnitPrice|reservedAt|status\n' + db.reservations.map(resLine).join('\n') + '\n';
      const cal = '# FoodSaver UM data file - format: TYPE|id|startDate|endDate|name|place|effectPercent|source  (TYPE: HOLIDAY, TERM = UM semester dates, EVENT; effect -40 = about 40% fewer customers)\n'
        + db.calendar.map((e) => [e.type, e.id, e.start, e.end, e.name, e.place, e.effect, e.source].join('|') + '\n').join('');
      const dishes = '# FoodSaver UM data file - format: id|vendorId|name|TYPE|usualPortions  (TYPE: COOKED or PACKAGED)\n'
        + db.dishes.map((d) => [d.id, d.vendorId, d.name, d.type, d.usual].join('|') + '\n').join('');
      return {
        workingDir: "This browser's localStorage (demo mode)", loadedFromFiles, loadMessage, startedAt: iso(startedAt), configExists: false,
        dataFiles: [fileJson('users.txt', 'data/users.txt', users), fileJson('items.txt', 'data/items.txt', items), fileJson('reservations.txt', 'data/reservations.txt', res),
          fileJson('calendar.txt', 'data/calendar.txt', cal), fileJson('dishes.txt', 'data/dishes.txt', dishes)],
        aiLog: db.aiLog ? fileJson('ai_log.txt', 'ai_log.txt', db.aiLog) : { name: 'ai_log.txt', path: 'ai_log.txt', exists: false, bytes: 0, lines: 0, modified: null, content: '' },
        reports: db.reports.map((r) => fileJson(r.name, 'reports/' + r.name, r.content)),
      };
    },
  };

  return {
    handle(method, path, params, token, deviceKey) {
      const route = routes[`${method} ${path}`];
      try {
        if (!route) throw notFound(`There is no ${method} ${path} in the FoodSaver API.`);
        return { status: 200, body: route(params || {}, token, deviceKey || null) };
      } catch (e) {
        if (e instanceof DemoError) return { status: e.status, body: { error: e.message, exception: e.exception } };
        console.error(e);
        return { status: 500, body: { error: 'The demo backend hit an unexpected problem: ' + e.message, exception: 'ServerError' } };
      }
    },
    reset() {
      try {
        localStorage.removeItem(STORE_KEY);
      } catch {
        /* ignore */
      }
      sessions.clear();
      load();
    },
  };
}
