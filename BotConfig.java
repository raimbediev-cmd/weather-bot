package uz.weatherbot.config;

/**
 * Bot konfiguratsiyasi — environment variable'lardan o'qiydi.
 */
public class BotConfig {

    private final String botToken;
    private final String botUsername;
    private final String weatherApiKey;
    private final long adminId;

    public BotConfig() {
        this.botToken = getEnv("BOT_TOKEN", "");
        this.botUsername = getEnv("BOT_USERNAME", "weather_bot");
        this.weatherApiKey = getEnv("WEATHER_API_KEY", "");
        this.adminId = Long.parseLong(getEnv("ADMIN_ID", "0"));

        new java.io.File("data").mkdirs();
    }

    private String getEnv(String key, String defaultValue) {
        String value = System.getenv(key);
        return (value != null && !value.isBlank()) ? value : defaultValue;
    }

    public void validate() {
        if (botToken.isBlank()) {
            throw new IllegalStateException("""
                
                ❌ BOT_TOKEN o'rnatilmagan!
                   BOT_TOKEN=xxx WEATHER_API_KEY=yyy java -jar weather-bot.jar
                """);
        }
        if (weatherApiKey.isBlank()) {
            throw new IllegalStateException("""
                
                ❌ WEATHER_API_KEY o'rnatilmagan!
                   https://openweathermap.org/api dan bepul API key oling.
                """);
        }
    }

    public String getBotToken() { return botToken; }
    public String getBotUsername() { return botUsername; }
    public String getWeatherApiKey() { return weatherApiKey; }
    public long getAdminId() { return adminId; }
}
