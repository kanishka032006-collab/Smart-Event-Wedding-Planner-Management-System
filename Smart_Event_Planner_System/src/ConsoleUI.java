import java.math.BigDecimal;
import java.math.RoundingMode;
import java.util.*;
import java.util.function.Function;

/** Terminal input (validated, re-prompting) and output (headings, tables, currency). */
public class ConsoleUI {
    private final Scanner in = new Scanner(System.in);
    private final boolean echo = Boolean.getBoolean("planner.echo"); // used to produce readable transcripts

    /** Thrown when input is closed (Ctrl+Z / end of piped input). */
    public static class InputClosed extends RuntimeException { }

    public static String money(long paise) {
        return (paise < 0 ? "-" : "") + "Rs. " + String.format(Locale.US, "%,d.%02d", Math.abs(paise) / 100, Math.abs(paise) % 100);
    }

    public void heading(String title) {
        System.out.println();
        System.out.println("=".repeat(70));
        System.out.println("  " + title.toUpperCase(Locale.ROOT));
        System.out.println("=".repeat(70));
    }
    public void line() { System.out.println("-".repeat(70)); }
    public void say(String s) { System.out.println(s); }
    public void ok(String s) { System.out.println("[SUCCESS] " + s); }
    public void error(String s) { System.out.println("[ERROR] " + s); }

    public void table(List<String> headers, List<Object[]> rows) {
        if (rows.isEmpty()) { say("(no records found)"); return; }
        int n = headers.size();
        int[] w = new int[n];
        boolean[] right = new boolean[n];
        for (int i = 0; i < n; i++) w[i] = headers.get(i).length();
        for (Object[] r : rows)
            for (int i = 0; i < n; i++) {
                String s = String.valueOf(r[i]);
                w[i] = Math.max(w[i], s.length());
                right[i] |= r[i] instanceof Number || s.startsWith("Rs.") || s.startsWith("-Rs.");
            }
        StringBuilder sep = new StringBuilder("+");
        for (int x : w) sep.append("-".repeat(x + 2)).append('+');
        say(sep.toString());
        row(headers.toArray(), w, new boolean[n]);
        say(sep.toString());
        for (Object[] r : rows) row(r, w, right);
        say(sep.toString());
    }
    private void row(Object[] cells, int[] w, boolean[] right) {
        StringBuilder b = new StringBuilder("|");
        for (int i = 0; i < w.length; i++)
            b.append(' ').append(String.format("%" + (right[i] ? "" : "-") + w[i] + "s", cells[i])).append(" |");
        say(b.toString());
    }

    public String read(String prompt) {
        System.out.print(prompt + ": ");
        System.out.flush();
        if (!in.hasNextLine()) throw new InputClosed();
        String s = in.nextLine().trim();
        if (echo) System.out.println(s);
        return s;
    }

    /** Re-asks until the parser accepts the value. Blank returns current when one is given; 0 is never special. */
    private <T> T ask(String prompt, T current, String shown, Function<String, T> parser) {
        while (true) {
            String s = read(current == null ? prompt : prompt + " [" + shown + "]");
            if (s.equalsIgnoreCase("cancel")) throw new ValidationException("Operation cancelled.");
            if (s.isEmpty() && current != null) return current;
            try {
                return parser.apply(s);
            } catch (ValidationException e) {
                error(e.getMessage());
            }
        }
    }

    public String text(String prompt, String current) {
        return ask(prompt, current, current, s -> {
            if (s.isEmpty()) throw new ValidationException("This field is required.");
            if (s.length() > 100) throw new ValidationException("Maximum 100 characters.");
            return s;
        });
    }
    public String optional(String prompt, String current) {
        String s = read(prompt + (current.isEmpty() ? " (optional)" : " [" + current + "]"));
        return s.isEmpty() ? current : s;
    }
    public String phone(String prompt, String current) { return ask(prompt, current, current, EventPlannerService::phone); }
    public String email(String current) {
        while (true) {
            try { return EventPlannerService.email(optional("Email", current)); }
            catch (ValidationException e) { error(e.getMessage()); }
        }
    }
    public String date(String prompt, String current) {
        return ask(prompt + " (YYYY-MM-DD)", current, current, s -> EventPlannerService.parseDate(s).toString());
    }
    public String futureDate(String prompt, String current) {
        while (true) {
            String d = date(prompt, current);
            try { EventPlannerService.requireNotPast(d); return d; }
            catch (ValidationException e) { error(e.getMessage()); current = null; }
        }
    }
    public int integer(String prompt, Integer current, int min, int max) {
        return ask(prompt, current, String.valueOf(current), s -> {
            try {
                int v = Integer.parseInt(s);
                if (v >= min && v <= max) return v;
            } catch (NumberFormatException ignored) { }
            throw new ValidationException(max == Integer.MAX_VALUE ? "Enter a valid ID number."
                    : "Enter a whole number from " + min + " to " + max + ".");
        });
    }
    public int id(String prompt) { return integer(prompt, null, 1, Integer.MAX_VALUE); }
    /** Reads rupees and returns paise. */
    public long amount(String prompt, Long current) {
        return ask(prompt + " (Rs.)", current, current == null ? "" : money(current), s -> {
            if (!s.matches("\\d{1,10}(\\.\\d{1,2})?"))
                throw new ValidationException("Enter a non-negative amount such as 25000 or 25000.50.");
            return new BigDecimal(s).movePointRight(2).setScale(0, RoundingMode.UNNECESSARY).longValueExact();
        });
    }
    public double percent(String prompt, double current) {
        return ask(prompt + " (%)", current, String.valueOf(current), s -> {
            if (!s.matches("\\d{1,3}(\\.\\d{1,2})?")) throw new ValidationException("Enter a percentage from 0 to 100.");
            double v = Double.parseDouble(s);
            EventPlannerService.checkDiscount(v);
            return v;
        });
    }
    public String choose(String prompt, List<String> options, String current) {
        for (int i = 0; i < options.size(); i++) say("  " + (i + 1) + ". " + options.get(i));
        Integer now = current == null ? null : options.indexOf(current) + 1;
        return options.get(integer(prompt, now, 1, options.size()) - 1);
    }
    public boolean confirm(String prompt) {
        while (true) {
            String s = read(prompt + " (y/n)");
            if (s.equalsIgnoreCase("y")) return true;
            if (s.equalsIgnoreCase("n")) return false;
            error("Please type y or n.");
        }
    }
}
