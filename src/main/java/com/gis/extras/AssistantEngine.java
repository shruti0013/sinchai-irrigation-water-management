package com.gis.extras;

import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Natural-language assistant for WRD. It understands a fixed set of question types, picks the matching READ-ONLY query
 * function, and answers from the database. There is no free SQL and nothing is ever written: the only functions it can call
 * are the ones in {@link AssistantData}. Every answer lists the functions it used, so the answer can be checked.
 *
 * It needs no external AI service. The same function set could later be given to a large language model as "tools" without
 * changing the database side.
 */
public final class AssistantEngine {
    private AssistantEngine() { }

    // ---------------------------------------------------------------- what the assistant may read (all read-only)
    public interface AssistantData {
        List<WuaRef> wuas() throws Exception;
        String[] defaultSeason() throws Exception;                                   // {season, year} of the latest cycles, or null
        Summary summary(String code, String season, int year) throws Exception;
        List<Summary> allSummaries(String season, int year) throws Exception;
        List<CycleRow> cycles(String season, int year) throws Exception;
        DamRow dam() throws Exception;
        List<List<String>> yearlyReleases() throws Exception;
        List<List<String>> yearsWithoutPlans() throws Exception;
        List<List<String>> yearsWithPlans() throws Exception;
        List<List<String>> weeklyRelease(String code, java.time.LocalDate start, java.time.LocalDate end) throws Exception;
        List<List<String>> cycleRelease(String code, String season, int year, int cycle) throws Exception;
        int countWuas() throws Exception;
        int countWuaUsers() throws Exception;
        int countWrdUsers() throws Exception;
        double requested(String code, String season, int year) throws Exception;
        List<RiskFlags.Out> risk(String season, int year) throws Exception;
    }
    public static final class WuaRef { public String code, name; public WuaRef(String c, String n) { code = c; name = n; } }
    public static final class Summary {
        public String code, name; public double entitlement, requested, approved, released, remaining, scheduledOpen;
    }
    public static final class CycleRow {
        public int no; public String start, end, status; public double available, scheduled, actual;
    }
    public static final class DamRow { public String time; public double level, live, gross, livePct, prevLive, prevPct; }

    public static final class Answer {
        public boolean ok = true;
        public boolean handled = true;
        public String text = "";
        public List<String> columns = new ArrayList<>();
        public List<List<String>> rows = new ArrayList<>();
        public List<String> used = new ArrayList<>();
    }

    private static final Pattern YEAR = Pattern.compile("\\b(20\\d{2})\\b");
    private static final Pattern WUA_NO = Pattern.compile("\\bwua\\s*#?\\s*0*(\\d{1,12})\\b");
    private static final Pattern CYCLE_NO = Pattern.compile("\\bcycle\\s*#?\\s*(\\d{1,2})\\b|\\b(\\d{1,2})(?:st|nd|rd|th)\\s+(?:release\\s+)?cycle\\b");

    public static Answer ask(String question, AssistantData data) {
        Answer a = new Answer();
        try {
            String q = question == null ? "" : question.trim().toLowerCase(Locale.ROOT);
            if (q.isEmpty()) { return say(a, "Ask me something such as: how much water is left for WUA 02?"); }
            if (has(q, "year") && has(q, "plan") && has(q, "not made", "missing", "without", "no plan")) {
                a.columns = List.of("Season year", "Season");
                a.rows = data.yearsWithoutPlans();
                return say(a, a.rows.isEmpty()
                        ? "Every season and year with approved demand has a saved plan, or there is no approved demand."
                        : "These seasons and years have approved demand and no saved seasonal plan.");
            }
            if (has(q, "year") && has(q, "plan") && has(q, "made", "saved", "created", "generated", "exist", "with plans")) {
                a.columns = List.of("Season year", "Season");
                a.rows = data.yearsWithPlans();
                return say(a, a.rows.isEmpty() ? "There are no saved seasonal plans."
                        : "These seasons and years have saved seasonal plans.");
            }
            if (has(q, "release") && has(q, "all the years", "all years", "by year", "each year", "year-wise")
                    && !has(q, "wua")) {
                a.columns = List.of("Season year", "Scheduled (MCM)", "Recorded actual (MCM)");
                a.rows = data.yearlyReleases();
                return say(a, a.rows.isEmpty() ? "No participating release entries were found."
                        : "Saved release totals by season year, excluding cancelled cycles. Recorded actuals include entries saved before cycle closure.");
            }
            if (has(q, "wua code", "code for", "code of")) {
                WuaRef w = findWua(q, data.wuas(), a);
                if (!a.ok) return a;
                return say(a, w == null ? "No matching WUA found. Please enter its full name." : w.name + " has WUA code " + w.code + ".");
            }
            if (has(q, "wua") && has(q, "release", "scheduled", "give", "deliver")) {
                if (q.matches(".*\\b\\d{1,2}\\s+(jan|feb|mar|apr|may|jun|jul|aug|sep|oct|nov|dec)[a-z]*\\b.*")
                        || q.matches(".*\\b\\d{4}-\\d{2}-\\d{2}\\b.*")) {
                    Matcher date = Pattern.compile("\\b(\\d{4}-\\d{2}-\\d{2})\\b").matcher(q);
                    if (!date.find()) return say(a, "Please give the date including the year in YYYY-MM-DD format.");
                    WuaRef w = findWua(q, data.wuas(), a);
                    if (!a.ok) return a;
                    if (w == null) return say(a, "Which WUA code should I look up?");
                    java.time.LocalDate start;
                    try { start = java.time.LocalDate.parse(date.group(1)).with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY)); }
                    catch (java.time.DateTimeException e) { return say(a, "Please enter a valid date."); }
                    var end = start.plusDays(6);
                    a.columns = List.of("Cycle", "Cycle dates", "Status", "Proposed (MCM)", "Scheduled (MCM)", "Actual (MCM)");
                    a.rows = data.weeklyRelease(w.code, start, end);
                    return say(a, "WUA " + w.code + " for " + start + " to " + end + ". "
                            + (a.rows.isEmpty() ? "No release entry found." : "Amounts are for the full cycle shown."));
                }
            }
            if (has(q, "this week", "next week", "last week") && has(q, "release", "scheduled", "deliver")) {
                WuaRef w = findWua(q, data.wuas(), a);
                if (!a.ok) return a;
                if (w == null) return say(a, "Which WUA? Please include its WUA code.");
                var start = java.time.LocalDate.now(java.time.ZoneId.of("Asia/Kolkata"))
                        .with(java.time.temporal.TemporalAdjusters.previousOrSame(java.time.DayOfWeek.MONDAY));
                if (q.contains("next week")) start = start.plusWeeks(1);
                if (q.contains("last week")) start = start.minusWeeks(1);
                var end = start.plusDays(6);
                a.columns = List.of("Cycle", "Cycle dates", "Status", "Proposed (MCM)", "Scheduled (MCM)", "Actual (MCM)");
                a.rows = data.weeklyRelease(w.code, start, end);
                a.used.add("weeklyRelease()");
                return say(a, "WUA " + w.code + ", " + start + " to " + end + ": "
                        + (a.rows.isEmpty() ? "No release entry found." : "Release entries for cycles overlapping this week (amounts are for the full cycle)."));
            }
            if (has(q, "help", "what can you", "examples", "what do you")) { return help(a); }
            Matcher cycle = CYCLE_NO.matcher(q.replaceAll("\\bweek\\s+#?\\s*(\\d{1,2})\\b", "cycle $1"));
            if (cycle.find()) {
                Matcher yearMatch = YEAR.matcher(q);
                String season = q.contains("kharif") ? "Kharif" : q.contains("rabi") ? "Rabi" : q.contains("summer") ? "Summer" : "";
                if (season.isEmpty() || !yearMatch.find()) return say(a, "Please include the season and year, for example Rabi 2024.");
                int year = Integer.parseInt(yearMatch.group(1));
                int number = Integer.parseInt(cycle.group(1) == null ? cycle.group(2) : cycle.group(1));
                WuaRef w = findWua(q, data.wuas(), a);
                if (!a.ok) return a;
                if (w == null && has(q, "wua") && !has(q, "all wua")) return say(a, "Which WUA code should I look up?");
                if (w == null) {
                    for (CycleRow row : data.cycles(season, year)) {
                        if (row.no == number && !"CANCELLED".equals(row.status)) {
                            return say(a, season + " " + year + ", cycle " + number + " (" + row.start + " to "
                                    + row.end + ", " + row.status + "): total scheduled release " + mcm(row.scheduled) + ".");
                        }
                    }
                    return say(a, "No active release cycle " + number + " found for " + season + " " + year + ".");
                }
                a.columns = List.of("Cycle dates", "Status", "Proposed (MCM)", "Scheduled (MCM)", "Actual (MCM)");
                a.rows = data.cycleRelease(w.code, season, year, number);
                return say(a, "WUA " + w.code + ", " + season + " " + year + ", cycle " + number + "."
                        + (a.rows.isEmpty() ? " No release entry found." : ""));
            }
            Matcher planYear = YEAR.matcher(q);
            if (!has(q, "wua", "dam", "reservoir") && has(q, "release") && has(q, "planned", "scheduled", "how much", "total")
                    && has(q, "kharif", "rabi", "summer")) {
                String season = q.contains("kharif") ? "Kharif" : q.contains("rabi") ? "Rabi" : "Summer";
                boolean remaining = has(q, "left", "remaining", "still to release");
                if (!planYear.find()) return say(a, "Which year for " + season + "? For example, ask: How much water "
                        + (remaining ? "is left to release in " : "is scheduled to release in ") + season + " 2024?");
                int year = Integer.parseInt(planYear.group(1));
                if (remaining) {
                    List<Summary> summaries = data.allSummaries(season, year);
                    if (summaries.stream().noneMatch(row -> row.approved > 0)) {
                        return say(a, "No approved water records found for " + season + " " + year + ".");
                    }
                    return say(a, "Approved water still to release for " + season + " " + year + ": "
                            + mcm(summaries.stream().mapToDouble(row -> row.remaining).sum())
                            + " (after actual releases recorded in closed cycles).");
                }
                List<CycleRow> rows = data.cycles(season, year);
                if (rows.isEmpty()) return say(a, "No release cycles found for " + season + " " + year + ".");
                return say(a, "Recorded scheduled release for " + season + " " + year + ": "
                        + mcm(rows.stream().filter(c -> !"CANCELLED".equals(c.status)).mapToDouble(c -> c.scheduled).sum()) + ".");
            }
            // Dam water questions are unambiguous data lookups; do not send them to the project-text fallback.
            if (has(q, "dam", "reservoir", "gosikhurd") && has(q, "water", "much", "storage", "level", "how much", "updated", "latest reading")) {
                return dam(a, data, q);
            }
            if (has(q, "how many", "number of", "count", "total") && has(q, "wua", "water user association", "association")) {
                boolean accounts = has(q, "user", "login", "account", "registered");
                int count = accounts ? data.countWuaUsers() : data.countWuas();
                a.used.add(accounts ? "countWuaUsers()" : "countWuas()");
                a.text = accounts ? "There are " + count + " WUA user account(s) in the database." : "There are " + count + " WUAs in the database.";
                return a;
            }
            if (has(q, "how many", "number of", "count", "total") && has(q, "wrd")) {
                int count = data.countWrdUsers(); a.used.add("countWrdUsers()");
                return say(a, "There are " + count + " WRD user account(s) in the database.");
            }
            if (!isDatabaseQuestion(q)) { a.handled = false; return a; }

            String[] def = data.defaultSeason();
            String season = q.contains("kharif") ? "Kharif" : q.contains("rabi") ? "Rabi" : q.contains("summer") ? "Summer" : def == null ? null : def[0];
            Matcher ym = YEAR.matcher(q);
            Integer year = ym.find() ? Integer.valueOf(ym.group(1)) : (def == null ? null : Integer.valueOf(def[1]));

            if (has(q, "dam", "reservoir", "live storage", "gosikhurd")) { return dam(a, data, q); }
            if (season == null || year == null) { return say(a, "There are no release cycles yet, so there is nothing to report for a season."); }
            String label = season + " " + year;

            List<WuaRef> all = data.wuas();
            WuaRef w = findWua(q, all, a);
            if (!a.ok) { return a; }

            if (w == null && has(q, "risk", "short", "shortfall", "miss", "behind", "likely")) { return risk(a, data, season, year); }
            if (w == null && has(q, "fulfil", "complete", "finished", "done") && has(q, "which", "who", "list", "all", "any")) { return fulfilled(a, data, season, year); }
            if (w == null && (has(q, "cycles", "release cycles", "rotations") || CYCLE_NO.matcher(q).find() || has(q, "water available", "available water", "latest cycle", "current cycle"))) {
                return cycles(a, data, season, year, q);
            }
            if (w == null && has(q, "total", "overall", "all wua", "everyone", "all of them", "summary", "status")) { return overall(a, data, season, year); }
            if (w == null) {
                a.handled = false;
                return a;
            }

            Summary s = data.summary(w.code, season, year);
            a.used.add("summary(" + w.code + ", " + label + ")");
            if (s == null || s.approved <= 0 && s.entitlement <= 0) {
                return say(a, w.name + " (" + w.code + ") has no approved water quantity or entitlement for " + label + ".");
            }
            String who = w.name + " (WUA " + w.code + ")";
            if (has(q, "remaining", "left", "pending", "still need", "balance", "yet to")) {
                return say(a, who + " still has " + mcm(s.remaining) + " to receive in " + label + ": approved " + mcm(s.approved) + ", released so far (closed cycles) " + mcm(s.released) + ".");
            }
            if (has(q, "approved", "sanction", "allot", "allocated")) {
                return say(a, "The approved quantity for " + who + " in " + label + " is " + mcm(s.approved) + ".");
            }
            if (has(q, "requested", "request", "demand", "asked for")) {
                double requested = data.requested(w.code, season, year);
                a.used.add("requested(" + w.code + ", " + label + ")");
                return say(a, "The total water requested by " + who + " for " + label + " is " + mcm(requested) + ".");
            }
            if (has(q, "entitle")) {
                return say(a, "The entitlement of " + who + " for " + label + " is " + mcm(s.entitlement) + ".");
            }
            if (has(q, "released", "received", "delivered", "given", "supplied", "got")) {
                return say(a, who + " has received " + mcm(s.released) + " in closed cycles of " + label + " (" + pct(s.released, s.approved) + " of its approved quantity).");
            }
            if (has(q, "scheduled", "planned", "upcoming", "next")) {
                return say(a, who + " has " + mcm(s.scheduledOpen) + " scheduled in cycles that are not closed yet (" + label + ").");
            }
            say(a, "Position of " + who + " for " + label + ":");
            a.columns = List.of("Item", "MCM");
            a.rows.add(List.of("Entitlement", f(s.entitlement)));
            a.rows.add(List.of("Approved", f(s.approved)));
            a.rows.add(List.of("Released (closed cycles)", f(s.released)));
            a.rows.add(List.of("Scheduled, not closed yet", f(s.scheduledOpen)));
            a.rows.add(List.of("Remaining", f(s.remaining)));
            return a;
        } catch (Exception e) {
            a.ok = false;
            a.text = "I could not read the data (" + e.getMessage() + ").";
            return a;
        }
    }

    // ---------------------------------------------------------------- answers
    private static boolean isDatabaseQuestion(String q) {
        if (has(q, "how does", "how is", "explain", "describe", "source code", "which file", "workflow", "architecture", "algorithm")) {
            return false;
        }
        boolean amountOrStatus = has(q, "remaining", "left", "pending", "balance", "approved", "sanction", "allot", "allocated",
                "entitle", "requested", "request", "demand", "released", "received", "delivered", "supplied", "scheduled", "planned", "fulfilled", "shortfall", "risk");
        boolean damReading = has(q, "dam", "reservoir", "gosikhurd") && (has(q, "level", "live storage", "gross storage", "reading", "latest", "current", "available") || has(q, "water", "much"));
        boolean cycleData = (has(q, "cycle", "cycles", "rotation") || CYCLE_NO.matcher(q).find())
                && has(q, "show", "list", "status", "available", "scheduled", "actual", "date", "water", "release");
        boolean asksForMeasurement = has(q, "how much", "how many", "what is the", "which", "who", "top", "list", "show", "summary", "status");
        boolean wuaData = (WUA_NO.matcher(q).find() || has(q, "wua", "all wuas", "all wua", "everyone"))
                && amountOrStatus;
        boolean namedWuaData = amountOrStatus && asksForMeasurement;
        boolean groupData = has(q, "overall status", "overall summary", "all wuas", "which wuas", "who has", "top wua")
                && (amountOrStatus || has(q, "summary", "status", "fulfilled"));
        return damReading || cycleData || wuaData || namedWuaData || groupData;
    }

    private static Answer help(Answer a) {
        say(a, "I answer from the database, read-only. Examples:");
        a.columns = List.of("Ask");
        for (String s : new String[] {
                "How much water is left for WUA 02?",
                "How much has Krushi Vikas received in Rabi 2026?",
                "What is the approved quantity of WUA 03?",
                "Which WUAs are fulfilled?",
                "Which WUAs are at risk of a shortfall?",
                "Show the release cycles",
                "How much water is available in cycle 5?",
                "What is the dam level?",
                "Give me the overall status" }) { a.rows.add(List.of(s)); }
        return a;
    }

    private static Answer dam(Answer a, AssistantData data, String question) throws Exception {
        DamRow d = data.dam();
        a.used.add("dam()");
        if (d == null) { return say(a, "No dam reading has been stored yet."); }
        if (has(question, "last year", "previous year", "prev year", "previous year's")) {
            return say(a, String.format(Locale.ROOT, "Latest observation: this year's live storage is %.3f MCM; the recorded previous-year live storage is %.3f MCM (%.2f%%).", d.live, d.prevLive, d.prevPct));
        }
        return say(a, String.format(Locale.ROOT, "Latest dam reading (%s): live storage %.3f MCM; gross storage %.3f MCM; reservoir level %.2f m (live storage %.2f%%).", d.time, d.live, d.gross, d.level, d.livePct));
    }

    private static Answer risk(Answer a, AssistantData data, String season, int year) throws Exception {
        List<RiskFlags.Out> r = data.risk(season, year);
        a.used.add("risk(" + season + " " + year + ")");
        a.columns = List.of("WUA", "Risk", "Remaining (MCM)", "Why");
        int flagged = 0;
        for (RiskFlags.Out o : r) {
            if (o.level.equals("HIGH") || o.level.equals("MEDIUM")) {
                flagged++;
                a.rows.add(List.of(o.name + " (" + o.code + ")", o.level, f(o.remaining), o.reason));
            }
        }
        return say(a, flagged == 0 ? "No WUA is currently flagged as likely to finish " + season + " " + year + " short."
                                   : flagged + " WUA(s) are likely to finish " + season + " " + year + " short of their approved quantity:");
    }

    private static Answer fulfilled(Answer a, AssistantData data, String season, int year) throws Exception {
        List<Summary> l = data.allSummaries(season, year);
        a.used.add("allSummaries(" + season + " " + year + ")");
        a.columns = List.of("WUA", "Approved (MCM)", "Released (MCM)");
        for (Summary s : l) {
            if (s.approved > 0 && s.remaining <= 0.0005) { a.rows.add(List.of(s.name + " (" + s.code + ")", f(s.approved), f(s.released))); }
        }
        return say(a, a.rows.isEmpty() ? "No WUA has received its full approved quantity in " + season + " " + year + " yet."
                                       : a.rows.size() + " WUA(s) have received their full approved quantity in " + season + " " + year + ":");
    }

    private static Answer cycles(Answer a, AssistantData data, String season, int year, String q) throws Exception {
        List<CycleRow> l = data.cycles(season, year);
        a.used.add("cycles(" + season + " " + year + ")");
        if (l.isEmpty()) { return say(a, "There are no release cycles for " + season + " " + year + "."); }
        Matcher m = CYCLE_NO.matcher(q);
        a.columns = List.of("Cycle", "Dates", "Status", "Available (MCM)", "Scheduled (MCM)", "Actual (MCM)");
        if (m.find()) {
            int no = Integer.parseInt(m.group(1) == null ? m.group(2) : m.group(1));
            for (CycleRow c : l) {
                if (c.no == no) {
                    a.rows.add(List.of(String.valueOf(c.no), c.start + " to " + c.end, c.status, f(c.available), f(c.scheduled), f(c.actual)));
                    return say(a, "Cycle " + no + " of " + season + " " + year + " has " + mcm(c.available) + " available (status " + c.status + ").");
                }
            }
            a.columns = new ArrayList<>();
            return say(a, "There is no cycle " + no + " in " + season + " " + year + ".");
        }
        for (CycleRow c : l) { a.rows.add(List.of(String.valueOf(c.no), c.start + " to " + c.end, c.status, f(c.available), f(c.scheduled), f(c.actual))); }
        return say(a, l.size() + " release cycle(s) in " + season + " " + year + ":");
    }

    private static Answer overall(Answer a, AssistantData data, String season, int year) throws Exception {
        List<Summary> l = data.allSummaries(season, year);
        a.used.add("allSummaries(" + season + " " + year + ")");
        a.columns = List.of("WUA", "Approved", "Released", "Remaining", "% released");
        double ta = 0, tr = 0, tm = 0;
        for (Summary s : l) {
            if (s.approved <= 0) { continue; }
            ta += s.approved; tr += s.released; tm += s.remaining;
            a.rows.add(List.of(s.name + " (" + s.code + ")", f(s.approved), f(s.released), f(s.remaining), pct(s.released, s.approved)));
        }
        if (a.rows.isEmpty()) { return say(a, "No WUA has an approved quantity for " + season + " " + year + "."); }
        return say(a, String.format(Locale.ROOT, "%s %d: approved %s, released %s (%s), remaining %s.", season, year, mcm(ta), mcm(tr), pct(tr, ta), mcm(tm)));
    }

    // ---------------------------------------------------------------- helpers
    private static WuaRef findWua(String q, List<WuaRef> all, Answer a) {
        Matcher m = WUA_NO.matcher(q);
        if (m.find()) {
            String n = strip(m.group(1));
            for (WuaRef w : all) { if (strip(w.code).equals(n)) { return w; } }
            a.ok = false; a.text = "I could not find a WUA with the number " + m.group(1) + ".";
            return null;
        }
        // name match: the WUA whose name shares the most words with the question wins; a tie is ambiguous
        List<WuaRef> hits = new ArrayList<>();
        int best = 0;
        for (WuaRef w : all) {
            int score = 0;
            for (String tok : (w.name == null ? "" : w.name.toLowerCase(Locale.ROOT)).split("[^a-z0-9]+")) {
                if (tok.length() >= 5 && !tok.equals("water") && !tok.equals("users") && !tok.equals("association") && q.contains(tok)) { score++; }
            }
            if (score > best) { best = score; hits.clear(); hits.add(w); } else if (score == best && score > 0) { hits.add(w); }
        }
        if (hits.size() == 1) { return hits.get(0); }
        if (hits.size() > 1) {
            StringBuilder b = new StringBuilder("More than one WUA matches: ");
            for (int i = 0; i < hits.size(); i++) { b.append(i > 0 ? ", " : "").append(hits.get(i).name).append(" (").append(hits.get(i).code).append(")"); }
            a.ok = false; a.text = b.append(". Please use the WUA number.").toString();
        }
        return null;
    }

    private static String strip(String s) { String t = s.replaceFirst("^0+", ""); return t.isEmpty() ? "0" : t; }
    private static boolean has(String q, String... words) { for (String w : words) { if (q.contains(w)) { return true; } } return false; }
    private static Answer say(Answer a, String t) { a.text = t; return a; }
    private static String f(double v) { return String.format(Locale.ROOT, "%.3f", v); }
    private static String mcm(double v) { return f(v) + " MCM"; }
    private static String pct(double a, double b) { return b <= 0 ? "0.0 %" : String.format(Locale.ROOT, "%.1f %%", a / b * 100); }
}
