package com.railbit.railbitchat.utils;

import android.util.Log;

import java.text.SimpleDateFormat;
import java.util.Date;
import java.util.Locale;
import java.util.concurrent.TimeUnit;

public class DateTimeUtils {

    public static String formatTimestamp(String timestamp) {
        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(timestamp);

            long now = System.currentTimeMillis();
            long time = date.getTime();
            long diff = now - time;

            if (diff < TimeUnit.MINUTES.toMillis(1)) {
                return "Just now";
            } else if (diff < TimeUnit.HOURS.toMillis(1)) {
                long minutes = TimeUnit.MILLISECONDS.toMinutes(diff);
                return minutes + " min ago";
            } else if (diff < TimeUnit.DAYS.toMillis(1)) {
                SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
                return timeFormat.format(date);
            } else if (diff < TimeUnit.DAYS.toMillis(7)) {
                SimpleDateFormat dayFormat = new SimpleDateFormat("EEEE", Locale.getDefault());
                return dayFormat.format(date);
            } else {
                SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy", Locale.getDefault());
                return dateFormat.format(date);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return "";
        }
    }

//    public static String formatMessageTime(String timestamp) {
//        try {
//            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
//            Date date = inputFormat.parse(timestamp);
//            SimpleDateFormat outputFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
//            return outputFormat.format(date);
//        } catch (Exception e) {
//            e.printStackTrace();
//            return "";
//        }
//    }

    private static Date getParsedDateOrFallback(String timestamp) {
        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
            return inputFormat.parse(timestamp);
        } catch (Exception e) {
            Log.e("TAG", "Failed to parse timestamp: " + timestamp + ". Using current time.", e);
            return new Date();  // Fallback to current system time
        }
    }

    public static String formatMessageTime(String timestamp) {
        Date parsedDate = getParsedDateOrFallback(timestamp);
        SimpleDateFormat outputFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
        if (parsedDate == null) {
            Date tempDate = new Date(System.currentTimeMillis());
            return outputFormat.format(tempDate);
        }

        return outputFormat.format(parsedDate);
    }



    public static String formatCallDuration(long seconds) {
        long hours = seconds / 3600;
        long minutes = (seconds % 3600) / 60;
        long secs = seconds % 60;

        if (hours > 0) {
            return String.format(Locale.getDefault(), "%02d:%02d:%02d", hours, minutes, secs);
        } else {
            return String.format(Locale.getDefault(), "%02d:%02d", minutes, secs);
        }
    }

    public static String getLastSeenText(String lastSeen, boolean isOnline) {
        if (isOnline) {
            return "Online";
        }

        try {
            SimpleDateFormat inputFormat = new SimpleDateFormat("yyyy-MM-dd'T'HH:mm:ss", Locale.getDefault());
            Date date = inputFormat.parse(lastSeen);

            long now = System.currentTimeMillis();
            long time = date.getTime();
            long diff = now - time;

            if (diff < TimeUnit.MINUTES.toMillis(1)) {
                return "Last seen just now";
            } else if (diff < TimeUnit.HOURS.toMillis(1)) {
                long minutes = TimeUnit.MILLISECONDS.toMinutes(diff);
                return "Last seen " + minutes + " minutes ago";
            } else if (diff < TimeUnit.DAYS.toMillis(1)) {
                SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
                return "Last seen today at " + timeFormat.format(date);
            } else if (diff < TimeUnit.DAYS.toMillis(2)) {
                SimpleDateFormat timeFormat = new SimpleDateFormat("HH:mm", Locale.getDefault());
                return "Last seen yesterday at " + timeFormat.format(date);
            } else {
                SimpleDateFormat dateFormat = new SimpleDateFormat("dd/MM/yyyy HH:mm", Locale.getDefault());
                return "Last seen " + dateFormat.format(date);
            }
        } catch (Exception e) {
            e.printStackTrace();
            return "Last seen recently";
        }
    }
}
