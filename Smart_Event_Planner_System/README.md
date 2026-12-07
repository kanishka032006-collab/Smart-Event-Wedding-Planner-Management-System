# Smart Event & Wedding Planner Management System

A menu-driven Java console application for planning weddings, birthdays, corporate and other events.
It manages customers, events, venues, services, bookings, budgets, payments and reports, and stores
everything in a SQLite database (`event_planner.db`).

## Quick start (Windows)

1. Install JDK 17 or later and check that `javac -version` works in CMD.
2. Unzip the project and open CMD in the `Smart_Event_Planner_System` folder.
3. Run `run.bat`. The first run downloads the JDBC libraries (needs internet), compiles and starts the app.

## Features

- Events: create, view, update, delete, search by ID or name; types Wedding, Birthday, Corporate, Other.
- Customers: register, view, update, search by ID or phone, booking history.
- Venues: add, update, delete, capacity, daily charge, availability by date.
- Services: Catering, Photography, Videography, Decoration, Music and DJ, Lighting, Transportation, Other.
- Bookings: multiple services with quantities, automatic costing, unique booking ID, cancel and complete.
- Budget: set budget, compare with cost, remaining budget, percentage discount.
- Payments: advance and later payments, receipts, history, pending balance, status.
- Reports: all, upcoming and completed events, venue history, popular services, revenue, pending payments.
- Safety: input validation, duplicate prevention, no double booking, PreparedStatement, foreign keys, transactions.

## Technologies

Java 17+, SQLite, JDBC (Xerial `sqlite-jdbc`), SLF4J (required by the driver), Windows batch scripts.

## Software requirements

- Windows 10 or later (for `curl`, used by `setup_jdbc.bat`)
- JDK 17 or later, with `bin` on `PATH`
- Internet access once, to download three JAR files
- CMD or the VS Code terminal

## Folder structure

```
Smart_Event_Planner_System/
|-- src/
|   |-- Main.java                 menus and screens
|   |-- ConsoleUI.java            input validation, tables, currency
|   |-- ValidationException.java  user-facing errors
|   |-- DatabaseConnection.java   connection, schema, transactions
|   |-- EventPlannerService.java  business rules
|   |-- Customer.java   CustomerDAO.java
|   |-- Event.java      EventDAO.java
|   |-- Venue.java      VenueDAO.java
|   |-- Service.java    ServiceDAO.java
|   |-- Booking.java    BookingDAO.java
|   `-- Payment.java    PaymentDAO.java
|-- lib/                JDBC JARs (filled by setup_jdbc.bat)
|-- sql/schema.sql      reference copy of the table definitions
|-- docs/sample_output.txt
|-- setup_jdbc.bat
|-- compile.bat
|-- run.bat
|-- pom.xml             optional, for Maven or IDE users
`-- README.md
```

`out/` and `event_planner.db` are created when you compile and run.

## Database tables

Money is stored as whole paise (Rs. 1 = 100) to avoid rounding errors. Dates are `YYYY-MM-DD`.

| Table | Columns | Rules |
|---|---|---|
| customers | id, name, phone, email, address | phone unique |
| events | id, name, type, event_date, location | name + date unique |
| venues | id, name, location, capacity, charge | name + location unique, capacity > 0 |
| services | id, name, category, price | name unique, price >= 0 |
| event_bookings | id, booking_code, customer_id, event_id, venue_id, event_date, guests, venue_charge, services_total, discount_pct, total, budget, status | foreign keys; one active booking per venue per date and per event |
| booking_services | booking_id, service_id, quantity, unit_price | price captured at booking time |
| payments | id, receipt_no, booking_id, amount, type, method, paid_on | amount > 0, receipt unique |

The database is created automatically on first start, with seven sample services. Their prices are
examples only; change them under Service Management.

## JDBC setup

Run `setup_jdbc.bat`. It downloads these files into `lib\`:

| File | Manual download |
|---|---|
| sqlite-jdbc-3.46.1.3.jar | https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.46.1.3/sqlite-jdbc-3.46.1.3.jar |
| slf4j-api-2.0.13.jar | https://repo1.maven.org/maven2/org/slf4j/slf4j-api/2.0.13/slf4j-api-2.0.13.jar |
| slf4j-nop-2.0.13.jar | https://repo1.maven.org/maven2/org/slf4j/slf4j-nop/2.0.13/slf4j-nop-2.0.13.jar |

If the script is blocked (proxy or no `curl`), download them in a browser and copy them into `lib\`.

## Compile and run

Using the scripts:

```
compile.bat
run.bat
```

By hand in CMD, from the project folder:

```
setup_jdbc.bat
if not exist out mkdir out
javac -encoding UTF-8 -d out src\*.java
java -cp "out;lib\*" Main
```

In the VS Code PowerShell terminal use `.\run.bat`. To use a different database file:
`java -cp "out;lib\*" Main test.db`. On Linux or macOS use `java -cp "out:lib/*" Main`.

## How to use the menus

Type the number of an option and press Enter. `0` goes back (or exits from the main menu).
At most prompts, typing `cancel` abandons the operation; at y/n questions answer `n`.
When updating, press Enter to keep the value shown in `[brackets]`.
"Booking number or code" accepts `1` or `BK-20270213-0001`.

Suggested first-time order: add venues, register a customer, create an event, then book it.

### 1. Event Management
| Option | What to do |
|---|---|
| 1 Create event | Enter name, pick type, enter a date (today or later) and a location (`TBD` is fine; booking replaces it with the venue). |
| 2 View all events | Lists events by date. |
| 3 Update event | Enter the ID, then new values. A booked event can move date only if its venue is free; its location is fixed by the venue. |
| 4 Delete event | Enter the ID and confirm. Events with booking history cannot be deleted. |
| 5 Search by ID | Enter the event ID. |
| 6 Search by name | Enter part of the name (not case sensitive). |

### 2. Customer Management
| Option | What to do |
|---|---|
| 1 Register customer | Name and phone (7-15 digits) are required; email and address are optional. |
| 2 View all customers | Lists everyone. |
| 3 Update customer | Enter the ID, then new values. |
| 4 Search by ID | Enter the customer ID. |
| 5 Search by phone | Enter the exact phone number. |
| 6 Booking history | Enter the customer ID to see all their bookings, including cancelled ones. |

### 3. Venue Management
| Option | What to do |
|---|---|
| 1 Add venue | Name, location, capacity and charge per day. |
| 2 View all venues | Lists venues. |
| 3 Available venues on a date | Enter a date to see unbooked venues. |
| 4 Update venue / set capacity | Capacity cannot drop below the guests of an active booking. |
| 5 Delete venue | Only venues with no booking history can be deleted. |
| 6 Check venue availability | Enter venue ID and date. |

### 4. Service Management
| Option | What to do |
|---|---|
| 1 Add service | Name, category number and price per unit. |
| 2 View all services | Lists services and prices. |
| 3 Update service | Price changes apply to new bookings only. |
| 4 Delete service | Services used by any booking cannot be deleted. |

### 5. Event Booking
| Option | What to do |
|---|---|
| 1 New booking | Pick customer and event, date, venue and guest count. Add service IDs with quantities (for catering priced per plate, quantity = plates), enter `0` to finish, then budget and discount. Review and confirm. |
| 2 View booking details | Full details, services, costs, budget and payment status. |
| 3 View all bookings | One line per booking. |
| 4 Mark booking completed | Allowed on or after the event date. |
| 5 Cancel booking | Frees the venue date. Payments stay on record; refunds are handled outside the system. |

### 6. Budget Management
| Option | What to do |
|---|---|
| 1 Set customer event budget | Enter booking, then the new budget. |
| 2 Compare cost with budget | Shows estimated cost, remaining budget or the amount over. |
| 3 Apply discount | 0 to 100 percent of venue plus services. The new total cannot be below what is already paid. |

Going over budget gives a warning but does not block the booking.

### 7. Payment Management
| Option | What to do |
|---|---|
| 1 Record advance payment | First payment on a booking. |
| 2 Record remaining / part payment | Later payments. Overpayment is rejected. |
| 3 Pending balance and status | UNPAID, PARTIAL or PAID, with the balance. |
| 4 Payment history for a booking | All receipts for one booking. |
| 5 All payment history | Every payment. |
| 6 Reprint receipt | Enter a receipt number such as `RCPT-000001`. |

A receipt prints after each payment. A payment that clears the balance is labelled FINAL.

### 8. Reports
| Option | Shows |
|---|---|
| 1 All event bookings | Every booking. |
| 2 Upcoming events | BOOKED events dated today or later. |
| 3 Completed events | Marked COMPLETED, or BOOKED with a past date. |
| 4 Venue booking history | Pick a venue ID. |
| 5 Popular services | Ranked by number of non-cancelled bookings. |
| 6 Total revenue | All money received, with the part from cancelled bookings shown separately. |
| 7 Pending payments | Bookings with a balance, and the total due. |

## Sample output

```
Venue charge     : Rs. 150,000.00
Services total   : Rs. 200,000.00
Discount         : Rs. 17,500.00 (5.0%)
Estimated total  : Rs. 332,500.00
Budget           : Rs. 400,000.00
Budget remaining : Rs. 67,500.00 (within budget)
----------------------------------------------------------------------
Confirm booking (y/n): y
[SUCCESS] Booking confirmed. Booking ID: BK-20270213-0001
```

A longer transcript is in `docs/sample_output.txt`.

## Testing

Scripted menu sessions covered all eight menus, including duplicates, past and impossible dates,
negative amounts, invalid IDs, double booking, over-capacity, overpayment, protected deletes,
transaction rollback and data surviving a restart.

**Limits of that testing:** it ran on Linux with JDK 21 against the real SQLite engine, but through a
temporary stand-in JDBC driver because the Xerial driver could not be downloaded there. The Xerial
JARs and the `.bat` scripts have not been run. The code also compiles for Java 17.

## Troubleshooting

| Message | Fix |
|---|---|
| javac not found | Install a JDK (not only a JRE) and add its `bin` folder to `PATH`. |
| SQLite JDBC driver not found | Run `setup_jdbc.bat`, or copy the JARs into `lib\`. |
| NoClassDefFoundError: org/slf4j | `slf4j-api` is missing from `lib\`. |
| Could not open the database | Run from a folder you can write to. |
| Native access warning on newer JDKs | Harmless. |

Use English letters in names if the Windows console shows other characters incorrectly.
