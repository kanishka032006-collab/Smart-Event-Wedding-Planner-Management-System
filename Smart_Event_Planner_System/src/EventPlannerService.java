import java.sql.*;
import java.time.LocalDate;
import java.time.format.DateTimeFormatter;
import java.time.format.DateTimeParseException;
import java.time.format.ResolverStyle;
import java.util.*;

/** Business rules. Every write that depends on a check runs the check and the write in one transaction. */
public class EventPlannerService {
    public static final List<String> EVENT_TYPES = List.of("WEDDING", "BIRTHDAY", "CORPORATE", "OTHER");
    public static final List<String> CATEGORIES = List.of("Catering", "Photography", "Videography", "Decoration",
            "Music and DJ", "Lighting", "Transportation", "Other");
    public static final List<String> METHODS = List.of("CASH", "CARD", "UPI", "BANK TRANSFER", "CHEQUE");
    private static final DateTimeFormatter DATE = DateTimeFormatter.ofPattern("uuuu-MM-dd").withResolverStyle(ResolverStyle.STRICT);
    private static final long MAX_MONEY = 100_000_000_000L; // Rs. 1,000,000,000.00 in paise

    private final DatabaseConnection db;
    private final CustomerDAO customers = new CustomerDAO();
    private final EventDAO events = new EventDAO();
    private final VenueDAO venues = new VenueDAO();
    private final ServiceDAO services = new ServiceDAO();
    private final BookingDAO bookings = new BookingDAO();
    private final PaymentDAO payments = new PaymentDAO();

    public EventPlannerService(DatabaseConnection db) { this.db = db; }

    /** Creates tables and, on an empty database, one sample service per category. */
    public void initialize() {
        db.initialize();
        db.transaction(c -> {
            if (services.count(c) == 0) {
                String[] names = {"Standard Catering", "Photography Package", "Videography Package", "Floral Decoration",
                        "DJ and Sound", "Stage Lighting", "Guest Transport"};
                long[] rupees = {75000, 30000, 35000, 40000, 20000, 15000, 18000};
                for (int i = 0; i < names.length; i++)
                    services.insert(c, new Service(0, names[i], CATEGORIES.get(i), rupees[i] * 100));
            }
            return null;
        });
    }

    // ---------------- validation ----------------
    public static LocalDate parseDate(String text) {
        try {
            LocalDate d = LocalDate.parse(text, DATE);
            if (d.getYear() < 2000 || d.getYear() > 2100) throw new ValidationException("Year must be between 2000 and 2100.");
            return d;
        } catch (DateTimeParseException e) {
            throw new ValidationException("Enter a real date as YYYY-MM-DD, for example 2027-02-14.");
        }
    }
    public static void requireNotPast(String date) {
        if (parseDate(date).isBefore(LocalDate.now())) throw new ValidationException("Date cannot be in the past.");
    }
    private static String text(String value, String field) {
        if (value == null || value.isBlank()) throw new ValidationException(field + " cannot be empty.");
        if (value.length() > 100) throw new ValidationException(field + " is too long (maximum 100 characters).");
        return value.trim();
    }
    public static String phone(String p) {
        if (!p.matches("\\+?[0-9]{7,15}")) throw new ValidationException("Phone must be 7 to 15 digits (an optional leading +).");
        return p;
    }
    public static String email(String e) {
        if (!e.isEmpty() && !e.matches("[^@\\s]+@[^@\\s]+\\.[^@\\s]+")) throw new ValidationException("Email format is not valid.");
        return e;
    }
    private static void money(long v, String field) {
        if (v < 0) throw new ValidationException(field + " cannot be negative.");
        if (v > MAX_MONEY) throw new ValidationException(field + " is too large.");
    }
    private static <T> T found(T value, String what) {
        if (value == null) throw new ValidationException(what + " not found. Check the ID and try again.");
        return value;
    }

    // ---------------- events ----------------
    private Event clean(Event e) {
        if (!EVENT_TYPES.contains(e.type())) throw new ValidationException("Unknown event type.");
        return new Event(e.id(), text(e.name(), "Event name"), e.type(), e.date(), text(e.location(), "Location"));
    }
    public int addEvent(Event e) {
        requireNotPast(e.date());
        return db.transaction(c -> events.insert(c, clean(e)));
    }
    public void updateEvent(Event e) {
        db.transaction(c -> {
            Event old = found(events.findById(c, e.id()), "Event");
            Event next = clean(e);
            parseDate(next.date());
            boolean moved = !old.date().equals(next.date());
            if (moved) requireNotPast(next.date());
            Booking b = bookings.findActiveByEvent(c, e.id());
            if (b != null) {
                if (b.status().equals("COMPLETED") && moved)
                    throw new ValidationException("A completed event cannot change date.");
                if (!old.location().equals(next.location()))
                    throw new ValidationException("Location is set by the booked venue. Cancel the booking to change it.");
                if (moved) {
                    if (venues.isBooked(c, b.venueId(), next.date(), b.id()))
                        throw new ValidationException("The booked venue is not available on " + next.date() + ".");
                    bookings.updateDate(c, b.id(), next.date());
                }
            }
            return events.update(c, next);
        });
    }
    public void deleteEvent(int id) {
        db.transaction(c -> {
            found(events.findById(c, id), "Event");
            if (bookings.count(c, "event", id) > 0)
                throw new ValidationException("This event has booking history and cannot be deleted.");
            return events.delete(c, id);
        });
    }
    public Event event(int id) { return db.with(c -> found(events.findById(c, id), "Event")); }
    public List<Event> events() { return db.with(events::findAll); }
    public List<Event> searchEvents(String name) { return db.with(c -> events.findByName(c, name)); }

    // ---------------- customers ----------------
    private Customer clean(Customer x) {
        return new Customer(x.id(), text(x.name(), "Name"), phone(x.phone()), email(x.email().trim()), x.address().trim());
    }
    private void uniquePhone(Connection c, Customer x) throws SQLException {
        Customer other = customers.findByPhone(c, x.phone());
        if (other != null && other.id() != x.id())
            throw new ValidationException("Duplicate: phone " + x.phone() + " belongs to customer #" + other.id() + ".");
    }
    public int addCustomer(Customer x) {
        return db.transaction(c -> { Customer n = clean(x); uniquePhone(c, n); return customers.insert(c, n); });
    }
    public void updateCustomer(Customer x) {
        db.transaction(c -> {
            found(customers.findById(c, x.id()), "Customer");
            Customer n = clean(x);
            uniquePhone(c, n);
            return customers.update(c, n);
        });
    }
    public Customer customer(int id) { return db.with(c -> found(customers.findById(c, id), "Customer")); }
    public Customer customerByPhone(String p) { return db.with(c -> found(customers.findByPhone(c, p), "Customer")); }
    public List<Customer> customers() { return db.with(customers::findAll); }
    public List<Booking> history(int customerId) {
        return db.with(c -> { found(customers.findById(c, customerId), "Customer"); return bookings.findByCustomer(c, customerId); });
    }

    // ---------------- venues ----------------
    private Venue clean(Venue v) {
        if (v.capacity() <= 0) throw new ValidationException("Capacity must be greater than zero.");
        money(v.charge(), "Venue charge");
        return new Venue(v.id(), text(v.name(), "Venue name"), text(v.location(), "Location"), v.capacity(), v.charge());
    }
    public int addVenue(Venue v) { return db.transaction(c -> venues.insert(c, clean(v))); }
    public void updateVenue(Venue v) {
        db.transaction(c -> {
            Venue old = found(venues.findById(c, v.id()), "Venue");
            Venue n = clean(v);
            for (Booking b : bookings.findByVenue(c, v.id())) {
                if (!b.status().equals("BOOKED")) continue;
                if (b.guests() > n.capacity())
                    throw new ValidationException("Capacity is below the " + b.guests() + " guests of booking " + b.code() + ".");
                if (!old.location().equals(n.location()))
                    throw new ValidationException("Location cannot change while the venue has active bookings.");
            }
            return venues.update(c, n);
        });
    }
    public void deleteVenue(int id) {
        db.transaction(c -> {
            found(venues.findById(c, id), "Venue");
            if (bookings.count(c, "venue", id) > 0)
                throw new ValidationException("This venue has booking history and cannot be deleted.");
            return venues.delete(c, id);
        });
    }
    public Venue venue(int id) { return db.with(c -> found(venues.findById(c, id), "Venue")); }
    public List<Venue> venues() { return db.with(venues::findAll); }
    public List<Venue> availableVenues(String date) {
        requireNotPast(date);
        return db.with(c -> venues.findAvailable(c, date));
    }
    public boolean isVenueAvailable(int venueId, String date) {
        requireNotPast(date);
        return db.with(c -> { found(venues.findById(c, venueId), "Venue"); return !venues.isBooked(c, venueId, date, 0); });
    }
    public List<Booking> venueHistory(int venueId) {
        return db.with(c -> { found(venues.findById(c, venueId), "Venue"); return bookings.findByVenue(c, venueId); });
    }

    // ---------------- services ----------------
    private Service clean(Service s) {
        if (!CATEGORIES.contains(s.category())) throw new ValidationException("Unknown service category.");
        money(s.price(), "Price");
        return new Service(s.id(), text(s.name(), "Service name"), s.category(), s.price());
    }
    public int addService(Service s) { return db.transaction(c -> services.insert(c, clean(s))); }
    public void updateService(Service s) {
        db.transaction(c -> { found(services.findById(c, s.id()), "Service"); return services.update(c, clean(s)); });
    }
    public void deleteService(int id) {
        db.transaction(c -> {
            found(services.findById(c, id), "Service");
            if (bookings.count(c, "service", id) > 0)
                throw new ValidationException("This service is used by bookings and cannot be deleted.");
            return services.delete(c, id);
        });
    }
    public Service service(int id) { return db.with(c -> found(services.findById(c, id), "Service")); }
    public List<Service> services() { return db.with(services::findAll); }
    public List<Object[]> popularServices() { return db.with(services::popular); }

    // ---------------- bookings and budget ----------------
    /** Checks that an event, venue, date and guest count can be booked together. */
    private void checkSlot(Connection c, int eventId, int venueId, String date, int guests) throws SQLException {
        found(events.findById(c, eventId), "Event");
        Venue v = found(venues.findById(c, venueId), "Venue");
        requireNotPast(date);
        Booking existing = bookings.findActiveByEvent(c, eventId);
        if (existing != null) throw new ValidationException("This event is already booked as " + existing.code() + ".");
        if (venues.isBooked(c, venueId, date, 0))
            throw new ValidationException("Double booking prevented: " + v.name() + " is already booked on " + date + ".");
        if (guests <= 0) throw new ValidationException("Guest count must be greater than zero.");
        if (guests > v.capacity()) throw new ValidationException("Guests (" + guests + ") exceed venue capacity (" + v.capacity() + ").");
    }
    public void validateSlot(int eventId, int venueId, String date, int guests) {
        db.with(c -> { checkSlot(c, eventId, venueId, date, guests); return null; });
    }
    public static void checkDiscount(double pct) {
        if (!(pct >= 0 && pct <= 100)) throw new ValidationException("Discount must be between 0 and 100 percent.");
    }

    /** Books atomically. quantities maps service ID to quantity. Returns the stored booking. */
    public Booking book(int customerId, int eventId, int venueId, String date, int guests,
                        Map<Integer, Integer> quantities, double discountPct, long budget) {
        checkDiscount(discountPct);
        money(budget, "Budget");
        return db.transaction(c -> {
            found(customers.findById(c, customerId), "Customer");
            checkSlot(c, eventId, venueId, date, guests);
            Venue v = venues.findById(c, venueId);
            List<Booking.Item> items = new ArrayList<>();
            long servicesTotal = 0;
            for (Map.Entry<Integer, Integer> q : quantities.entrySet()) {
                Service s = found(services.findById(c, q.getKey()), "Service");
                if (q.getValue() <= 0 || q.getValue() > 10_000) throw new ValidationException("Quantity must be 1 to 10000.");
                Booking.Item item = new Booking.Item(s.id(), s.name(), q.getValue(), s.price());
                items.add(item);
                servicesTotal = Math.addExact(servicesTotal, item.amount());
            }
            long total = Booking.applyDiscount(v.charge() + servicesTotal, discountPct);
            money(total, "Total");
            int id = bookings.insert(c, customerId, eventId, venueId, date, guests, v.charge(), servicesTotal, discountPct, total, budget);
            for (Booking.Item item : items) bookings.addItem(c, id, item);
            Event e = events.findById(c, eventId);
            events.update(c, new Event(e.id(), e.name(), e.type(), date, v.name() + ", " + v.location()));
            return bookings.findById(c, id);
        });
    }

    private Booking active(Connection c, int id) throws SQLException {
        Booking b = found(bookings.findById(c, id), "Booking");
        if (b.status().equals("CANCELLED")) throw new ValidationException("Booking " + b.code() + " is cancelled.");
        return b;
    }
    public Booking setBudget(int bookingId, long budget) {
        money(budget, "Budget");
        return db.transaction(c -> {
            Booking b = active(c, bookingId);
            bookings.updateAmounts(c, b.id(), b.discountPct(), b.total(), budget);
            return bookings.findById(c, b.id());
        });
    }
    public Booking setDiscount(int bookingId, double pct) {
        checkDiscount(pct);
        return db.transaction(c -> {
            Booking b = active(c, bookingId);
            long total = Booking.applyDiscount(b.subtotal(), pct);
            if (total < b.paid()) throw new ValidationException("Discount would make the total lower than the amount already paid.");
            bookings.updateAmounts(c, b.id(), pct, total, b.budget());
            return bookings.findById(c, b.id());
        });
    }
    public void completeBooking(int id) {
        db.transaction(c -> {
            Booking b = active(c, id);
            if (b.status().equals("COMPLETED")) throw new ValidationException("Booking is already completed.");
            if (parseDate(b.date()).isAfter(LocalDate.now()))
                throw new ValidationException("The event date has not arrived yet.");
            bookings.updateStatus(c, id, "COMPLETED");
            return null;
        });
    }
    public void cancelBooking(int id) {
        db.transaction(c -> {
            Booking b = active(c, id);
            if (b.status().equals("COMPLETED")) throw new ValidationException("A completed booking cannot be cancelled.");
            bookings.updateStatus(c, id, "CANCELLED");
            return null;
        });
    }
    /** Accepts either the numeric ID or the booking code. */
    public Booking booking(String idOrCode) {
        return db.with(c -> found(idOrCode.matches("\\d{1,9}")
                ? bookings.findById(c, Integer.parseInt(idOrCode))
                : bookings.findByCode(c, idOrCode), "Booking"));
    }
    public List<Booking.Item> items(int bookingId) { return db.with(c -> bookings.items(c, bookingId)); }
    public List<Booking> allBookings() { return db.with(bookings::findAll); }
    public List<Booking> upcoming() { return db.with(c -> bookings.findUpcoming(c, LocalDate.now().toString())); }
    public List<Booking> completed() { return db.with(c -> bookings.findCompleted(c, LocalDate.now().toString())); }
    public List<Booking> pending() { return allBookings().stream().filter(b -> b.balance() > 0).toList(); }

    // ---------------- payments ----------------
    public Payment pay(int bookingId, long amount, String method) {
        if (amount <= 0) throw new ValidationException("Payment must be greater than zero.");
        if (!METHODS.contains(method)) throw new ValidationException("Unknown payment method.");
        return db.transaction(c -> {
            Booking b = active(c, bookingId);
            if (b.balance() == 0) throw new ValidationException("This booking is already fully paid.");
            if (amount > b.balance())
                throw new ValidationException("Payment exceeds the pending balance of " + ConsoleUI.money(b.balance()) + ".");
            // The type follows from the history: first = ADVANCE, clears the balance = FINAL, otherwise INSTALLMENT.
            String type = amount == b.balance() ? "FINAL" : b.paid() == 0 ? "ADVANCE" : "INSTALLMENT";
            int id = payments.insert(c, bookingId, amount, type, method, LocalDate.now().toString());
            return payments.findById(c, id);
        });
    }
    public Payment receipt(String receiptNo) { return db.with(c -> found(payments.findByReceipt(c, receiptNo), "Receipt")); }
    public List<Payment> paymentsFor(int bookingId) { return db.with(c -> payments.findByBooking(c, bookingId)); }
    public List<Payment> allPayments() { return db.with(payments::findAll); }
    public long totalRevenue() { return db.with(c -> payments.totalReceived(c, false)); }
    public long revenueFromCancelled() { return db.with(c -> payments.totalReceived(c, true)); }
}
