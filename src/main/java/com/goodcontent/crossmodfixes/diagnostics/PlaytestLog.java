package com.goodcontent.crossmodfixes.diagnostics;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.io.ByteArrayInputStream;
import java.io.IOException;
import java.io.InputStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.function.LongSupplier;
import java.util.function.Supplier;

/** Repository-local copy of the bounded playtest contract. No native objects or gameplay RNG. */
public final class PlaytestLog {
    public static final int MAX_RECORD = 2048;
    private static final long WINDOW = 30_000_000_000L;
    private static final long TRACE_WINDOW = 60_000_000_000L;
    private static final String PROCESS = processId();
    public record Context(String side, String dimension, long tick, String subject, String pos) {
        public static Context common() { return new Context("common", "", -1, "", ""); }
        public static Context server(String dimension, long tick) { return new Context("server", dimension, tick, "", ""); }
        public static Context client(String dimension, long tick) { return new Context("client", dimension, tick, "", ""); }
    }
    /** Injectable pure sink for deterministic owner-local tests. Level: INFO, DEBUG, TRACE. */
    public interface Sink {
        boolean enabled(String category, String level);
        void write(String category, String level, String message);
    }
    private static final class NativeSink implements Sink {
        private final String name;
        private final Map<String, Logger> loggers = new LinkedHashMap<>();
        NativeSink(String mod) { name = "bc.playtest." + mod; }
        private synchronized Logger logger(String category) {
            String key = code(category);
            if (!loggers.containsKey(key) && loggers.size() >= 31) key = "other";
            return loggers.computeIfAbsent(key, k -> LoggerFactory.getLogger(name + "." + k));
        }
        public boolean enabled(String category, String level) {
            Logger logger = logger(category);
            return switch (level) { case "TRACE" -> logger.isTraceEnabled(); case "DEBUG" -> logger.isDebugEnabled(); default -> logger.isInfoEnabled(); };
        }
        public void write(String category, String level, String message) {
            Logger logger = logger(category);
            switch (level) { case "TRACE" -> logger.trace(message); case "DEBUG" -> logger.debug(message); default -> logger.info(message); }
        }
    }
    private final String mod;
    private final Sink sink;
    private final LongSupplier clock;
    private final String focusDimension, focusSubject, focusPos;
    private final boolean validFocus;
    private static final class Window {
        final Map<String, Long> reasons = new LinkedHashMap<>();
        long start, attempted, emitted, suppressed, overflow;
        Window(long start) { this.start = start; }
    }
    private final Map<String, Window> windows;
    private double tokens = 20;
    private long refill;
    private long traceStart;
    private int traceRecords;
    private boolean traceStarted, traceNotice, announced;

    public PlaytestLog(String mod) { this(mod, new NativeSink(mod), System::nanoTime, System.getProperties()); }
    public PlaytestLog(String mod, Sink sink, LongSupplier clock, java.util.Properties properties) {
        this.mod = code(mod); this.sink = sink; this.clock = clock;
        refill = clock.getAsLong();
        windows = Map.of("common", new Window(refill), "client", new Window(refill), "server", new Window(refill));
        String prefix = "bc.playtest.trace." + this.mod;
        focusDimension = properties.getProperty(prefix + ".dimension", "");
        focusSubject = properties.getProperty(prefix + ".subject", "");
        focusPos = properties.getProperty(prefix + ".pos", "");
        boolean subject = validUuid(focusSubject);
        boolean position = validPosition(focusPos);
        validFocus = focusDimension.matches("[a-z0-9_.-]+:[a-z0-9_./-]+")
            && ((subject && focusPos.isEmpty()) || (position && focusSubject.isEmpty()));
    }
    /** Call only at initialization using the owning Forge ModFile's exact metadata path. */
    public String sourceIdentity(Path metadata) {
        if (metadata == null) return "UNKNOWN";
        try (InputStream input = Files.newInputStream(metadata)) { return sourceIdentity(input); }
        catch (IOException | RuntimeException unavailable) { return "UNKNOWN"; }
    }
    /** Bounded metadata parser; never search another mod's classloader resources for this name. */
    public String sourceIdentity(InputStream input) {
        if (input == null) return "UNKNOWN";
        try {
            byte[] bytes = input.readNBytes(16_385);
            if (bytes.length > 16_384) return "UNKNOWN";
            java.util.Properties values = new java.util.Properties();
            values.load(new ByteArrayInputStream(bytes));
            String commit = values.getProperty("commit", "");
            return "bc.custom_mod_source.v1".equals(values.getProperty("schema"))
                && mod.equals(values.getProperty("mod_id"))
                && !values.getProperty("repository", "").isBlank()
                && commit.matches("(?:[a-f0-9]{40}|[a-f0-9]{64})") ? commit : "UNKNOWN";
        } catch (IOException | RuntimeException unavailable) { return "UNKNOWN"; }
    }
    public boolean enabled(String category) { return sink.enabled(category, "DEBUG"); }
    public synchronized boolean traceEnabled(String category) {
        if (!sink.enabled(category, "TRACE")) return false;
        return traceAllowed(Context.common(), clock.getAsLong());
    }
    private boolean traceAllowed(Context context, long now) {
        String reason = !validFocus ? "focus_required"
                : traceStarted && (now - traceStart >= TRACE_WINDOW || traceRecords >= 1000) ? "trace_expired" : null;
        if (reason == null) return true;
        if (!traceNotice && sink.enabled("status", "INFO")) {
            sink.write("status", "INFO", bounded(base("logging.trace", context, "disabled", reason)));
            traceNotice = true;
        }
        return false;
    }
    private static String sideKey(String side) {
        return "server".equals(side) || "client".equals(side) ? side : "common";
    }
    public void status(String side) { status(side, "unknown", "unknown", () -> ""); }
    public synchronized void status(String side, String version, String source, Supplier<String> fields) {
        if (announced || !sink.enabled("status", "INFO")) return;
        announced = true;
        String mode = enabled("status") ? "debug" : "normal";
        sink.write("status", "INFO", bounded(base("logging.status", new Context(side, "", -1, "", ""), "ready", "initialized")
            + fields("mode", mode, "version", version, "source", source, "detail_per_minute", 120, "burst", 20,
                "max_keys", 256, "max_record", MAX_RECORD, "summary_seconds", 30, "trace_focus", validFocus)
            + safeFields(fields)));
    }
    /** Caller should guard enabled(category) before constructing native contexts or expensive suppliers. */
    public void event(String category, String event, String side, String result, String reason, Supplier<String> fields) {
        debug(category, event, new Context(side, "", -1, "", ""), result, reason, fields);
    }
    public void debug(String category, String event, Context context, String result, String reason, Supplier<String> fields) {
        record(category, event, context, result, reason, fields, false);
    }
    public void trace(String category, String event, Context context, String result, String reason, Supplier<String> fields) {
        record(category, event, context, result, reason, fields, true);
    }
    private synchronized void record(String category, String event, Context context, String result, String reason, Supplier<String> fields, boolean trace) {
        String level = trace ? "TRACE" : "DEBUG";
        if (!sink.enabled(category, level)) return;
        long now = clock.getAsLong();
        String side = sideKey(context.side());
        Window window = windows.get(side);
        if (now - window.start >= WINDOW) flush(side, window, now);
        if (trace) {
            if (!traceAllowed(context, now)) return;
            if (!focusDimension.equals(context.dimension()) || (!focusSubject.isEmpty() && !focusSubject.equals(context.subject()))
                || (!focusPos.isEmpty() && !focusPos.equals(context.pos()))) return;
            if (!traceStarted) { traceStarted = true; traceStart = now; }
        }
        window.attempted++;
        String key = code(category) + "." + code(event) + ":" + code(reason);
        if (window.reasons.containsKey(key)) window.reasons.merge(key, 1L, Long::sum);
        else if (aggregationKeys() < 256) window.reasons.put(key, 1L);
        else window.overflow++;
        long delta = Math.max(0, now - refill);
        tokens = Math.min(20, tokens + delta / 500_000_000.0);
        refill = now;
        if (tokens < 1) { window.suppressed++; return; }
        tokens -= 1;
        window.emitted++;
        if (trace) traceRecords++;
        sink.write(category, level, bounded(base(event, context, result, reason) + safeFields(fields)));
    }
    /** Call on an existing tick/event boundary; does no world work and never reads native state. */
    public synchronized void summary(String side) {
        long now = clock.getAsLong();
        String key = sideKey(side);
        Window window = windows.get(key);
        if (now - window.start >= WINDOW) flush(key, window, now);
        Window common = windows.get("common");
        if (window != common && now - common.start >= WINDOW) flush("common", common, now);
    }
    private void flush(String side, Window window, long now) {
        window.start = now;
        try {
            if (window.attempted == 0 || !sink.enabled("summary", "DEBUG")) return;
            String header = base("logging.summary", new Context(side, "", -1, "", ""), "observed", "window");
            StringBuilder detail = new StringBuilder(fields("attempted", window.attempted, "emitted", window.emitted,
                "suppressed", window.suppressed, "overflow", window.overflow, "keys", window.reasons.size()));
            int shown = 0; long other = 0;
            for (var entry : window.reasons.entrySet()) {
                String row = fields("key." + shown, entry.getKey(), "count." + shown, entry.getValue());
                if (shown < 8 && header.length() + detail.length() + row.length() <= MAX_RECORD - 40) {
                    detail.append(row);
                    shown++;
                } else other += entry.getValue();
            }
            detail.append(fields("other_reasons", other));
            sink.write("summary", "DEBUG", bounded(header + detail));
        } finally {
            window.attempted = window.emitted = window.suppressed = window.overflow = 0;
            window.reasons.clear();
        }
    }
    /** Clear only the ending side's window; shared rate allowance and focus do not rearm. */
    public synchronized void reset(String side) {
        String key = sideKey(side);
        flush(key, windows.get(key), clock.getAsLong());
    }
    public synchronized int aggregationKeys() { return windows.values().stream().mapToInt(w -> w.reasons.size()).sum(); }
    private String base(String event, Context context, String result, String reason) {
        return "BC_PLAYTEST schema=bc.playtest.v1" + fields("mod", mod, "event", code(event), "side", code(context.side()),
            "process", PROCESS, "result", code(result), "reason", code(reason))
            + (context.dimension() == null || context.dimension().isEmpty() ? "" : fields("dimension", context.dimension()))
            + (context.tick() < 0 ? "" : fields("tick", context.tick()))
            + (context.subject() == null || context.subject().isEmpty() ? "" : fields("subject", context.subject()))
            + (context.pos() == null || context.pos().isEmpty() ? "" : fields("pos", context.pos()));
    }
    public static String fields(Object... pairs) {
        StringBuilder out = new StringBuilder();
        for (int i = 0; i + 1 < pairs.length && out.length() < MAX_RECORD; i += 2)
            out.append(' ').append(code(String.valueOf(pairs[i]))).append('=').append(escape(String.valueOf(pairs[i + 1])));
        return out.toString();
    }
    private static String safeFields(Supplier<String> supplier) {
        if (supplier == null) return "";
        try { String value = supplier.get(); return value == null ? "" : " " + escapeRecord(value); }
        catch (RuntimeException diagnosticFailure) { return fields("diagnostic_fields", "unavailable"); }
    }
    private static String escapeRecord(String value) {
        StringBuilder result = new StringBuilder(Math.min(value.length(), MAX_RECORD));
        for (int i = 0; i < value.length() && result.length() < MAX_RECORD; i++) {
            char ch = value.charAt(i);
            if (ch == '\n') result.append("\\n"); else if (ch == '\r') result.append("\\r");
            else if (ch == '\t') result.append("\\t"); else if (Character.isISOControl(ch)) result.append('?'); else result.append(ch);
        }
        return result.toString();
    }
    private static String escape(String value) {
        String escaped = escapeRecord(value);
        return escaped.isEmpty() || escaped.chars().anyMatch(Character::isWhitespace)
            || escaped.indexOf('"') >= 0 || escaped.indexOf('\\') >= 0
            ? "\"" + escaped.replace("\\", "\\\\").replace("\"", "\\\"") + "\"" : escaped;
    }
    private static String code(String value) {
        if (value == null || value.isEmpty()) return "unknown";
        StringBuilder out = new StringBuilder(Math.min(96, value.length()));
        for (int i = 0; i < value.length() && out.length() < 96; i++) {
            char c = value.charAt(i); out.append(Character.isLetterOrDigit(c) || c == '_' || c == '-' || c == '.' || c == ':' ? c : '_');
        }
        return out.toString();
    }
    private static String bounded(String value) {
        if (value.length() <= MAX_RECORD) return value;
        String marker = " truncated=true";
        int end = 0;
        boolean quoted = false, escaped = false;
        for (int i = 0; i <= MAX_RECORD - marker.length(); i++) {
            char ch = value.charAt(i);
            if (escaped) escaped = false;
            else if (ch == '\\' && quoted) escaped = true;
            else if (ch == '"') quoted = !quoted;
            else if (ch == ' ' && !quoted) end = i;
        }
        return value.substring(0, end).stripTrailing() + marker;
    }
    private static boolean validPosition(String value) {
        String[] parts = value.split(",", -1);
        if (parts.length != 3) return false;
        try {
            for (String part : parts) if (!Integer.toString(Integer.parseInt(part)).equals(part)) return false;
            return true;
        } catch (NumberFormatException ignored) { return false; }
    }
    private static boolean validUuid(String value) {
        try { return UUID.fromString(value).toString().equals(value); } catch (IllegalArgumentException ignored) { return false; }
    }
    private static String processId() {
        synchronized (System.getProperties()) {
            String existing = System.getProperty("bc.playtest.process");
            if (existing != null && validUuid(existing)) return existing;
            String created = UUID.randomUUID().toString(); System.setProperty("bc.playtest.process", created); return created;
        }
    }
}
