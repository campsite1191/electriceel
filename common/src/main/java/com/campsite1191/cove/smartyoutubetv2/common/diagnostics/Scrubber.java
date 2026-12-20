package com.campsite1191.cove.smartyoutubetv2.common.diagnostics;

import android.content.Context;

import androidx.annotation.Nullable;
import androidx.annotation.VisibleForTesting;

import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Takes out of the text of an error what tells who or where the user is: the query of a URL (a googlevideo one has the user's IP
 * address), IP addresses and email addresses
 */
public final class Scrubber {
    private static final Pattern URL_QUERY = Pattern.compile("(https?://[^\\s?#]+)[?#][^\\s]*");
    /**
     * Four numbers with dots, not in a word nor a release's path: a version is (0X2AC3EJ #30-#45: an update's URL
     * "releases/download/32.80.9.1/ElectricEel_stable_32.80.9.1_..." read "releases/download/<ip>/ElectricEel_stable_<ip>_...")
     */
    private static final Pattern IPV4 = Pattern.compile("(?<![\\w.])(?<!download/)(?:\\d{1,3}\\.){3}\\d{1,3}(?![\\w.])");
    /**
     * A run of hex digits and colons, not in a word: an IPv6 address when it has "::" or 7 colons (not a time like 12:30:45). Not
     * Cronet's "net::ERR_INTERNET_DISCONNECTED", whose "::E" read "net<ip>RR_INTERNET_DISCONNECTED" (APEQH09X #4, #5, #17).
     */
    private static final Pattern IPV6_CANDIDATE = Pattern.compile("(?<![\\w:])[0-9A-Fa-f:]{2,39}(?:%\\w+)?(?![\\w:])");
    private static final Pattern EMAIL = Pattern.compile("[\\w.+-]+@[\\w-]+(?:\\.[\\w-]+)+");
    private static final String IP = "<ip>";

    private Scrubber() {
    }

    /**
     * Kept for the diagnostics callers; the app has no proxy setting to read.
     */
    public static void update(Context context) {
    }

    /**
     * Kept for existing callers; no proxy host is tracked any more.
     */
    @VisibleForTesting
    static void setProxyHost(@Nullable String host) {
    }

    @Nullable
    public static String scrub(@Nullable String text) {
        if (text == null) {
            return null;
        }

        String result = URL_QUERY.matcher(text).replaceAll("$1?…");

        result = EMAIL.matcher(result).replaceAll("<email>");
        result = IPV4.matcher(result).replaceAll(IP);

        return scrubIpv6(result);
    }

    private static String scrubIpv6(String text) {
        Matcher matcher = IPV6_CANDIDATE.matcher(text);
        StringBuffer result = new StringBuffer();

        while (matcher.find()) {
            String candidate = matcher.group();
            String address = candidate.split("%")[0];
            int colons = address.length() - address.replace(":", "").length();
            int groups = 0;

            for (String group : address.split(":")) {
                if (!group.isEmpty()) {
                    groups++;
                }
            }

            // "2001:db8::1", "::1", "fe80::1%eth0" or all 8 groups; not the "d::" of std::string
            boolean isIpv6 = address.contains("::") ? groups >= 2 || (address.startsWith("::") && groups == 1) : colons == 7;
            matcher.appendReplacement(result, Matcher.quoteReplacement(isIpv6 ? IP : candidate));
        }

        matcher.appendTail(result);

        return result.toString();
    }
}
