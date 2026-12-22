package modmedic;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/**
 * Compares versions and checks ranges, in the way of Fabric ({@code >=1.20 <1.21}) and of Maven ({@code [1.20,1.21)}).
 * Mods write versions in every possible way. Where the order is not certain the answer is null, and nobody is blamed.
 */
final class Version {
    private static final List<String> EARLY = Arrays.asList("alpha", "a", "beta", "b", "pre", "rc", "snapshot");

    private Version() {
    }

    /** Less than 0, 0, more than 0, or null if it cannot be told. */
    static Integer compare(String a, String b) {
        if (a == null || b == null || a.contains("$") || b.contains("$")) return null;
        String[] x = parts(a), y = parts(b);
        List<Long> left = numbers(x[0]), right = numbers(y[0]);
        if (left == null || right == null) return a.equals(b) ? 0 : null;
        for (int i = 0; i < Math.max(left.size(), right.size()); i++) {
            int c = Long.compare(i < left.size() ? left.get(i) : 0, i < right.size() ? right.get(i) : 0);
            if (c != 0) return c;
        }
        return early(x[1], y[1]);
    }

    /** "1.2-rc.1+build" becomes "1.2" and "rc.1"; the second is null without a dash. */
    private static String[] parts(String version) {
        String v = version.trim();
        int plus = v.indexOf('+');
        if (plus >= 0) v = v.substring(0, plus);
        if (v.length() > 1 && v.charAt(0) == 'v' && Character.isDigit(v.charAt(1))) v = v.substring(1);
        int dash = v.indexOf('-');
        return dash < 0 ? new String[] {v, null} : new String[] {v.substring(0, dash), v.substring(dash + 1)};
    }

    private static List<Long> numbers(String text) {
        List<Long> out = new ArrayList<>();
        for (String part : text.split("\\.", -1)) {
            if (part.isEmpty() || part.length() > 15) return null;
            for (char c : part.toCharArray()) if (c < '0' || c > '9') return null;
            out.add(Long.valueOf(part));
        }
        return out;
    }

    private static Integer early(String a, String b) {
        if (a == null && b == null) return 0;
        if (a != null && a.equals(b)) return 0;
        // "1.20-" is the very first of all test versions of 1.20
        if (a != null && a.isEmpty()) return -1;
        if (b != null && b.isEmpty()) return 1;
        if (a == null) return known(b) ? 1 : null;
        if (b == null) return known(a) ? -1 : null;
        if (!known(a) || !known(b)) return null;
        String[] x = a.toLowerCase().split("(?<=[a-z])[.-]?(?=\\d)"), y = b.toLowerCase().split("(?<=[a-z])[.-]?(?=\\d)");
        int names = Integer.compare(EARLY.indexOf(x[0]) / 2, EARLY.indexOf(y[0]) / 2);
        if (names != 0 || !x[0].equals(y[0])) return names != 0 ? names : null;
        if (x.length == 2 && y.length == 2 && numbers(x[1]) != null && numbers(y[1]) != null) return Long.compare(numbers(x[1]).get(0), numbers(y[1]).get(0));
        return null;
    }

    private static boolean known(String early) {
        return EARLY.contains(early.toLowerCase().split("[^a-z]", 2)[0]);
    }

    /** Every entry of the list is one alternative. */
    static Boolean fabric(String version, List<String> alternatives) {
        if (alternatives == null) return null;
        boolean unknown = false;
        for (String one : alternatives) {
            Boolean ok = Boolean.TRUE;
            for (String term : one.trim().replaceAll("([<>=~^])\\s+", "$1").split("\\s+")) {
                Boolean fits = term.isEmpty() ? Boolean.TRUE : term(version, term);
                if (fits == null) ok = ok == Boolean.FALSE ? ok : null;
                else if (!fits) ok = Boolean.FALSE;
            }
            if (ok == null) unknown = true;
            else if (ok) return true;
        }
        return unknown ? null : alternatives.isEmpty();
    }

    private static Boolean term(String version, String term) {
        if (term.equals("*")) return true;
        String sign = term.startsWith(">=") || term.startsWith("<=") ? term.substring(0, 2) : "<>=~^".indexOf(term.charAt(0)) >= 0 ? term.substring(0, 1) : "";
        String wanted = term.substring(sign.length()).trim();
        if (wanted.isEmpty()) return null;
        if (wanted.matches("\\d+(\\.\\d+)*(\\.[xX*])+")) {
            String fixed = wanted.replaceAll("(\\.[xX*])+$", "");
            return between(version, fixed + "-", next(fixed, fixed.split("\\.").length - 1));
        }
        if (sign.equals("~")) return between(version, wanted, next(parts(wanted)[0], Math.min(1, parts(wanted)[0].split("\\.").length - 1)));
        if (sign.equals("^")) return between(version, wanted, next(parts(wanted)[0], 0));
        Integer c = compare(version, wanted);
        if (c == null) return null;
        switch (sign) {
            case ">=": return c >= 0;
            case "<=": return c <= 0;
            case ">": return c > 0;
            case "<": return c < 0;
            default: return c == 0;
        }
    }

    /** The end of a range: one more at the given place, "1.20.1" at 1 gives "1.21-". */
    private static String next(String version, int place) {
        List<Long> n = numbers(version);
        if (n == null) return "?";
        StringBuilder out = new StringBuilder();
        for (int i = 0; i <= place; i++) out.append(i > 0 ? "." : "").append(i == place ? n.get(i) + 1 : n.get(i));
        return out + "-";
    }

    private static Boolean between(String version, String from, String to) {
        Integer a = compare(version, from), b = compare(version, to);
        if (a != null && a < 0 || b != null && b >= 0) return false;
        return a == null || b == null ? null : Boolean.TRUE;
    }

    static Boolean maven(String version, String range) {
        if (range == null || range.contains("$")) return null;
        String r = range.trim();
        // a bare version is only a recommendation
        if (r.isEmpty() || "[(".indexOf(r.charAt(0)) < 0) return true;
        boolean unknown = false;
        int at = 0;
        while (at < r.length()) {
            int end = at + 1;
            while (end < r.length() && "])".indexOf(r.charAt(end)) < 0) end++;
            if (end >= r.length() || "[(".indexOf(r.charAt(at)) < 0) return null;
            String[] ends = r.substring(at + 1, end).split(",", -1);
            Boolean fits;
            if (ends.length == 1) {
                Integer c = compare(version, ends[0]);
                fits = c == null ? null : Boolean.valueOf(c == 0);
            } else {
                fits = end(version, ends[0].trim(), r.charAt(at) == '[', 1);
                Boolean upper = end(version, ends[1].trim(), r.charAt(end) == ']', -1);
                if (upper == Boolean.FALSE || fits == Boolean.FALSE) fits = Boolean.FALSE;
                else if (upper == null) fits = null;
            }
            if (fits == null) unknown = true;
            else if (fits) return true;
            at = end + 1;
            while (at < r.length() && (r.charAt(at) == ',' || r.charAt(at) == ' ')) at++;
        }
        return unknown ? null : Boolean.FALSE;
    }

    private static Boolean end(String version, String limit, boolean included, int side) {
        if (limit.isEmpty()) return Boolean.TRUE;
        Integer c = compare(version, limit);
        if (c == null) return null;
        return c * side > 0 || c == 0 && included ? Boolean.TRUE : Boolean.FALSE;
    }
}
