package app.steel;

import java.util.Calendar;

/** When Kid Mode starts by itself. No Android code here. */
class Sched {
    static final int OFF = 0, DAILY = 1, WEEKDAYS = 2, WEEKEND = 3;
    static final String[] NAMES = {"Off", "Every day", "Monday to Friday", "Saturday and Sunday"};

    static String date(long now) {
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        return c.get(Calendar.YEAR) + "-" + c.get(Calendar.DAY_OF_YEAR);
    }

    /** Milliseconds Kid Mode should run for from now, or 0. Times are minutes after midnight. It starts once a day. */
    static long due(long now, int days, int from, int to, String done) {
        if (days == OFF || date(now).equals(done)) return 0;
        Calendar c = Calendar.getInstance();
        c.setTimeInMillis(now);
        int d = c.get(Calendar.DAY_OF_WEEK);
        boolean end = d == Calendar.SATURDAY || d == Calendar.SUNDAY;
        if (days == WEEKDAYS && end || days == WEEKEND && !end) return 0;
        int m = c.get(Calendar.HOUR_OF_DAY) * 60 + c.get(Calendar.MINUTE);
        if (m < from || m >= to) return 0;
        return (to - m) * 60000L - c.get(Calendar.SECOND) * 1000L - c.get(Calendar.MILLISECOND);
    }

    static String clock(int m) { return m / 60 + ":" + (m % 60 < 10 ? "0" : "") + m % 60; }
}
