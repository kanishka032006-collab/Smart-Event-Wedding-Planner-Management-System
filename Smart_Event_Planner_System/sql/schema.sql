-- Reference copy of the schema. The application runs this automatically; no manual step is needed.
PRAGMA foreign_keys = ON;

CREATE TABLE IF NOT EXISTS customers (
    id      INTEGER PRIMARY KEY AUTOINCREMENT,
    name    TEXT NOT NULL,
    phone   TEXT NOT NULL UNIQUE,
    email   TEXT NOT NULL DEFAULT '',
    address TEXT NOT NULL DEFAULT ''
);

CREATE TABLE IF NOT EXISTS events (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    name       TEXT NOT NULL COLLATE NOCASE,
    type       TEXT NOT NULL CHECK (type IN ('WEDDING','BIRTHDAY','CORPORATE','OTHER')),
    event_date TEXT NOT NULL,
    location   TEXT NOT NULL,
    UNIQUE (name, event_date)
);

CREATE TABLE IF NOT EXISTS venues (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    name     TEXT NOT NULL COLLATE NOCASE,
    location TEXT NOT NULL COLLATE NOCASE,
    capacity INTEGER NOT NULL CHECK (capacity > 0),
    charge   INTEGER NOT NULL CHECK (charge >= 0),
    UNIQUE (name, location)
);

CREATE TABLE IF NOT EXISTS services (
    id       INTEGER PRIMARY KEY AUTOINCREMENT,
    name     TEXT NOT NULL UNIQUE COLLATE NOCASE,
    category TEXT NOT NULL,
    price    INTEGER NOT NULL CHECK (price >= 0)
);

CREATE TABLE IF NOT EXISTS event_bookings (
    id             INTEGER PRIMARY KEY AUTOINCREMENT,
    booking_code   TEXT NOT NULL UNIQUE,
    customer_id    INTEGER NOT NULL REFERENCES customers(id),
    event_id       INTEGER NOT NULL REFERENCES events(id),
    venue_id       INTEGER NOT NULL REFERENCES venues(id),
    event_date     TEXT NOT NULL,
    guests         INTEGER NOT NULL CHECK (guests > 0),
    venue_charge   INTEGER NOT NULL CHECK (venue_charge >= 0),
    services_total INTEGER NOT NULL CHECK (services_total >= 0),
    discount_pct   REAL NOT NULL DEFAULT 0 CHECK (discount_pct BETWEEN 0 AND 100),
    total          INTEGER NOT NULL CHECK (total >= 0),
    budget         INTEGER NOT NULL CHECK (budget >= 0),
    status         TEXT NOT NULL DEFAULT 'BOOKED' CHECK (status IN ('BOOKED','COMPLETED','CANCELLED'))
);

CREATE UNIQUE INDEX IF NOT EXISTS ux_venue_date ON event_bookings(venue_id, event_date) WHERE status <> 'CANCELLED';

CREATE UNIQUE INDEX IF NOT EXISTS ux_event_active ON event_bookings(event_id) WHERE status <> 'CANCELLED';

CREATE TABLE IF NOT EXISTS booking_services (
    booking_id INTEGER NOT NULL REFERENCES event_bookings(id) ON DELETE CASCADE,
    service_id INTEGER NOT NULL REFERENCES services(id),
    quantity   INTEGER NOT NULL CHECK (quantity > 0),
    unit_price INTEGER NOT NULL CHECK (unit_price >= 0),
    PRIMARY KEY (booking_id, service_id)
);

CREATE TABLE IF NOT EXISTS payments (
    id         INTEGER PRIMARY KEY AUTOINCREMENT,
    receipt_no TEXT NOT NULL UNIQUE,
    booking_id INTEGER NOT NULL REFERENCES event_bookings(id),
    amount     INTEGER NOT NULL CHECK (amount > 0),
    type       TEXT NOT NULL CHECK (type IN ('ADVANCE','INSTALLMENT','FINAL')),
    method     TEXT NOT NULL,
    paid_on    TEXT NOT NULL
);
