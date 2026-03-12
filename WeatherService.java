package uz.weatherbot.service;

import com.google.gson.Gson;
import com.google.gson.JsonArray;
import com.google.gson.JsonObject;
import okhttp3.OkHttpClient;
import okhttp3.Request;
import okhttp3.Response;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import uz.weatherbot.model.CurrentWeather;
import uz.weatherbot.model.ForecastItem;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.concurrent.TimeUnit;

/**
 * OpenWeatherMap API bilan ishlash.
 * Bepul API: https://openweathermap.org/api
 */
public class WeatherService {

    private static final Logger log = LoggerFactory.getLogger(WeatherService.class);
    private static final String BASE_URL = "https://api.openweathermap.org/data/2.5";

    private final String apiKey;
    private final OkHttpClient httpClient;
    private final Gson gson = new Gson();

    public WeatherService(String apiKey) {
        this.apiKey = apiKey;
        this.httpClient = new OkHttpClient.Builder()
                .connectTimeout(10, TimeUnit.SECONDS)
                .readTimeout(10, TimeUnit.SECONDS)
                .build();
    }

    /**
     * Hozirgi ob-havo.
     */
    public CurrentWeather getCurrentWeather(String city) {
        String url = BASE_URL + "/weather?q=" + encode(city)
                + "&appid=" + apiKey + "&units=metric&lang=uz";

        try {
            String json = fetch(url);
            if (json == null) return null;

            JsonObject root = gson.fromJson(json, JsonObject.class);

            // Xato tekshirish
            if (root.has("cod") && root.get("cod").getAsInt() != 200) {
                log.warn("API xatosi: {}", root);
                return null;
            }

            JsonObject main = root.getAsJsonObject("main");
            JsonObject wind = root.getAsJsonObject("wind");
            JsonObject sys = root.getAsJsonObject("sys");
            JsonArray weatherArr = root.getAsJsonArray("weather");
            JsonObject weather = weatherArr.get(0).getAsJsonObject();

            return new CurrentWeather(
                root.get("name").getAsString(),
                sys.has("country") ? sys.get("country").getAsString() : "",
                main.get("temp").getAsDouble(),
                main.get("feels_like").getAsDouble(),
                main.get("humidity").getAsInt(),
                wind.get("speed").getAsDouble(),
                weather.get("description").getAsString(),
                weather.get("icon").getAsString(),
                main.get("pressure").getAsInt(),
                root.has("visibility") ? root.get("visibility").getAsInt() : 0,
                root.getAsJsonObject("clouds").get("all").getAsInt(),
                sys.get("sunrise").getAsLong(),
                sys.get("sunset").getAsLong()
            );
        } catch (Exception e) {
            log.error("getCurrentWeather xatosi: {}", e.getMessage());
            return null;
        }
    }

    /**
     * 5 kunlik prognoz (3 soatlik intervalda).
     */
    public List<ForecastItem> getForecast(String city) {
        String url = BASE_URL + "/forecast?q=" + encode(city)
                + "&appid=" + apiKey + "&units=metric&lang=uz";

        List<ForecastItem> items = new ArrayList<>();
        try {
            String json = fetch(url);
            if (json == null) return items;

            JsonObject root = gson.fromJson(json, JsonObject.class);
            JsonArray list = root.getAsJsonArray("list");

            for (var element : list) {
                JsonObject item = element.getAsJsonObject();
                JsonObject main = item.getAsJsonObject("main");
                JsonObject wind = item.getAsJsonObject("wind");
                JsonArray weatherArr = item.getAsJsonArray("weather");
                JsonObject weather = weatherArr.get(0).getAsJsonObject();

                items.add(new ForecastItem(
                    item.get("dt_txt").getAsString(),
                    main.get("temp").getAsDouble(),
                    main.get("temp_min").getAsDouble(),
                    main.get("temp_max").getAsDouble(),
                    main.get("humidity").getAsInt(),
                    weather.get("description").getAsString(),
                    weather.get("icon").getAsString(),
                    wind.get("speed").getAsDouble()
                ));
            }
        } catch (Exception e) {
            log.error("getForecast xatosi: {}", e.getMessage());
        }
        return items;
    }

    /**
     * 5 kunlik prognozni kunlarga bo'lib berish.
     * Har bir kun uchun kunduzi (12:00) yoki eng yaqin vaqtni tanlaydi.
     */
    public Map<String, ForecastItem> getDailyForecast(String city) {
        List<ForecastItem> items = getForecast(city);
        Map<String, ForecastItem> daily = new LinkedHashMap<>();

        for (ForecastItem item : items) {
            // "2024-01-15 12:00:00" formatdan kun olish
            String date = item.dateTime().substring(0, 10);
            String time = item.dateTime().substring(11, 16);

            // Har kun uchun 12:00 ga yaqin prognozni olish
            if (!daily.containsKey(date) || time.equals("12:00")) {
                daily.put(date, item);
            }
        }
        return daily;
    }

    /**
     * Shahar nomini tekshirish (mavjudmi?).
     */
    public boolean isCityValid(String city) {
        return getCurrentWeather(city) != null;
    }

    private String fetch(String url) {
        Request request = new Request.Builder().url(url).build();
        try (Response response = httpClient.newCall(request).execute()) {
            if (response.isSuccessful() && response.body() != null) {
                return response.body().string();
            }
            log.warn("HTTP xatosi: {} - {}", response.code(), url);
        } catch (Exception e) {
            log.error("fetch xatosi: {}", e.getMessage());
        }
        return null;
    }

    private String encode(String s) {
        return java.net.URLEncoder.encode(s, java.nio.charset.StandardCharsets.UTF_8);
    }
}
