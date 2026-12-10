package com.gis.extras;

import java.util.List;

/** CSV text that opens correctly in Excel: quotes, commas and line breaks are escaped; cells starting with = + - @ are neutralised. */
public final class Csv {
    private Csv() { }

    public static String cell(Object o) {
        String s = o == null ? "" : o.toString();
        if (!s.isEmpty() && "=+-@".indexOf(s.charAt(0)) >= 0 && !s.matches("-?\\d+(\\.\\d+)?")) { s = "'" + s; }   // spreadsheet formula injection
        if (s.contains(",") || s.contains("\"") || s.contains("\n") || s.contains("\r")) { s = "\"" + s.replace("\"", "\"\"") + "\""; }
        return s;
    }

    public static String line(List<?> cells) {
        StringBuilder b = new StringBuilder();
        for (int i = 0; i < cells.size(); i++) { if (i > 0) { b.append(','); } b.append(cell(cells.get(i))); }
        return b.append("\r\n").toString();
    }
}
