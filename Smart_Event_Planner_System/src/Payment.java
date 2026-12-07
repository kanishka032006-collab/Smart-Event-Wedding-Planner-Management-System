public record Payment(int id, String receiptNo, int bookingId, String bookingCode, String customerName,
                      long amount, String type, String method, String paidOn) { }
