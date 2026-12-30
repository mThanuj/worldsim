package worldsim.sim;

/** The game calendar: 1 tick is 1 day, 30 days make a month, 12 months make a 360-day year. */
public final class SimClock {

    public static final int DAYS_PER_MONTH = 30;
    public static final int MONTHS_PER_YEAR = 12;
    public static final int DAYS_PER_YEAR = DAYS_PER_MONTH * MONTHS_PER_YEAR;

    private long day;

    /** The current 0-based day number. */
    public long day() {
        return day;
    }

    public void advance() {
        day++;
    }

    /** 0-based year of the given day. */
    public static int year(long day) {
        return (int) Math.floorDiv(day, (long) DAYS_PER_YEAR);
    }

    /** 0-based month within the year, 0 to 11. */
    public static int monthOfYear(long day) {
        return (int) (Math.floorMod(day, (long) DAYS_PER_YEAR) / DAYS_PER_MONTH);
    }

    /** 0-based day within the month, 0 to 29. */
    public static int dayOfMonth(long day) {
        return (int) (Math.floorMod(day, (long) DAYS_PER_MONTH));
    }

    /** True if the given day is the last day of a year. */
    public static boolean isYearEnd(long day) {
        return Math.floorMod(day + 1, (long) DAYS_PER_YEAR) == 0;
    }

    /** Whole years lived by someone born on {@code birthDay}, as of {@code today}. */
    public static int ageYears(long birthDay, long today) {
        return (int) Math.floorDiv(today - birthDay, (long) DAYS_PER_YEAR);
    }

    /** A readable date such as "year 2, month 3, day 15" (1-based). */
    public String describe() {
        return describe(day);
    }

    /** The readable date of a day number, as in {@link #describe()}. */
    public static String describe(long day) {
        return "year " + (year(day) + 1) + ", month " + (monthOfYear(day) + 1) + ", day " + (dayOfMonth(day) + 1);
    }
}
