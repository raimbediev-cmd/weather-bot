package uz.weatherbot.model;

/**
 * Prognoz elementi (3 soatlik intervalda).
 */
public record ForecastItem(
    String dateTime,
    double temp,
    double tempMin,
    double tempMax,
    int humidity,
    String description,
    String icon,
    double windSpeed
) {
    public String getEmoji() {
        if (icon == null) return "🌤";
        return switch (icon.substring(0, 2)) {
            case "01" -> "☀️";
            case "02" -> "⛅";
            case "03", "04" -> "☁️";
            case "09" -> "🌧";
            case "10" -> "🌦";
            case "11" -> "⛈";
            case "13" -> "🌨";
            case "50" -> "🌫";
            default -> "🌤";
        };
    }
}
