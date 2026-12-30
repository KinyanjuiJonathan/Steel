package app.steel;

/** Achievements and strong words. No Android code here. */
class Awards {
    static final int[] GOOD = {1, 3, 7, 14, 30, 60, 100, 365}, DONE = {1, 10, 25, 50, 100}, BREATH = {1, 10, 50}, LEVEL = {5, 10};
    static final String[] WORDS = {"UNBREAKABLE", "RELENTLESS", "IRONCLAD", "UNSHAKEN", "FORGED", "TITAN", "FEARLESS", "STEADFAST",
        "UNSTOPPABLE", "WARRIOR", "DISCIPLINED", "HARDENED", "CONQUEROR", "RESOLUTE", "INDOMITABLE", "TEMPERED", "LIONHEART", "UNYIELDING"};
    static final String[] KEYS = {"good", "guitar", "workout", "breath", "guitarLevel", "workoutLevel"};

    static int[] marks(String key) {
        return key.equals("good") ? GOOD : key.equals("breath") ? BREATH : key.endsWith("Level") ? LEVEL : DONE;
    }

    static String title(String key, int n) {
        if (key.equals("guitarLevel")) return "Guitar level " + n;
        if (key.equals("workoutLevel")) return "Workout level " + n;
        String one = key.equals("good") ? "good day" : key.equals("guitar") ? "guitar session" : key.equals("workout") ? "workout" : "breather";
        return n == 1 ? "First " + one : n + " " + one + "s";
    }

    static int total() { int t = 0; for (String k : KEYS) t += marks(k).length; return t; }
}
