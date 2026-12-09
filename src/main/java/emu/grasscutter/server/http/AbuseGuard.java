package emu.grasscutter.server.http;

import emu.grasscutter.Grasscutter;
import io.javalin.Javalin;
import io.javalin.http.Context;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Per-IP limits for the dispatch server. Keys on the socket address, never on X-Forwarded-For or
 * CF-Connecting-IP: nothing sits in front of this server, so those headers are whatever the
 * caller chose to send.
 */
public final class AbuseGuard {
    private static final long MINUTE = 60_000L, HOUR = 60 * MINUTE, DAY = 24 * HOUR;

    /** Any request per address per minute before a block (env DOTD_GUARD_REQUESTS). */
    private static final int REQUESTS_PER_MINUTE = envInt("DOTD_GUARD_REQUESTS", 1000);
    /** Password logins per address per minute before a block (env DOTD_GUARD_LOGINS). */
    private static final int LOGINS_PER_MINUTE = envInt("DOTD_GUARD_LOGINS", 1000);

    private static int envInt(String key, int fallback) {
        try { return Integer.parseInt(System.getenv().getOrDefault(key, "").trim()); }
        catch (NumberFormatException e) { return fallback; }
    }
    /** New accounts per address per day. */
    private static final int CREATIONS_PER_DAY = 3;

    private static final long REQUEST_BLOCK = 15 * MINUTE, LOGIN_BLOCK = HOUR;

    private static final ConcurrentHashMap<String, Window> requests = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Window> logins = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Window> creations = new ConcurrentHashMap<>();
    private static final ConcurrentHashMap<String, Long> blocked = new ConcurrentHashMap<>();
    private static final ThreadLocal<String> currentIp = new ThreadLocal<>();

    private static final class Window {
        long start;
        int count;
    }

    private AbuseGuard() {}

    /** Ends a request from a before-handler; Javalin 5 has no skipRemainingHandlers. */
    private static final class Rejected extends RuntimeException {
        final int status;

        Rejected(int status, String message) {
            super(message, null, false, false);
            this.status = status;
        }
    }

    public static void install(Javalin javalin) {
        javalin.before(AbuseGuard::before);
        // Registered for the exact class, so it wins over the server's catch-all Exception handler.
        javalin.exception(Rejected.class, (e, ctx) -> ctx.status(e.status).result(e.getMessage()));
        javalin.after(ctx -> currentIp.remove());
    }

    private static boolean loopback(String ip) {
        return ip.equals("127.0.0.1") || ip.equals("0:0:0:0:0:0:0:1") || ip.equals("::1");
    }

    /** DOTD_TRUSTED_IPS (comma-separated): addresses no rate limit ever applies to. */
    private static final java.util.Set<String> TRUSTED =
            java.util.Arrays.stream(System.getenv().getOrDefault("DOTD_TRUSTED_IPS", "").split(","))
                    .map(String::trim).filter(s -> !s.isEmpty())
                    .collect(java.util.stream.Collectors.toUnmodifiableSet());

    private static boolean exempt(String ip) {
        return loopback(ip) || TRUSTED.contains(ip);
    }

    private static void before(Context ctx) {
        String ip = ctx.ip();
        currentIp.set(ip);
        String path = ctx.path();

        // Load, database, thread-pool and memory diagnostics are for the operator only.
        if (path.startsWith("/api/") && !loopback(ip)) {
            throw new Rejected(404, "Not found");
        }
        if (exempt(ip)) return;

        long now = System.currentTimeMillis();
        Long until = blocked.get(ip);
        if (until != null) {
            if (until > now) {
                throw new Rejected(429, "Too many requests");
            }
            blocked.remove(ip);
        }

        if (!hit(requests, ip, MINUTE, REQUESTS_PER_MINUTE, now)) {
            block(ip, now, REQUEST_BLOCK, "more than " + REQUESTS_PER_MINUTE + " requests a minute");
            throw new Rejected(429, "Too many requests");
        }
        boolean login = path.endsWith("/login") || path.endsWith("/appLoginByPassword");
        if (login && !hit(logins, ip, MINUTE, LOGINS_PER_MINUTE, now)) {
            block(ip, now, LOGIN_BLOCK, "more than " + LOGINS_PER_MINUTE + " logins a minute");
            throw new Rejected(429, "Too many login attempts. Try again in an hour.");
        }
    }

    /**
     * Counts an account creation for the address of the request being handled. False when that
     * address has used its daily allowance, in which case no account should be created.
     */
    public static boolean allowAccountCreation() {
        String ip = currentIp.get();
        if (ip == null || exempt(ip)) return true;
        boolean ok = hit(creations, ip, DAY, CREATIONS_PER_DAY, System.currentTimeMillis());
        if (!ok) Grasscutter.getLogger().info("[Guard] {} refused a new account: daily limit.", ip);
        return ok;
    }

    private static boolean hit(
            ConcurrentHashMap<String, Window> map, String ip, long span, int limit, long now) {
        if (map.size() > 50_000) map.values().removeIf(w -> now - w.start > span);
        Window w = map.computeIfAbsent(ip, k -> new Window());
        synchronized (w) {
            if (now - w.start > span) {
                w.start = now;
                w.count = 0;
            }
            return ++w.count <= limit;
        }
    }

    private static void block(String ip, long now, long span, String why) {
        if (blocked.put(ip, now + span) == null)
            Grasscutter.getLogger()
                    .warn("[Guard] Blocked {} for {} min: {}.", ip, span / MINUTE, why);
    }
}
