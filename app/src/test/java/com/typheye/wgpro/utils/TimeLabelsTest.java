package com.typheye.wgpro.utils;

import static org.junit.Assert.assertEquals;

import org.junit.Test;

import java.util.Calendar;

public class TimeLabelsTest {

    @Test
    public void shortTimeUsesRelativeAndDayLabels() {
        long now = millis(2026, Calendar.NOVEMBER, 17, 10, 30, 0);

        assertEquals("刚刚", TimeLabels.shortTime("2026-11-17 10:29:40", now));
        assertEquals("5 分钟前", TimeLabels.shortTime("2026-11-17 10:25:00", now));
        assertEquals("今天 08:00", TimeLabels.shortTime("2026-11-17 08:00:00", now));
        assertEquals("昨天 23:00", TimeLabels.shortTime("2026-11-16 23:00:00", now));
        assertEquals("11月15日 09:00", TimeLabels.shortTime("2026-11-15 09:00:00", now));
    }

    private static long millis(int year, int month, int day, int hour, int minute, int second) {
        Calendar calendar = Calendar.getInstance();
        calendar.clear();
        calendar.set(year, month, day, hour, minute, second);
        return calendar.getTimeInMillis();
    }
}
