package com.group3.fesnews.util;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;
import java.util.TimeZone;

/**
 * Thread-safe date/time formatting and boundary helpers.
 */
public final class DateTimeHelper {
    private static final ThreadLocal<SimpleDateFormat> DATE_FMT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault()));
    private static final ThreadLocal<SimpleDateFormat> SHORT_DATE_FMT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("dd/MM", Locale.getDefault()));
    private static final ThreadLocal<SimpleDateFormat> DATE_TIME_FMT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault()));
    private static final ThreadLocal<SimpleDateFormat> TIME_FMT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("HH:mm", Locale.getDefault()));
    private static final ThreadLocal<SimpleDateFormat> VI_DAY_FMT =
            ThreadLocal.withInitial(() -> new SimpleDateFormat("EEEE, dd/MM/yyyy", Locale.forLanguageTag("vi-VN")));

    private DateTimeHelper() {}

    public static String formatDate(long millis) {
        return DATE_FMT.get().format(new Date(millis));
    }

    public static String formatShortDate(long millis) {
        return SHORT_DATE_FMT.get().format(new Date(millis));
    }

    public static String formatDateTime(long millis) {
        return DATE_TIME_FMT.get().format(new Date(millis));
    }

    public static String formatTime(long millis) {
        return TIME_FMT.get().format(new Date(millis));
    }

    public static String formatVietnameseDay(long millis) {
        String value = VI_DAY_FMT.get().format(new Date(millis));
        if (!value.isEmpty()) {
            value = Character.toUpperCase(value.charAt(0)) + value.substring(1);
        }
        return value;
    }

    public static boolean isSameDay(long firstMillis, long secondMillis) {
        Calendar first = calendarOf(firstMillis);
        Calendar second = calendarOf(secondMillis);
        return first.get(Calendar.YEAR) == second.get(Calendar.YEAR)
                && first.get(Calendar.DAY_OF_YEAR) == second.get(Calendar.DAY_OF_YEAR);
    }

    public static boolean isSameYear(long firstMillis, long secondMillis) {
        return calendarOf(firstMillis).get(Calendar.YEAR) == calendarOf(secondMillis).get(Calendar.YEAR);
    }

    private static Calendar calendarOf(long millis) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(millis);
        return cal;
    }

    public static long startOfDay(long time) {
        return atDayBoundary(time, false);
    }

    public static long endOfDay(long time) {
        return atDayBoundary(time, true);
    }

    public static long withDate(long referenceMillis, int year, int monthIndex, int dayOfMonth) {
        Calendar cal = calendarOf(referenceMillis);
        cal.set(year, monthIndex, dayOfMonth, 0, 0, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public static long withTime(long referenceMillis, int hour, int minute) {
        Calendar cal = calendarOf(referenceMillis);
        cal.set(Calendar.HOUR_OF_DAY, hour);
        cal.set(Calendar.MINUTE, minute);
        cal.set(Calendar.SECOND, 0);
        cal.set(Calendar.MILLISECOND, 0);
        return cal.getTimeInMillis();
    }

    public static int yearOf(long millis) {
        return calendarOf(millis).get(Calendar.YEAR);
    }

    /** Returns the zero-based month index used by Calendar and DatePickerDialog. */
    public static int monthIndexOf(long millis) {
        return calendarOf(millis).get(Calendar.MONTH);
    }

    public static int dayOfMonth(long millis) {
        return calendarOf(millis).get(Calendar.DAY_OF_MONTH);
    }

    public static int hourOf(long millis) {
        return calendarOf(millis).get(Calendar.HOUR_OF_DAY);
    }

    public static int minuteOf(long millis) {
        return calendarOf(millis).get(Calendar.MINUTE);
    }

    private static long atDayBoundary(long time, boolean endOfDay) {
        Calendar cal = Calendar.getInstance();
        cal.setTimeInMillis(time);
        cal.set(Calendar.HOUR_OF_DAY, endOfDay ? 23 : 0);
        cal.set(Calendar.MINUTE, endOfDay ? 59 : 0);
        cal.set(Calendar.SECOND, endOfDay ? 59 : 0);
        cal.set(Calendar.MILLISECOND, endOfDay ? 999 : 0);
        return cal.getTimeInMillis();
    }

    public static long localDateBoundary(long utcDate, boolean endOfDay) {
        Calendar utcCalendar = Calendar.getInstance(TimeZone.getTimeZone("UTC"));
        utcCalendar.setTimeInMillis(utcDate);
        Calendar localCalendar = Calendar.getInstance();
        localCalendar.clear();
        localCalendar.set(
                utcCalendar.get(Calendar.YEAR),
                utcCalendar.get(Calendar.MONTH),
                utcCalendar.get(Calendar.DAY_OF_MONTH),
                endOfDay ? 23 : 0,
                endOfDay ? 59 : 0,
                endOfDay ? 59 : 0);
        if (endOfDay) localCalendar.set(Calendar.MILLISECOND, 999);
        return localCalendar.getTimeInMillis();
    }
}
