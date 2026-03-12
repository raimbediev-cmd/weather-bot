# 🌤 Ob-havo Telegram Bot (Java)

Istalgan shaharning ob-havosi va 5 kunlik prognozi.
Java 21 + Gradle + OpenWeatherMap API.

## ✨ Funksiyalar

- 🌡 Hozirgi ob-havo (harorat, namlik, shamol, bulutlilik)
- 📅 5 kunlik prognoz
- 🏙 Shahar qidirish (dunyoning istalgan shahri)
- ⭐ Shaharlarni saqlash va asosiy shahar belgilash
- 💬 Inline rejim (guruhlarda ham ishlaydi)
- 👑 Admin panel (statistika)
- 🇺🇿 O'zbek shaharlari tez tugmalari

## 📂 Loyiha tuzilishi

```
weather-telegram-bot/
├── src/main/java/uz/weatherbot/
│   ├── Main.java                  ← Ishga tushirish
│   ├── bot/WeatherBot.java        ← Asosiy bot
│   ├── config/BotConfig.java      ← Sozlamalar
│   ├── model/
│   │   ├── CurrentWeather.java    ← Hozirgi ob-havo modeli
│   │   └── ForecastItem.java      ← Prognoz modeli
│   └── service/
│       ├── Database.java          ← SQLite baza
│       └── WeatherService.java    ← OpenWeatherMap API
├── build.gradle
├── Dockerfile
├── render.yaml
└── .gitignore
```

## 🔑 API Key Olish (BEPUL)

Bot OpenWeatherMap API ishlatadi. Bepul key olish:

1. https://openweathermap.org/api ga kiring
2. **Sign Up** bosing → ro'yxatdan o'ting
3. **API keys** bo'limiga o'ting
4. Default key nusxalang yoki yangi yarating
5. ⚠️ Yangi key 2 soatda faollashadi!

**Bepul rejada:**
- 60 so'rov/daqiqa
- Hozirgi ob-havo ✅
- 5 kunlik prognoz ✅
- Bu bot uchun yetarli!

## 🖥 IntelliJ IDEA'da Sozlash

### 1. Loyihani ochish
1. Fayllarni papkaga ko'chiring
2. IntelliJ → **File** → **Open** → papkani tanlang
3. Gradle yuklanishini kutish (1-2 daqiqa)

### 2. Run Configuration
1. **Run** → **Edit Configurations** → **+** → **Application**
2. Sozlamalar:
   - **Name:** `Weather Bot`
   - **Main class:** `uz.weatherbot.Main`
   - **Environment variables:**
     ```
     BOT_TOKEN=7123456789:AAH1234567890abcdefghijklmnop
     WEATHER_API_KEY=abcdef1234567890abcdef1234567890
     ADMIN_ID=123456789
     ```
3. **Apply** → **OK**

### 3. Ishga tushirish
▶️ bosing yoki `Shift + F10`

```
🌤 Weather Bot ishga tushmoqda...
🗄 Database ulandi
🌤 Weather Bot ishga tushdi!
```

### 4. Sinab ko'rish
Telegram'da:
- `/start` → salomlashadi + mashhur shaharlar
- `Toshkent` → ob-havo chiqadi
- `London` → London ob-havosi
- 📅 tugma → 5 kunlik prognoz
- ⭐ tugma → shaharni saqlaydi

## ☁️ Render.com da Deploy

1. GitHub'ga push:
```bash
git init && git add . && git commit -m "init"
git remote add origin https://github.com/USER/weather-bot.git
git push -u origin main
```

2. https://render.com → **New** → **Worker**
3. GitHub repo tanlang
4. Environment Variables:
   - `BOT_TOKEN` = bot tokeningiz
   - `WEATHER_API_KEY` = OpenWeatherMap key
   - `ADMIN_ID` = Telegram ID
5. Disk: Mount Path `/app/data`, Size `1 GB`
6. **Create Worker** → 3-5 daqiqa kutish → tayyor!

## 📱 Bot Buyruqlari

| Buyruq | Tavsif |
|---|---|
| `/start` | Botni boshlash |
| `/weather <shahar>` | Hozirgi ob-havo |
| `/forecast <shahar>` | 5 kunlik prognoz |
| `/setcity <shahar>` | Asosiy shahar belgilash |
| `/mycities` | Saqlangan shaharlar |
| `/popular` | Mashhur shaharlar |
| `/admin` | Admin panel |
| `/help` | Yordam |

## ⚠️ Muhim

- OpenWeatherMap API key **2 soatda** faollashadi
- Bepul rejada **60 so'rov/daqiqa** — bot uchun yetarli
- Musiqa bot bilan aralashmasin — bu alohida bot, alohida token kerak
- Inline rejim uchun @BotFather da `/setinline` yoqing
