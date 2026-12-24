package roboj.data;

import java.util.ArrayList;
import java.util.List;

/**
 * One SQL statement. SQLite only runs the first of a text and ignores the rest without a word, so
 * they are separated here. {@code parameters} is how many {@code ?} it has, or -1 if they have a
 * number or a name.
 */
record Statement(String sql, int parameters) {
    static Statement one(String sql) {
        List<Statement> all = all(sql);
        if (all.size() != 1) throw new IllegalArgumentException(all.isEmpty() ? "The SQL is empty" : "Write one statement at a time, not " + all.size() + ": " + sql.strip());
        return all.get(0);
    }

    static List<Statement> all(String sql) {
        List<Statement> out = new ArrayList<>();
        StringBuilder text = new StringBuilder();
        int parameters = 0, blocks = 0;
        boolean trigger = false;
        for (int i = 0; i < sql.length(); ) {
            int end = token(sql, i);
            String token = sql.substring(i, end);
            i = end;
            if (token.equals(";") && blocks == 0) {
                add(out, text, parameters);
                text.setLength(0);
                parameters = 0;
                trigger = false;
                continue;
            }
            if (token.startsWith("--") || token.startsWith("/*")) token = " ";
            else if (token.equals("?")) parameters = parameters < 0 ? -1 : parameters + 1;
            else if (token.matches("\\?\\d+|[:@$]\\w+")) parameters = -1;
            else if (token.equalsIgnoreCase("TRIGGER")) trigger = true;
            // The body of a trigger has its own statements, and may have CASE ... END inside.
            else if (trigger && (token.equalsIgnoreCase("BEGIN") || token.equalsIgnoreCase("CASE"))) blocks++;
            else if (trigger && token.equalsIgnoreCase("END") && blocks > 0) blocks--;
            text.append(token);
        }
        add(out, text, parameters);
        return out;
    }

    private static void add(List<Statement> out, StringBuilder text, int parameters) {
        String sql = text.toString().strip();
        if (!sql.isEmpty()) out.add(new Statement(sql, parameters));
    }

    /** Where the piece that starts at {@code i} ends: a word, a text between quotes, a comment or one symbol. */
    private static int token(String s, int i) {
        char c = s.charAt(i);
        if (s.startsWith("--", i)) return after(s, "\n", i + 2);
        if (s.startsWith("/*", i)) return after(s, "*/", i + 2);
        if (c == '\'' || c == '"' || c == '`') return after(s, String.valueOf(c), i + 1);
        if (c == '[') return after(s, "]", i + 1);
        int end = i + 1;
        if (c == '?' || c == ':' || c == '@' || c == '$' || Character.isLetterOrDigit(c) || c == '_') {
            while (end < s.length() && (Character.isLetterOrDigit(s.charAt(end)) || s.charAt(end) == '_')) end++;
        }
        return end;
    }

    private static int after(String s, String close, int from) {
        int at = s.indexOf(close, from);
        return at < 0 ? s.length() : at + close.length();
    }

    /** The arguments as SQLite stores them. */
    Object[] arguments(Object... args) {
        Object[] given = args == null ? new Object[] {null} : args;
        if (parameters >= 0 && given.length != parameters) {
            throw new IllegalArgumentException("The SQL has " + parameters + " ? and got " + given.length + (given.length == 1 ? " value: " : " values: ") + sql);
        }
        Object[] out = new Object[given.length];
        for (int i = 0; i < out.length; i++) out[i] = Values.toSql(given[i]);
        return out;
    }
}
