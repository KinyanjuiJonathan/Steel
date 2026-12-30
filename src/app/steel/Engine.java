package app.steel;

import java.util.Calendar;
import java.util.TimeZone;

/** All the time rules. No Android code here, so it can be tested on a computer. */
class Engine {
    static final int FREE = 0, QUICK = 1, HOT = 2;
    enum Act { NONE, GATE, LOCKED_WORK, LOCKED_COLD, SESSION_OVER, WENT_COLD, REMIND }
    static final long MIN = 60000L, GRACE = 2 * MIN, QUICK_REMIND = 10 * MIN, WORK_REMIND = 20 * MIN;

    long limit = 90 * MIN, pendingLimit = 0, used = 0, workUntil = 0;
    int resetHour = 5;
    String day = "";
    boolean tracked = false, wentCold = false;

    String sessionPkg; long sessionLeft, sessionLeftAt;
    String visitPkg; long visit, visitLeftAt, nextRemind;
    String fg; int fgKind = FREE;

    interface DayLog { void closed(String day, long used, long limit, boolean good); }
    DayLog log;

    static String dayKey(long now, int resetHour, TimeZone tz) {
        Calendar c = Calendar.getInstance(tz);
        c.setTimeInMillis(now);
        c.add(Calendar.HOUR_OF_DAY, -resetHour);
        return String.format(java.util.Locale.US, "%04d-%02d-%02d",
                c.get(Calendar.YEAR), c.get(Calendar.MONTH) + 1, c.get(Calendar.DAY_OF_MONTH));
    }

    /** Starts a new day when the morning reset has passed. */
    boolean roll(long now) {
        String k = dayKey(now, resetHour, TimeZone.getDefault());
        if (k.compareTo(day) <= 0) return false;
        if (day.length() > 0 && tracked && log != null) log.closed(day, used, limit, !wentCold);
        day = k; used = 0; wentCold = false; tracked = false; sessionPkg = null;
        if (pendingLimit > 0) { limit = pendingLimit; pendingLimit = 0; }
        return true;
    }

    long remaining() { return Math.max(0, limit - used); }
    boolean cold() { return remaining() <= 0; }
    boolean working(long now) { return now < workUntil; }

    // Work Mode cannot be ended, except in a short window that opens every few hours.
    static final long WINDOW = 5 * MIN;
    long workFrom = 0, breakEvery = 180 * MIN;
    int keptGoing = 0; // the last window answered with "keep working"

    void startWork(long ms, long now) {
        if (working(now)) return;
        workFrom = now; workUntil = now + ms; keptGoing = 0;
    }

    private int window(long now) {
        if (!working(now) || now < workFrom) return 0;
        long gone = now - workFrom;
        return gone % breakEvery < WINDOW ? (int) (gone / breakEvery) : 0;
    }

    boolean mayEndWork(long now) { int w = window(now); return w > 0 && w != keptGoing; }
    void keepWorking(long now) { int w = window(now); if (w > 0) keptGoing = w; }
    boolean endWork(long now) { if (!mayEndWork(now)) return false; workUntil = 0; return true; }

    /** When the next window opens, or 0 if Work Mode finishes first. */
    long nextWindow(long now) {
        if (!working(now)) return 0;
        long t = workFrom + (Math.max(0, now - workFrom) / breakEvery + 1) * breakEvery;
        return t < workUntil ? t : 0;
    }

    /** Lower limits apply now. Higher ones wait for tomorrow once today's time has started. */
    void setLimit(long ms) {
        if (ms <= limit || used < MIN) { limit = ms; pendingLimit = 0; if (cold()) wentCold = true; }
        else pendingLimit = ms;
    }

    Act enter(String pkg, int kind, long now) {
        roll(now);
        tracked = true;
        if (!pkg.equals(fg)) leave(now);
        fg = pkg; fgKind = kind;
        if (kind == QUICK) {
            if (!pkg.equals(visitPkg) || now - visitLeftAt > MIN) {
                visitPkg = pkg; visit = 0; nextRemind = working(now) ? WORK_REMIND : QUICK_REMIND;
            }
            visitLeftAt = now;
            return Act.NONE;
        }
        return kind == HOT ? check(now) : Act.NONE;
    }

    private Act check(long now) {
        if (working(now)) return Act.LOCKED_WORK;
        if (cold()) return Act.LOCKED_COLD;
        if (fg.equals(sessionPkg) && sessionLeft > 0 && now - sessionLeftAt <= GRACE) {
            sessionLeftAt = now;
            return Act.NONE;
        }
        sessionPkg = null;
        return Act.GATE;
    }

    void startSession(long ms, long now) {
        sessionPkg = fg; sessionLeft = Math.min(ms, remaining()); sessionLeftAt = now;
    }

    void leave(long now) {
        if (fg == null) return;
        if (fg.equals(sessionPkg)) sessionLeftAt = now;
        if (fg.equals(visitPkg)) visitLeftAt = now;
        fg = null; fgKind = FREE;
    }

    /** Called about once a second while a timed app is on screen. */
    Act tick(long dt, long now) {
        if (roll(now)) { tracked = true; if (fgKind == HOT) return check(now); }
        if (fgKind == QUICK) {
            visit += dt; visitLeftAt = now;
            if (visit >= nextRemind) {
                nextRemind = working(now) ? visit + WORK_REMIND : Long.MAX_VALUE;
                return Act.REMIND;
            }
            return Act.NONE;
        }
        if (fgKind != HOT) return Act.NONE;
        if (working(now)) return Act.LOCKED_WORK;
        if (sessionPkg == null) return cold() ? Act.LOCKED_COLD : Act.GATE;
        used += dt; sessionLeft -= dt; sessionLeftAt = now;
        if (cold()) { wentCold = true; sessionPkg = null; return Act.WENT_COLD; }
        if (sessionLeft <= 0) { sessionPkg = null; return Act.SESSION_OVER; }
        return Act.NONE;
    }
}
