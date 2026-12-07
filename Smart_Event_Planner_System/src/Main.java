import java.util.*;

/** Menu-driven console application. */
public class Main {
    private final ConsoleUI ui = new ConsoleUI();
    private final EventPlannerService app;

    private Main(EventPlannerService app) { this.app = app; }

    public static void main(String[] args) {
        try {
            Class.forName("org.sqlite.JDBC");
        } catch (ClassNotFoundException e) {
            System.out.println("[ERROR] SQLite JDBC driver not found. Run setup_jdbc.bat, then run.bat.");
            System.exit(1);
        }
        String file = args.length > 0 ? args[0] : "event_planner.db";
        EventPlannerService service = new EventPlannerService(new DatabaseConnection(file));
        try {
            service.initialize();
        } catch (RuntimeException | LinkageError e) {
            System.out.println("[ERROR] Could not open the database '" + file + "': " + e.getMessage());
            System.exit(1);
        }
        new Main(service).run();
    }

    private void run() {
        try {
            menu("Smart Event & Wedding Planner", "Exit",
                    new String[]{"Event Management", "Customer Management", "Venue Management", "Service Management",
                            "Event Booking", "Budget Management", "Payment Management", "Reports"},
                    this::eventMenu, this::customerMenu, this::venueMenu, this::serviceMenu,
                    this::bookingMenu, this::budgetMenu, this::paymentMenu, this::reportMenu);
        } catch (ConsoleUI.InputClosed e) {
            ui.say("");
        }
        ui.say("Thank you for using Smart Event Planner. Goodbye!");
    }

    private void menu(String title, String back, String[] labels, Runnable... actions) {
        while (true) {
            ui.heading(title);
            for (int i = 0; i < labels.length; i++) ui.say("  " + (i + 1) + ". " + labels[i]);
            ui.say("  0. " + back);
            ui.line();
            try {
                int choice = ui.integer("Choose an option", null, 0, labels.length);
                if (choice == 0) return;
                actions[choice - 1].run();
            } catch (ConsoleUI.InputClosed e) {
                throw e;
            } catch (ValidationException e) {
                ui.error(e.getMessage());
            } catch (RuntimeException e) {
                ui.error("Something went wrong. " + e.getMessage());
            }
        }
    }

    private void sub(String title, String[] labels, Runnable... actions) {
        ui.say("(Tip: type 'cancel' at a prompt to abandon an operation.)");
        menu(title, "Back to main menu", labels, actions);
    }

    // ======================= EVENTS =======================
    private void eventMenu() {
        sub("Event Management", new String[]{"Create event", "View all events", "Update event", "Delete event",
                        "Search by ID", "Search by name"},
                () -> {
                    String name = ui.text("Event name", null);
                    String type = ui.choose("Event type", EventPlannerService.EVENT_TYPES, null);
                    String date = ui.futureDate("Event date", null);
                    String location = ui.text("Location", null);
                    ui.ok("Event created with ID " + app.addEvent(new Event(0, name, type, date, location)));
                },
                () -> showEvents(app.events()),
                () -> {
                    Event e = app.event(ui.id("Event ID"));
                    String name = ui.text("Event name", e.name());
                    String type = ui.choose("Event type", EventPlannerService.EVENT_TYPES, e.type());
                    String date = ui.date("Event date", e.date());
                    String location = ui.text("Location", e.location());
                    app.updateEvent(new Event(e.id(), name, type, date, location));
                    ui.ok("Event updated.");
                },
                () -> {
                    Event e = app.event(ui.id("Event ID"));
                    if (ui.confirm("Delete '" + e.name() + "'?")) {
                        app.deleteEvent(e.id());
                        ui.ok("Event deleted.");
                    }
                },
                () -> showEvents(List.of(app.event(ui.id("Event ID")))),
                () -> showEvents(app.searchEvents(ui.text("Name contains", null))));
    }
    private void showEvents(List<Event> list) {
        ui.table(List.of("ID", "Name", "Type", "Date", "Location"),
                list.stream().map(e -> new Object[]{e.id(), e.name(), e.type(), e.date(), e.location()}).toList());
    }

    // ======================= CUSTOMERS =======================
    private void customerMenu() {
        sub("Customer Management", new String[]{"Register customer", "View all customers", "Update customer",
                        "Search by ID", "Search by phone", "Booking history"},
                () -> {
                    String name = ui.text("Full name", null);
                    String phone = ui.phone("Phone", null);
                    String email = ui.email("");
                    String address = ui.optional("Address", "");
                    ui.ok("Customer registered with ID " + app.addCustomer(new Customer(0, name, phone, email, address)));
                },
                () -> showCustomers(app.customers()),
                () -> {
                    Customer c = app.customer(ui.id("Customer ID"));
                    String name = ui.text("Full name", c.name());
                    String phone = ui.phone("Phone", c.phone());
                    String email = ui.email(c.email());
                    String address = ui.optional("Address", c.address());
                    app.updateCustomer(new Customer(c.id(), name, phone, email, address));
                    ui.ok("Customer updated.");
                },
                () -> showCustomers(List.of(app.customer(ui.id("Customer ID")))),
                () -> showCustomers(List.of(app.customerByPhone(ui.phone("Phone", null)))),
                () -> showBookings(app.history(ui.id("Customer ID"))));
    }
    private void showCustomers(List<Customer> list) {
        ui.table(List.of("ID", "Name", "Phone", "Email", "Address"),
                list.stream().map(c -> new Object[]{c.id(), c.name(), c.phone(), c.email(), c.address()}).toList());
    }

    // ======================= VENUES =======================
    private void venueMenu() {
        sub("Venue Management", new String[]{"Add venue", "View all venues", "Available venues on a date",
                        "Update venue / set capacity", "Delete venue", "Check venue availability"},
                () -> {
                    String name = ui.text("Venue name", null);
                    String location = ui.text("Location", null);
                    int capacity = ui.integer("Capacity (guests)", null, 1, 1_000_000);
                    long charge = ui.amount("Charge per day", null);
                    ui.ok("Venue added with ID " + app.addVenue(new Venue(0, name, location, capacity, charge)));
                },
                () -> showVenues(app.venues()),
                () -> showVenues(app.availableVenues(ui.futureDate("Date", null))),
                () -> {
                    Venue v = app.venue(ui.id("Venue ID"));
                    String name = ui.text("Venue name", v.name());
                    String location = ui.text("Location", v.location());
                    int capacity = ui.integer("Capacity (guests)", v.capacity(), 1, 1_000_000);
                    long charge = ui.amount("Charge per day", v.charge());
                    app.updateVenue(new Venue(v.id(), name, location, capacity, charge));
                    ui.ok("Venue updated.");
                },
                () -> {
                    Venue v = app.venue(ui.id("Venue ID"));
                    if (ui.confirm("Delete '" + v.name() + "'?")) {
                        app.deleteVenue(v.id());
                        ui.ok("Venue deleted.");
                    }
                },
                () -> {
                    int id = ui.id("Venue ID");
                    String date = ui.futureDate("Date", null);
                    if (app.isVenueAvailable(id, date)) ui.ok("Venue is AVAILABLE on " + date + ".");
                    else ui.say("[BOOKED] Venue is NOT available on " + date + ".");
                });
    }
    private void showVenues(List<Venue> list) {
        ui.table(List.of("ID", "Name", "Location", "Capacity", "Charge"),
                list.stream().map(v -> new Object[]{v.id(), v.name(), v.location(), v.capacity(), ConsoleUI.money(v.charge())}).toList());
    }

    // ======================= SERVICES =======================
    private void serviceMenu() {
        sub("Service Management", new String[]{"Add service", "View all services", "Update service", "Delete service"},
                () -> {
                    String name = ui.text("Service name", null);
                    String category = ui.choose("Category", EventPlannerService.CATEGORIES, null);
                    long price = ui.amount("Price per unit", null);
                    ui.ok("Service added with ID " + app.addService(new Service(0, name, category, price)));
                },
                this::showServices,
                () -> {
                    Service s = app.service(ui.id("Service ID"));
                    String name = ui.text("Service name", s.name());
                    String category = ui.choose("Category", EventPlannerService.CATEGORIES, s.category());
                    long price = ui.amount("Price per unit", s.price());
                    app.updateService(new Service(s.id(), name, category, price));
                    ui.ok("Service updated. Existing bookings keep their original price.");
                },
                () -> {
                    Service s = app.service(ui.id("Service ID"));
                    if (ui.confirm("Delete '" + s.name() + "'?")) {
                        app.deleteService(s.id());
                        ui.ok("Service deleted.");
                    }
                });
    }
    private void showServices() {
        ui.table(List.of("ID", "Service", "Category", "Price"),
                app.services().stream().map(s -> new Object[]{s.id(), s.name(), s.category(), ConsoleUI.money(s.price())}).toList());
    }

    // ======================= BOOKINGS =======================
    private void bookingMenu() {
        sub("Event Booking", new String[]{"New booking", "View booking details", "View all bookings",
                        "Mark booking completed", "Cancel booking"},
                this::newBooking,
                () -> showDetails(askBooking()),
                () -> showBookings(app.allBookings()),
                () -> {
                    Booking b = askBooking();
                    app.completeBooking(b.id());
                    ui.ok("Booking " + b.code() + " marked COMPLETED.");
                },
                () -> {
                    Booking b = askBooking();
                    if (!b.status().equals("BOOKED"))
                        throw new ValidationException("Only a BOOKED booking can be cancelled. This one is " + b.status() + ".");
                    if (ui.confirm("Cancel " + b.code() + "? Amount already paid: " + ConsoleUI.money(b.paid()))) {
                        app.cancelBooking(b.id());
                        ui.ok("Booking cancelled; the venue date is free again. Handle any refund offline.");
                    }
                });
    }

    private void newBooking() {
        if (app.customers().isEmpty() || app.events().isEmpty() || app.venues().isEmpty())
            throw new ValidationException("Add at least one customer, event and venue before booking.");
        showCustomers(app.customers());
        Customer customer = app.customer(ui.id("Customer ID"));
        showEvents(app.events());
        Event event = app.event(ui.id("Event ID"));
        boolean past = EventPlannerService.parseDate(event.date()).isBefore(java.time.LocalDate.now());
        String date = ui.futureDate("Booking date", past ? null : event.date());
        List<Venue> free = app.availableVenues(date);
        if (free.isEmpty()) throw new ValidationException("No venue is available on " + date + ".");
        ui.say("Venues available on " + date + ":");
        showVenues(free);
        Venue venue = app.venue(ui.id("Venue ID"));
        int guests = ui.integer("Number of guests", null, 1, 1_000_000);
        app.validateSlot(event.id(), venue.id(), date, guests);

        showServices();
        Map<Integer, Integer> chosen = new LinkedHashMap<>();
        long servicesTotal = 0;
        while (true) {
            int sid = ui.integer("Add service ID (0 to finish)", null, 0, Integer.MAX_VALUE);
            if (sid == 0) break;
            try {
                Service s = app.service(sid);
                if (chosen.containsKey(sid)) throw new ValidationException("That service is already added.");
                int qty = ui.integer("Quantity", 1, 1, 10_000);
                chosen.put(sid, qty);
                servicesTotal += s.price() * qty;
                ui.ok(s.name() + " x " + qty + " = " + ConsoleUI.money(s.price() * qty));
            } catch (ValidationException e) {
                ui.error(e.getMessage());
            }
        }

        long budget = ui.amount("Customer budget", null);
        double pct = ui.percent("Discount", 0.0);
        long total = Booking.applyDiscount(venue.charge() + servicesTotal, pct);
        ui.line();
        ui.say("Venue charge     : " + ConsoleUI.money(venue.charge()));
        ui.say("Services total   : " + ConsoleUI.money(servicesTotal));
        ui.say("Discount         : " + ConsoleUI.money(venue.charge() + servicesTotal - total) + " (" + pct + "%)");
        ui.say("Estimated total  : " + ConsoleUI.money(total));
        showBudgetLine(budget, total);
        ui.line();
        if (!ui.confirm("Confirm booking")) {
            ui.say("Booking not saved.");
            return;
        }
        Booking b = app.book(customer.id(), event.id(), venue.id(), date, guests, chosen, pct, budget);
        ui.ok("Booking confirmed. Booking ID: " + b.code());
        showDetails(b);
    }

    private Booking askBooking() { return app.booking(ui.text("Booking number or code", null)); }

    private void showBudgetLine(long budget, long total) {
        ui.say("Budget           : " + ConsoleUI.money(budget));
        if (total <= budget) ui.say("Budget remaining : " + ConsoleUI.money(budget - total) + " (within budget)");
        else ui.say("[WARNING] Over budget by " + ConsoleUI.money(total - budget));
    }

    private void showDetails(Booking b) {
        ui.heading("Booking " + b.code());
        ui.say("Booking number : " + b.id() + "        Status: " + b.status());
        ui.say("Customer       : " + b.customerName() + " (ID " + b.customerId() + ")");
        ui.say("Event          : " + b.eventName() + " [" + b.eventType() + "]");
        ui.say("Venue / Date   : " + b.venueName() + " on " + b.date());
        ui.say("Guests         : " + b.guests());
        ui.table(List.of("Service", "Qty", "Unit price", "Amount"),
                app.items(b.id()).stream().map(i -> new Object[]{i.name(), i.quantity(),
                        ConsoleUI.money(i.unitPrice()), ConsoleUI.money(i.amount())}).toList());
        showAmounts(b);
    }

    private void showAmounts(Booking b) {
        ui.say("Venue charge     : " + ConsoleUI.money(b.venueCharge()));
        ui.say("Services total   : " + ConsoleUI.money(b.servicesTotal()));
        ui.say("Discount         : " + ConsoleUI.money(b.discountAmount()) + " (" + b.discountPct() + "%)");
        ui.say("Total cost       : " + ConsoleUI.money(b.total()));
        showBudgetLine(b.budget(), b.total());
        ui.say("Paid             : " + ConsoleUI.money(b.paid()));
        ui.say("Pending balance  : " + ConsoleUI.money(b.balance()));
        ui.say("Payment status   : " + b.paymentStatus());
    }

    private void showBookings(List<Booking> list) {
        ui.table(List.of("No", "Booking ID", "Customer", "Event", "Venue", "Date", "Total", "Balance", "Status", "Payment"),
                list.stream().map(b -> new Object[]{b.id(), b.code(), b.customerName(), b.eventName(), b.venueName(), b.date(),
                        ConsoleUI.money(b.total()), ConsoleUI.money(b.balance()), b.status(), b.paymentStatus()}).toList());
    }

    // ======================= BUDGET =======================
    private void budgetMenu() {
        sub("Budget Management", new String[]{"Set customer event budget", "Compare cost with budget", "Apply discount"},
                () -> {
                    Booking b = askBooking();
                    showAmounts(app.setBudget(b.id(), ui.amount("New budget", b.budget())));
                    ui.ok("Budget saved.");
                },
                () -> showAmounts(askBooking()),
                () -> {
                    Booking b = askBooking();
                    showAmounts(app.setDiscount(b.id(), ui.percent("Discount", b.discountPct())));
                    ui.ok("Discount applied.");
                });
    }

    // ======================= PAYMENTS =======================
    private void paymentMenu() {
        sub("Payment Management", new String[]{"Record advance payment", "Record remaining / part payment",
                        "Pending balance and status", "Payment history for a booking", "All payment history", "Reprint receipt"},
                () -> {
                    Booking b = askBooking();
                    if (b.paid() > 0) throw new ValidationException("An advance already exists. Use option 2.");
                    recordPayment(b);
                },
                () -> {
                    Booking b = askBooking();
                    if (b.paid() == 0) ui.say("Note: no advance recorded yet; this will be the first payment.");
                    recordPayment(b);
                },
                () -> showAmounts(askBooking()),
                () -> showPayments(app.paymentsFor(askBooking().id())),
                () -> showPayments(app.allPayments()),
                () -> printReceipt(app.receipt(ui.text("Receipt number (e.g. RCPT-000001)", null))));
    }
    private void recordPayment(Booking b) {
        ui.say("Total " + ConsoleUI.money(b.total()) + " | Paid " + ConsoleUI.money(b.paid())
                + " | Pending " + ConsoleUI.money(b.balance()));
        if (b.status().equals("CANCELLED")) throw new ValidationException("Booking is cancelled.");
        if (b.balance() == 0) throw new ValidationException("This booking is already fully paid.");
        long amount = ui.amount("Amount to pay", null);
        String method = ui.choose("Payment method", EventPlannerService.METHODS, null);
        Payment p = app.pay(b.id(), amount, method);
        ui.ok("Payment recorded.");
        printReceipt(p);
    }
    private void printReceipt(Payment p) {
        Booking b = app.booking(String.valueOf(p.bookingId()));
        long paidToDate = app.paymentsFor(b.id()).stream().filter(x -> x.id() <= p.id()).mapToLong(Payment::amount).sum();
        ui.heading("Payment Receipt " + p.receiptNo());
        ui.say("Date             : " + p.paidOn());
        ui.say("Booking ID       : " + p.bookingCode());
        ui.say("Customer         : " + p.customerName());
        ui.say("Payment type     : " + p.type() + " (" + p.method() + ")");
        ui.say("Amount received  : " + ConsoleUI.money(p.amount()));
        ui.line();
        ui.say("Booking total    : " + ConsoleUI.money(b.total()));
        ui.say("Paid to date     : " + ConsoleUI.money(paidToDate));
        ui.say("Balance          : " + ConsoleUI.money(b.total() - paidToDate));
        ui.line();
    }
    private void showPayments(List<Payment> list) {
        ui.table(List.of("Receipt", "Booking ID", "Customer", "Amount", "Type", "Method", "Date"),
                list.stream().map(p -> new Object[]{p.receiptNo(), p.bookingCode(), p.customerName(),
                        ConsoleUI.money(p.amount()), p.type(), p.method(), p.paidOn()}).toList());
    }

    // ======================= REPORTS =======================
    private void reportMenu() {
        sub("Reports", new String[]{"All event bookings", "Upcoming events", "Completed events", "Venue booking history",
                        "Popular services", "Total revenue", "Pending payments"},
                () -> showBookings(app.allBookings()),
                () -> showBookings(app.upcoming()),
                () -> showBookings(app.completed()),
                () -> {
                    showVenues(app.venues());
                    showBookings(app.venueHistory(ui.id("Venue ID")));
                },
                () -> ui.table(List.of("Service", "Category", "Bookings", "Units", "Value (before discount)"),
                        app.popularServices().stream().map(r -> new Object[]{r[0], r[1], r[2], r[3], ConsoleUI.money((Long) r[4])}).toList()),
                () -> {
                    ui.say("Total revenue received      : " + ConsoleUI.money(app.totalRevenue()));
                    ui.say("  of which cancelled events : " + ConsoleUI.money(app.revenueFromCancelled()));
                },
                () -> {
                    List<Booking> due = app.pending();
                    showBookings(due);
                    ui.say("Total pending: " + ConsoleUI.money(due.stream().mapToLong(Booking::balance).sum()));
                });
    }
}
