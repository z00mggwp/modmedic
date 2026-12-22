package modmedic;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

/** The part of TOML that mods.toml files use: tables, lists of tables, strings, numbers, true and false. */
final class Toml {
    private final String text;
    private int at;

    private Toml(String text) {
        this.text = text;
    }

    static Map<String, Object> parse(String text) {
        return new Toml(text.startsWith("\uFEFF") ? text.substring(1) : text).file();
    }

    private IllegalArgumentException error(String what) {
        int line = 1;
        for (int i = 0; i < at && i < text.length(); i++) if (text.charAt(i) == '\n') line++;
        return new IllegalArgumentException(what + " in line " + line);
    }

    private void space(boolean lines) {
        while (at < text.length()) {
            char c = text.charAt(at);
            if (c == '#') {
                while (at < text.length() && text.charAt(at) != '\n') at++;
            } else if (c == ' ' || c == '\t' || c == '\r' || lines && c == '\n') {
                at++;
            } else {
                return;
            }
        }
    }

    private Map<String, Object> file() {
        Map<String, Object> root = new LinkedHashMap<>();
        Map<String, Object> table = root;
        while (true) {
            space(true);
            if (at >= text.length()) return root;
            if (text.charAt(at) == '[') {
                boolean list = text.startsWith("[[", at);
                at += list ? 2 : 1;
                List<String> path = path();
                String end = list ? "]]" : "]";
                if (!text.startsWith(end, at)) throw error("'" + end + "' is missing");
                at += end.length();
                table = open(root, path, list);
            } else {
                pair(table);
            }
            space(false);
            if (at < text.length() && text.charAt(at) != '\n') throw error("unexpected '" + text.charAt(at) + "'");
        }
    }

    private void pair(Map<String, Object> table) {
        List<String> path = path();
        if (at >= text.length() || text.charAt(at) != '=') throw error("'=' is missing");
        at++;
        space(false);
        Object value = value();
        open(table, path.subList(0, path.size() - 1), false).put(path.get(path.size() - 1), value);
    }

    @SuppressWarnings("unchecked")
    private Map<String, Object> open(Map<String, Object> from, List<String> path, boolean list) {
        Map<String, Object> table = from;
        for (int i = 0; i < path.size(); i++) {
            Object next = table.get(path.get(i));
            boolean last = i == path.size() - 1;
            if (last && list) {
                if (!(next instanceof List)) table.put(path.get(i), next = new ArrayList<Object>());
                Map<String, Object> entry = new LinkedHashMap<>();
                ((List<Object>) next).add(entry);
                return entry;
            }
            if (next instanceof List && !((List<Object>) next).isEmpty()) next = ((List<Object>) next).get(((List<Object>) next).size() - 1);
            if (!(next instanceof Map)) table.put(path.get(i), next = new LinkedHashMap<String, Object>());
            table = (Map<String, Object>) next;
        }
        return table;
    }

    private List<String> path() {
        List<String> path = new ArrayList<>();
        while (true) {
            space(false);
            if (at >= text.length()) throw error("the file ends too early");
            char c = text.charAt(at);
            if (c == '"' || c == '\'') {
                path.add(string());
            } else {
                int start = at;
                while (at < text.length() && (Character.isLetterOrDigit(text.charAt(at)) || "_-${}".indexOf(text.charAt(at)) >= 0)) at++;
                if (at == start) throw error("a name is missing");
                path.add(text.substring(start, at));
            }
            space(false);
            if (at >= text.length() || text.charAt(at) != '.') return path;
            at++;
        }
    }

    private Object value() {
        if (at >= text.length()) throw error("a value is missing");
        char c = text.charAt(at);
        if (c == '"' || c == '\'') return string();
        if (c == '[') {
            List<Object> list = new ArrayList<>();
            at++;
            while (true) {
                space(true);
                if (at >= text.length()) throw error("']' is missing");
                if (text.charAt(at) == ']') break;
                if (text.charAt(at) == ',') at++;
                else list.add(value());
            }
            at++;
            return list;
        }
        if (c == '{') {
            Map<String, Object> table = new LinkedHashMap<>();
            at++;
            while (true) {
                space(true);
                if (at >= text.length()) throw error("'}' is missing");
                if (text.charAt(at) == '}') break;
                if (text.charAt(at) == ',') at++;
                else pair(table);
            }
            at++;
            return table;
        }
        int start = at;
        while (at < text.length() && "\r\n#,]} \t".indexOf(text.charAt(at)) < 0) at++;
        if (at == start) throw error("a value is missing");
        String word = text.substring(start, at);
        return word.equals("true") ? Boolean.TRUE : word.equals("false") ? Boolean.FALSE : word;
    }

    private String string() {
        char quote = text.charAt(at);
        String three = "" + quote + quote + quote;
        boolean lines = text.startsWith(three, at);
        String end = lines ? three : "" + quote;
        at += end.length();
        StringBuilder out = new StringBuilder();
        while (!text.startsWith(end, at)) {
            if (at >= text.length() || !lines && text.charAt(at) == '\n') throw error("a quote is not closed");
            char c = text.charAt(at++);
            if (c == '\\' && quote == '"' && at < text.length()) {
                c = text.charAt(at++);
                int known = "bfnrt".indexOf(c);
                if (known >= 0) c = "\b\f\n\r\t".charAt(known);
            }
            out.append(c);
        }
        at += end.length();
        return out.toString();
    }
}
