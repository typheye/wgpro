package com.typheye.wgpro.utils;

import androidx.annotation.NonNull;

import java.text.SimpleDateFormat;
import java.util.Calendar;
import java.util.Date;
import java.util.Locale;

/** 消息、通知等用户界面的统一短时间格式。 */
public final class TimeLabels {
    private static final String[] INPUT_PATTERNS = {
            "yyyy-MM-dd HH:mm:ss",
            "yyyy-MM-dd HH:mm",
            "yyyy-MM-dd'T'HH:mm:ssXXX",
            "yyyy-MM-dd'T'HH:mm:ss.SSSXXX",
            "yyyy-MM-dd'T'HH:mm:ss'Z'",
            "yyyy-MM-dd'T'HH:mm:ss.SSS'Z'"
    };

    private TimeLabels() {
    }

    @NonNull
    public static String shortTime(@NonNull String raw) {
        return shortTime(raw, System.currentTimeMillis());
    }

    @NonNull
    public static String shortTime(@NonNull String raw, long nowMillis) {
        long time = parse(raw);
        if (time <= 0L) return raw.trim();

        long diff = nowMillis - time;
        if (diff >= 0L && diff < 60_000L) return "刚刚";
        if (diff >= 60_000L && diff < 60 * 60_000L) {
            return Math.max(1L, diff / 60_000L) + " 分钟前";
        }

        Calendar now = calendar(nowMillis);
        Calendar target = calendar(time);
        String clock = new SimpleDateFormat("HH:mm", Locale.getDefault()).format(new Date(time));
        if (sameDay(now, target)) return "今天 " + clock;

        now.add(Calendar.DAY_OF_YEAR, -1);
        if (sameDay(now, target)) return "昨天 " + clock;

        now = calendar(nowMillis);
        String pattern = now.get(Calendar.YEAR) == target.get(Calendar.YEAR)
                ? "M月d日 HH:mm" : "yyyy年M月d日 HH:mm";
        return new SimpleDateFormat(pattern, Locale.getDefault()).format(new Date(time));
    }

    public static long parse(@NonNull String raw) {
        String value = raw.trim();
        if (value.isEmpty()) return 0L;
        if (value.matches("\\d{10,13}")) {
            try {
                long number = Long.parseLong(value);
                return value.length() <= 10 ? number * 1_000L : number;
            } catch (NumberFormatException ignored) {
                return 0L;
            }
        }
        for (String pattern : INPUT_PATTERNS) {
            try {
                SimpleDateFormat format = new SimpleDateFormat(pattern, Locale.getDefault());
                format.setLenient(false);
                Date parsed = format.parse(value);
                if (parsed != null) return parsed.getTime();
            } catch (Exception ignored) {
                // 尝试下一种服务端时间格式。
            }
        }
        return 0L;
    }

    private static Calendar calendar(long millis) {
        Calendar calendar = Calendar.getInstance();
        calendar.setTimeInMillis(millis);
        return calendar;
    }

    private static boolean sameDay(@NonNull Calendar left, @NonNull Calendar right) {
        return left.get(Calendar.YEAR) == right.get(Calendar.YEAR)
                && left.get(Calendar.DAY_OF_YEAR) == right.get(Calendar.DAY_OF_YEAR);
    }
}
