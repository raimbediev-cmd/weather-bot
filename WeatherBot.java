package uz.weatherbot.bot;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.telegram.telegrambots.client.okhttp.OkHttpTelegramClient;
import org.telegram.telegrambots.longpolling.util.LongPollingSingleThreadUpdateConsumer;
import org.telegram.telegrambots.meta.api.methods.AnswerCallbackQuery;
import org.telegram.telegrambots.meta.api.methods.AnswerInlineQuery;
import org.telegram.telegrambots.meta.api.methods.send.SendMessage;
import org.telegram.telegrambots.meta.api.methods.updatingmessages.EditMessageText;
import org.telegram.telegrambots.meta.api.objects.CallbackQuery;
import org.telegram.telegrambots.meta.api.objects.Update;
import org.telegram.telegrambots.meta.api.objects.inlinequery.InlineQuery;
import org.telegram.telegrambots.meta.api.objects.inlinequery.inputmessagecontent.InputTextMessageContent;
import org.telegram.telegrambots.meta.api.objects.inlinequery.result.InlineQueryResultArticle;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.InlineKeyboardMarkup;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardButton;
import org.telegram.telegrambots.meta.api.objects.replykeyboard.buttons.InlineKeyboardRow;
import org.telegram.telegrambots.meta.generics.TelegramClient;
import uz.weatherbot.config.BotConfig;
import uz.weatherbot.model.CurrentWeather;
import uz.weatherbot.model.ForecastItem;
import uz.weatherbot.service.Database;
import uz.weatherbot.service.WeatherService;

import java.util.*;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

/**
 * 🌤 Ob-havo Telegram Bot.
 */
public class WeatherBot implements LongPollingSingleThreadUpdateConsumer {

    private static final Logger log = LoggerFactory.getLogger(WeatherBot.class);

    private final TelegramClient client;
    private final BotConfig config;
    private final Database db;
    private final WeatherService weather;
    private final ExecutorService executor = Executors.newFixedThreadPool(4);

    // O'zbek shaharlari — tez tugmalar uchun
    private static final List<String> POPULAR_CITIES = List.of(
        "Toshkent", "Samarqand", "Buxoro", "Namangan", "Andijon",
        "Farg'ona", "Nukus", "Qarshi", "Jizzax", "Termiz"
    );

    public WeatherBot(BotConfig config, Database db) {
        this.config = config;
        this.db = db;
        this.client = new OkHttpTelegramClient(config.getBotToken());
        this.weather = new WeatherService(config.getWeatherApiKey());
    }

    @Override
    public void consume(Update update) {
        try {
            if (update.hasCallbackQuery()) {
                handleCallback(update.getCallbackQuery());
            } else if (update.hasInlineQuery()) {
                handleInlineQuery(update.getInlineQuery());
            } else if (update.hasMessage() && update.getMessage().hasText()) {
                handleMessage(update);
            }
        } catch (Exception e) {
            log.error("Xato: {}", e.getMessage(), e);
        }
    }

    // ═══════════════════════════════════════
    //  Xabarlar
    // ═══════════════════════════════════════

    private void handleMessage(Update update) {
        var msg = update.getMessage();
        var user = msg.getFrom();
        long chatId = msg.getChatId();
        long userId = user.getId();
        String text = msg.getText().trim();

        db.registerUser(userId, user.getUserName(), user.getFirstName());

        if (text.startsWith("/")) {
            String cmd = text.split("\\s+")[0].toLowerCase()
                    .replace("@" + config.getBotUsername(), "");
            String args = text.length() > cmd.length() ? text.substring(cmd.length()).trim() : "";

            switch (cmd) {
                case "/start" -> sendStart(chatId);
                case "/help" -> sendHelp(chatId);
                case "/weather" -> handleWeatherCmd(chatId, userId, args);
                case "/forecast" -> handleForecastCmd(chatId, userId, args);
                case "/setcity" -> handleSetCity(chatId, userId, args);
                case "/mycities" -> sendMyCities(chatId, userId);
                case "/popular" -> sendPopularCities(chatId);
                case "/admin" -> sendAdmin(chatId, userId);
                default -> sendWeather(chatId, userId, text);
            }
        } else {
            // Oddiy matn — shahar nomi sifatida
            sendWeather(chatId, userId, text);
        }
    }

    // ═══════════════════════════════════════
    //  Buyruqlar
    // ═══════════════════════════════════════

    private void sendStart(long chatId) {
        String text = """
            🌤 <b>Ob-havo Bot</b>
            
            Men sizga istalgan shaharning ob-havosini ko'rsataman!
            
            📌 <b>Foydalanish:</b>
            • Shahar nomini yozing — ob-havo chiqadi
            • /forecast Toshkent — 5 kunlik prognoz
            • /setcity Toshkent — asosiy shahar belgilash
            
            ⚙️ <b>Buyruqlar:</b>
            /weather &lt;shahar&gt; — Hozirgi ob-havo
            /forecast &lt;shahar&gt; — 5 kunlik prognoz
            /setcity &lt;shahar&gt; — Asosiy shahar
            /mycities — Saqlangan shaharlar
            /popular — Mashhur shaharlar
            /help — Yordam
            
            💡 Istalgan chatda <code>@botusername Toshkent</code> yozing!
            """;

        sendWithKeyboard(chatId, text, buildPopularCitiesKeyboard());
    }

    private void sendHelp(long chatId) {
        send(chatId, """
            📖 <b>Yordam</b>
            
            1️⃣ Shahar nomini yozing → hozirgi ob-havo
            2️⃣ /forecast shahar → 5 kunlik prognoz
            3️⃣ /setcity shahar → asosiy shahar saqlanadi
            4️⃣ /weather (shaharsiz) → asosiy shahar ob-havosi
            5️⃣ /mycities → saqlangan shaharlaringiz
            6️⃣ Inline: boshqa chatlarda @botusername shahar
            
            🌍 Dunyoning istalgan shahri — inglizcha yoki o'zbekcha yozing!
            """);
    }

    // ═══════════════════════════════════════
    //  Ob-havo
    // ═══════════════════════════════════════

    private void handleWeatherCmd(long chatId, long userId, String args) {
        if (args.isEmpty()) {
            String defaultCity = db.getDefaultCity(userId);
            if (defaultCity.isEmpty()) {
                send(chatId, "🏙 Shahar nomini yozing yoki /setcity bilan asosiy shahar belgilang.");
                return;
            }
            sendWeather(chatId, userId, defaultCity);
        } else {
            sendWeather(chatId, userId, args);
        }
    }

    private void sendWeather(long chatId, long userId, String city) {
        db.incrementQueries(userId);
        int msgId = send(chatId, "🔍 <b>" + city + "</b> ob-havosi tekshirilmoqda...");

        executor.submit(() -> {
            CurrentWeather w = weather.getCurrentWeather(city);
            if (w == null) {
                editMessage(chatId, msgId, "😕 <b>" + city + "</b> topilmadi. Shahar nomini tekshiring.");
                return;
            }

            String text = formatCurrentWeather(w);

            // Tugmalar
            List<InlineKeyboardRow> rows = new ArrayList<>();
            rows.add(new InlineKeyboardRow(
                InlineKeyboardButton.builder()
                    .text("📅 5 kunlik prognoz")
                    .callbackData("forecast_" + w.city())
                    .build(),
                InlineKeyboardButton.builder()
                    .text("🔄 Yangilash")
                    .callbackData("refresh_" + w.city())
                    .build()
            ));
            rows.add(new InlineKeyboardRow(
                InlineKeyboardButton.builder()
                    .text("⭐ Saqlash")
                    .callbackData("save_" + w.city())
                    .build(),
                InlineKeyboardButton.builder()
                    .text("📍 Asosiy qilish")
                    .callbackData("setdef_" + w.city())
                    .build()
            ));

            editMessageWithKeyboard(chatId, msgId, text,
                InlineKeyboardMarkup.builder().keyboard(rows).build());
        });
    }

    private String formatCurrentWeather(CurrentWeather w) {
        return String.format("""
            %s <b>%s, %s</b>
            
            🌡 Harorat: <b>%.1f°C</b>
            🤔 His etiladi: <b>%.1f°C</b>
            💧 Namlik: <b>%d%%</b>
            💨 Shamol: <b>%.1f m/s</b>
            ☁️ Bulutlilik: <b>%d%%</b>
            🔭 Ko'rinish: <b>%s</b>
            📊 Bosim: <b>%d hPa</b>
            
            📝 %s
            🌅 Quyosh chiqishi: <b>%s</b>
            🌇 Quyosh botishi: <b>%s</b>
            """,
            w.getEmoji(), w.city(), w.country(),
            w.temp(), w.feelsLike(),
            w.humidity(),
            w.windSpeed(),
            w.clouds(),
            w.visibility() > 0 ? (w.visibility() / 1000.0) + " km" : "—",
            w.pressure(),
            capitalize(w.description()),
            CurrentWeather.formatTime(w.sunrise(), 0),
            CurrentWeather.formatTime(w.sunset(), 0)
        );
    }

    // ═══════════════════════════════════════
    //  Prognoz
    // ═══════════════════════════════════════

    private void handleForecastCmd(long chatId, long userId, String args) {
        if (args.isEmpty()) {
            String defaultCity = db.getDefaultCity(userId);
            if (defaultCity.isEmpty()) {
                send(chatId, "🏙 Shahar nomini kiriting: <code>/forecast Toshkent</code>");
                return;
            }
            sendForecast(chatId, userId, defaultCity);
        } else {
            sendForecast(chatId, userId, args);
        }
    }

    private void sendForecast(long chatId, long userId, String city) {
        db.incrementQueries(userId);
        int msgId = send(chatId, "📅 <b>" + city + "</b> prognozi yuklanmoqda...");

        executor.submit(() -> {
            var daily = weather.getDailyForecast(city);
            if (daily.isEmpty()) {
                editMessage(chatId, msgId, "😕 <b>" + city + "</b> prognozi topilmadi.");
                return;
            }

            StringBuilder sb = new StringBuilder();
            sb.append("📅 <b>").append(city).append("</b> — 5 kunlik prognoz\n\n");

            String[] kunlar = {"Dush", "Sesh", "Chor", "Pay", "Jum", "Shan", "Yak"};

            int count = 0;
            for (var entry : daily.entrySet()) {
                if (count >= 5) break;
                String date = entry.getKey();
                ForecastItem f = entry.getValue();

                // Hafta kunini aniqlash
                try {
                    var localDate = java.time.LocalDate.parse(date);
                    int dayIdx = localDate.getDayOfWeek().getValue() - 1;
                    String dayName = kunlar[dayIdx];

                    sb.append(String.format(
                        "%s <b>%s</b> (%s)\n   🌡 %.1f°C  💧 %d%%  💨 %.1f m/s\n   📝 %s\n\n",
                        f.getEmoji(), date, dayName,
                        f.temp(), f.humidity(), f.windSpeed(),
                        capitalize(f.description())
                    ));
                } catch (Exception e) {
                    sb.append(String.format(
                        "%s <b>%s</b>\n   🌡 %.1f°C  💧 %d%%  💨 %.1f m/s\n\n",
                        f.getEmoji(), date, f.temp(), f.humidity(), f.windSpeed()
                    ));
                }
                count++;
            }

            editMessage(chatId, msgId, sb.toString());
        });
    }

    // ═══════════════════════════════════════
    //  Shahar saqlash
    // ═══════════════════════════════════════

    private void handleSetCity(long chatId, long userId, String args) {
        if (args.isEmpty()) {
            send(chatId, "🏙 Masalan: <code>/setcity Toshkent</code>");
            return;
        }

        executor.submit(() -> {
            if (weather.isCityValid(args)) {
                db.setDefaultCity(userId, args);
                db.saveCity(userId, args);
                send(chatId, "✅ <b>" + args + "</b> asosiy shahar qilib belgilandi!\n\n" +
                    "Endi /weather yoki /forecast yozsangiz avtomatik shu shahar chiqadi.");
            } else {
                send(chatId, "😕 <b>" + args + "</b> topilmadi. Shahar nomini tekshiring.");
            }
        });
    }

    private void sendMyCities(long chatId, long userId) {
        List<String> cities = db.getSavedCities(userId);
        String defaultCity = db.getDefaultCity(userId);

        if (cities.isEmpty() && defaultCity.isEmpty()) {
            send(chatId, "🏙 Saqlangan shaharlar yo'q.\n/setcity bilan shahar qo'shing!");
            return;
        }

        StringBuilder sb = new StringBuilder("🏙 <b>Saqlangan shaharlar:</b>\n\n");
        List<InlineKeyboardRow> rows = new ArrayList<>();

        if (!defaultCity.isEmpty()) {
            sb.append("📍 Asosiy: <b>").append(defaultCity).append("</b>\n\n");
        }

        for (int i = 0; i < cities.size(); i++) {
            String c = cities.get(i);
            String mark = c.equals(defaultCity) ? " 📍" : "";
            sb.append(String.format("%d. %s%s\n", i + 1, c, mark));

            rows.add(new InlineKeyboardRow(
                InlineKeyboardButton.builder()
                    .text("🌤 " + c).callbackData("city_" + c).build(),
                InlineKeyboardButton.builder()
                    .text("📅 Prognoz").callbackData("forecast_" + c).build(),
                InlineKeyboardButton.builder()
                    .text("🗑").callbackData("rmcity_" + c).build()
            ));
        }

        sendWithKeyboard(chatId, sb.toString(),
            InlineKeyboardMarkup.builder().keyboard(rows).build());
    }

    private void sendPopularCities(long chatId) {
        sendWithKeyboard(chatId,
            "🏙 <b>Mashhur shaharlar:</b>\nBirini tanlang:",
            buildPopularCitiesKeyboard());
    }

    private InlineKeyboardMarkup buildPopularCitiesKeyboard() {
        List<InlineKeyboardRow> rows = new ArrayList<>();
        for (int i = 0; i < POPULAR_CITIES.size(); i += 2) {
            List<InlineKeyboardButton> btns = new ArrayList<>();
            btns.add(InlineKeyboardButton.builder()
                .text("🌤 " + POPULAR_CITIES.get(i))
                .callbackData("city_" + POPULAR_CITIES.get(i)).build());
            if (i + 1 < POPULAR_CITIES.size()) {
                btns.add(InlineKeyboardButton.builder()
                    .text("🌤 " + POPULAR_CITIES.get(i + 1))
                    .callbackData("city_" + POPULAR_CITIES.get(i + 1)).build());
            }
            rows.add(new InlineKeyboardRow(btns));
        }
        return InlineKeyboardMarkup.builder().keyboard(rows).build();
    }

    // ═══════════════════════════════════════
    //  Callback'lar
    // ═══════════════════════════════════════

    private void handleCallback(CallbackQuery cb) {
        String data = cb.getData();
        long chatId = cb.getMessage().getChatId();
        int msgId = cb.getMessage().getMessageId();
        long userId = cb.getFrom().getId();

        if (data.startsWith("city_")) {
            answerCallback(cb.getId(), "");
            String city = data.substring(5);
            // Yangi xabar sifatida ob-havo yuborish
            sendWeather(chatId, userId, city);

        } else if (data.startsWith("forecast_")) {
            answerCallback(cb.getId(), "");
            String city = data.substring(9);
            sendForecast(chatId, userId, city);

        } else if (data.startsWith("refresh_")) {
            answerCallback(cb.getId(), "🔄 Yangilanmoqda...");
            String city = data.substring(8);
            executor.submit(() -> {
                CurrentWeather w = weather.getCurrentWeather(city);
                if (w != null) {
                    List<InlineKeyboardRow> rows = new ArrayList<>();
                    rows.add(new InlineKeyboardRow(
                        InlineKeyboardButton.builder().text("📅 5 kunlik prognoz").callbackData("forecast_" + w.city()).build(),
                        InlineKeyboardButton.builder().text("🔄 Yangilash").callbackData("refresh_" + w.city()).build()
                    ));
                    rows.add(new InlineKeyboardRow(
                        InlineKeyboardButton.builder().text("⭐ Saqlash").callbackData("save_" + w.city()).build(),
                        InlineKeyboardButton.builder().text("📍 Asosiy qilish").callbackData("setdef_" + w.city()).build()
                    ));
                    editMessageWithKeyboard(chatId, msgId, formatCurrentWeather(w),
                        InlineKeyboardMarkup.builder().keyboard(rows).build());
                }
            });

        } else if (data.startsWith("save_")) {
            String city = data.substring(5);
            db.saveCity(userId, city);
            answerCallback(cb.getId(), "⭐ " + city + " saqlandi!");

        } else if (data.startsWith("setdef_")) {
            String city = data.substring(7);
            db.setDefaultCity(userId, city);
            db.saveCity(userId, city);
            answerCallback(cb.getId(), "📍 " + city + " asosiy shahar qilindi!");

        } else if (data.startsWith("rmcity_")) {
            String city = data.substring(7);
            db.removeCity(userId, city);
            answerCallback(cb.getId(), "🗑 " + city + " o'chirildi!");
            // Ro'yxatni yangilash
            sendMyCities(chatId, userId);
        }
    }

    // ═══════════════════════════════════════
    //  Inline rejim
    // ═══════════════════════════════════════

    private void handleInlineQuery(InlineQuery inlineQuery) {
        String queryText = inlineQuery.getQuery().trim();
        if (queryText.length() < 2) return;

        executor.submit(() -> {
            CurrentWeather w = weather.getCurrentWeather(queryText);
            List<InlineQueryResultArticle> results = new ArrayList<>();

            if (w != null) {
                String text = formatCurrentWeather(w);
                results.add(InlineQueryResultArticle.builder()
                    .id(w.city() + "_current")
                    .title(w.getEmoji() + " " + w.city() + " — " + String.format("%.1f°C", w.temp()))
                    .description(capitalize(w.description()) + " | 💧 " + w.humidity() + "% | 💨 " + w.windSpeed() + " m/s")
                    .inputMessageContent(InputTextMessageContent.builder()
                        .messageText(text)
                        .parseMode("HTML")
                        .build())
                    .build());

                // Prognoz ham qo'shish
                var daily = weather.getDailyForecast(queryText);
                if (!daily.isEmpty()) {
                    StringBuilder sb = new StringBuilder();
                    sb.append("📅 <b>").append(w.city()).append("</b> — 5 kunlik prognoz\n\n");
                    int count = 0;
                    for (var entry : daily.entrySet()) {
                        if (count >= 5) break;
                        ForecastItem f = entry.getValue();
                        sb.append(String.format("%s <b>%s</b>: %.1f°C, %s\n",
                            f.getEmoji(), entry.getKey(), f.temp(), f.description()));
                        count++;
                    }

                    results.add(InlineQueryResultArticle.builder()
                        .id(w.city() + "_forecast")
                        .title("📅 " + w.city() + " — 5 kunlik prognoz")
                        .description("Prognoz ma'lumoti")
                        .inputMessageContent(InputTextMessageContent.builder()
                            .messageText(sb.toString())
                            .parseMode("HTML")
                            .build())
                        .build());
                }
            }

            try {
                client.execute(AnswerInlineQuery.builder()
                    .inlineQueryId(inlineQuery.getId())
                    .results(results)
                    .cacheTime(300)
                    .build());
            } catch (Exception e) {
                log.error("Inline xatosi: {}", e.getMessage());
            }
        });
    }

    // ═══════════════════════════════════════
    //  Admin
    // ═══════════════════════════════════════

    private void sendAdmin(long chatId, long userId) {
        if (config.getAdminId() != 0 && userId != config.getAdminId()) {
            send(chatId, "⛔ Sizda ruxsat yo'q.");
            return;
        }
        send(chatId, String.format("""
            👑 <b>Admin Panel</b>
            
            👥 Jami foydalanuvchilar: <b>%d</b>
            👤 Bugun faol: <b>%d</b>
            🔍 Jami so'rovlar: <b>%d</b>
            """,
            db.getTotalUsers(), db.getActiveToday(), db.getTotalQueries()));
    }

    // ═══════════════════════════════════════
    //  Yordamchi metodlar
    // ═══════════════════════════════════════

    private int send(long chatId, String text) {
        try {
            var msg = client.execute(SendMessage.builder()
                .chatId(chatId).text(text).parseMode("HTML").build());
            return msg.getMessageId();
        } catch (Exception e) {
            log.error("send xatosi: {}", e.getMessage());
            return 0;
        }
    }

    private void sendWithKeyboard(long chatId, String text, InlineKeyboardMarkup markup) {
        try {
            client.execute(SendMessage.builder()
                .chatId(chatId).text(text).parseMode("HTML").replyMarkup(markup).build());
        } catch (Exception e) {
            log.error("sendWithKeyboard xatosi: {}", e.getMessage());
        }
    }

    private void editMessage(long chatId, int msgId, String text) {
        try {
            client.execute(EditMessageText.builder()
                .chatId(chatId).messageId(msgId).text(text).parseMode("HTML").build());
        } catch (Exception e) {
            log.debug("editMessage: {}", e.getMessage());
        }
    }

    private void editMessageWithKeyboard(long chatId, int msgId, String text, InlineKeyboardMarkup markup) {
        try {
            client.execute(EditMessageText.builder()
                .chatId(chatId).messageId(msgId).text(text).parseMode("HTML").replyMarkup(markup).build());
        } catch (Exception e) {
            log.debug("editMessageWithKeyboard: {}", e.getMessage());
        }
    }

    private void answerCallback(String cbId, String text) {
        try {
            client.execute(AnswerCallbackQuery.builder().callbackQueryId(cbId).text(text).build());
        } catch (Exception ignored) {}
    }

    private String capitalize(String s) {
        if (s == null || s.isEmpty()) return "";
        return s.substring(0, 1).toUpperCase() + s.substring(1);
    }
}
