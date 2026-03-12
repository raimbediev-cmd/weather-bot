package uz.weatherbot.model;

/**
 * Hozirgi ob-havo ma'lumoti.
 */
public record CurrentWeather(
    String city,
    String country,
    double temp,
    double feelsLike,
    int humidity,
    double windSpeed,
    String description,
    String icon,
    int pressure,
    int visibility,
    int clouds,
    long sunrise,
    long sunset
) {
    /**
     * Ob-havo emoji qaytarish.
     */
    public String getEmoji() {
        if (icon == null) return "🌤";
        return switch (icon.substring(0, 2)) {
            case "01" -> "☀️";
            case "02" -> "⛅";
            case "03" -> "☁️";
            case "04" -> "☁️";
            case "09" -> "🌧";
            case "10" -> "🌦";
            case "11" -> "⛈";
            case "13" -> "🌨";
            case "50" -> "🌫";
            default -> "🌤";
        };
    }

    /**
     * Shamol yo'nalishini aniqlash uchun.
     */
    public static String windDirection(double deg) {
        String[] dirs = {"⬆️ S", "↗️ SG", "➡️ G", "↘️ JG", "⬇️ J", "↙️ JG'", "⬅️ G'", "↖️ SG'"};
        int index = (int) Math.round(deg / 45) % 8;
        return dirs[index];
    }

    /**
     * Vaqtni HH:mm formatga o'tkazish.
     */
    public static String formatTime(long unixTime, int timezoneOffset) {
        long adjusted = unixTime + timezoneOffset;
        long hours = (adjusted / 3600) % 24;
        long minutes = (adjusted % 3600) / 60;
        return String.format("%02d:%02d", hours, minutes);
    }
}
