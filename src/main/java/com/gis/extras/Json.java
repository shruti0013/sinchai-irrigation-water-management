package com.gis.extras;

import java.math.BigDecimal;
import java.util.Collection;
import java.util.Map;

/** Tiny JSON writer (the project has no JSON library). Strings are escaped, decimals keep 3 places. */
public final class Json {
    private Json() { }

    public static String esc(String s) {
        if (s == null) { return "null"; }
        StringBuilder b = new StringBuilder("\"");
        for (int i = 0; i < s.length(); i++) {
            char c = s.charAt(i);
            switch (c) {
                case '"':  b.append("\\\""); break;
                case '\\': b.append("\\\\"); break;
                case '\n': b.append("\\n"); break;
                case '\r': b.append("\\r"); break;
                case '\t': b.append("\\t"); break;
                default:
                    if (c < 0x20) { b.append(String.format("\\u%04x", (int) c)); } else { b.append(c); }
            }
        }
        return b.append('"').toString();
    }

    public static String num(double d) {
        if (Double.isNaN(d) || Double.isInfinite(d)) { return "null"; }
        return BigDecimal.valueOf(d).setScale(3, java.math.RoundingMode.HALF_UP).toPlainString();
    }

    /** Converts Strings, numbers, booleans, null, Maps and Collections (recursively). */
    public static String of(Object o) {
        if (o == null) { return "null"; }
        if (o instanceof String) { return esc((String) o); }
        if (o instanceof BigDecimal) { return ((BigDecimal) o).toPlainString(); }
        if (o instanceof Double || o instanceof Float) { return num(((Number) o).doubleValue()); }
        if (o instanceof Number || o instanceof Boolean) { return o.toString(); }
        if (o instanceof Map) {
            StringBuilder b = new StringBuilder("{");
            boolean first = true;
            for (Map.Entry<?, ?> e : ((Map<?, ?>) o).entrySet()) {
                if (!first) { b.append(','); }
                first = false;
                b.append(esc(String.valueOf(e.getKey()))).append(':').append(of(e.getValue()));
            }
            return b.append('}').toString();
        }
        if (o instanceof Collection) {
            StringBuilder b = new StringBuilder("[");
            boolean first = true;
            for (Object x : (Collection<?>) o) {
                if (!first) { b.append(','); }
                first = false;
                b.append(of(x));
            }
            return b.append(']').toString();
        }
        return esc(o.toString());
    }
}
