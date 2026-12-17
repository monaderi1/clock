package com.monad.dualcityclock;

import android.icu.util.Calendar;
import android.icu.util.TimeZone;
import android.icu.util.ULocale;
import java.util.Locale;

/** Calendar selection follows the city, not the phone's locale. */
final class CityDate {
    static boolean isTehran(String zone) {
        return "Asia/Tehran".equals(zone);
    }

    static String clockFormat(String zone, long millis) {
        if (!isTehran(zone)) return "dd/MM/yyyy";
        Calendar calendar = Calendar.getInstance(TimeZone.getTimeZone(zone),
            new ULocale("fa_IR@calendar=persian"));
        calendar.setTimeInMillis(millis);
        String latin = String.format(Locale.ROOT, "%04d/%02d/%02d",
            calendar.get(Calendar.YEAR), calendar.get(Calendar.MONTH) + 1,
            calendar.get(Calendar.DAY_OF_MONTH));
        StringBuilder persian = new StringBuilder();
        for (char ch : latin.toCharArray()) {
            persian.append(ch >= '0' && ch <= '9' ? (char) ('\u06F0' + ch - '0') : ch);
        }
        // Quoted literal: TextClock's Gregorian formatter must not reinterpret it.
        return "'" + persian + "'";
    }

    private CityDate() {}
}
