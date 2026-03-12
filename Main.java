package uz.weatherbot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.longpolling.TelegramBotsLongPollingApplication;
import uz.weatherbot.bot.WeatherBot;
import uz.weatherbot.config.BotConfig;
import uz.weatherbot.service.Database;

/**
 * 🌤 Ob-havo Telegram Bot — ishga tushirish.
 */
public class Main {

    private static final Logger log = LoggerFactory.getLogger(Main.class);

    public static void main(String[] args) {
        log.info("🌤 Weather Bot ishga tushmoqda...");

        BotConfig config = new BotConfig();
        config.validate();

        Database db = new Database();
        WeatherBot bot = new WeatherBot(config, db);

        try (TelegramBotsLongPollingApplication app = new TelegramBotsLongPollingApplication()) {
            app.registerBot(config.getBotToken(), bot);
            log.info("🌤 Weather Bot ishga tushdi!");
            Thread.currentThread().join();
        } catch (Exception e) {
            log.error("Bot xatosi: {}", e.getMessage(), e);
            db.close();
            System.exit(1);
        }
    }
}
