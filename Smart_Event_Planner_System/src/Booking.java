/** A booking joined with its customer, event and venue names. Money values are in paise. */
public record Booking(int id, String code, int customerId, String customerName, int eventId, String eventName,
                      String eventType, int venueId, String venueName, String date, int guests, long venueCharge,
                      long servicesTotal, double discountPct, long total, long budget, String status, long paid) {

    /** One service line on a booking, with the price captured at booking time. */
    public record Item(int serviceId, String name, int quantity, long unitPrice) {
        public long amount() { return Math.multiplyExact(unitPrice, quantity); }
    }

    public long subtotal() { return venueCharge + servicesTotal; }
    public long discountAmount() { return subtotal() - total; }
    public long balance() { return status.equals("CANCELLED") ? 0 : total - paid; }
    public long budgetRemaining() { return budget - total; }

    public String paymentStatus() {
        if (paid >= total) return "PAID";
        return paid == 0 ? "UNPAID" : "PARTIAL";
    }

    public static long applyDiscount(long subtotal, double pct) {
        return subtotal - Math.round(subtotal * pct / 100.0);
    }
}
