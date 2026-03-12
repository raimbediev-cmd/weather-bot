package uz.weatherbot.service;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;

import java.sql.*;
import java.util.ArrayList;
import java.util.List;

/**
 * SQLite baza — foydalanuvchi shaharlari va statistika.
 */
public class Database {

    private static final Logger log = LoggerFactory.getLogger(Database.class);
    private final Connection conn;

    public Database() {
        try {
            conn = DriverManager.getConnection("jdbc:sqlite:data/weather_bot.db");
            conn.createStatement().execute("PRAGMA journal_mode=WAL");
            initTables();
            log.info("🗄 Database ulandi");
        } catch (SQLException e) {
            throw new RuntimeException("Database xatosi", e);
        }
    }

    private void initTables() throws SQLException {
        try (Statement s = conn.createStatement()) {
            s.executeUpdate("""
                CREATE TABLE IF NOT EXISTS users (
                    user_id      INTEGER PRIMARY KEY,
                    username     TEXT,
                    first_name   TEXT,
                    default_city TEXT DEFAULT '',
                    lang         TEXT DEFAULT 'uz',
                    created_at   TEXT DEFAULT (datetime('now')),
                    last_active  TEXT DEFAULT (datetime('now')),
                    total_queries INTEGER DEFAULT 0
                )
            """);

            s.executeUpdate("""
                CREATE TABLE IF NOT EXISTS saved_cities (
                    id       INTEGER PRIMARY KEY AUTOINCREMENT,
                    user_id  INTEGER NOT NULL,
                    city     TEXT NOT NULL,
                    added_at TEXT DEFAULT (datetime('now')),
                    FOREIGN KEY (user_id) REFERENCES users(user_id),
                    UNIQUE(user_id, city)
                )
            """);
        }
    }

    // ─── Foydalanuvchilar ───

    public void registerUser(long userId, String username, String firstName) {
        String sql = """
            INSERT INTO users (user_id, username, first_name)
            VALUES (?, ?, ?)
            ON CONFLICT(user_id) DO UPDATE SET
                username = COALESCE(excluded.username, username),
                first_name = COALESCE(excluded.first_name, first_name),
                last_active = datetime('now')
        """;
        try (PreparedStatement ps = conn.prepareStatement(sql)) {
            ps.setLong(1, userId);
            ps.setString(2, username);
            ps.setString(3, firstName);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("registerUser xatosi", e);
        }
    }

    public void incrementQueries(long userId) {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE users SET total_queries = total_queries + 1 WHERE user_id = ?")) {
            ps.setLong(1, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("incrementQueries xatosi", e);
        }
    }

    // ─── Default shahar ───

    public void setDefaultCity(long userId, String city) {
        try (PreparedStatement ps = conn.prepareStatement(
                "UPDATE users SET default_city = ? WHERE user_id = ?")) {
            ps.setString(1, city);
            ps.setLong(2, userId);
            ps.executeUpdate();
        } catch (SQLException e) {
            log.error("setDefaultCity xatosi", e);
        }
    }

    public String getDefaultCity(long userId) {
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT default_city FROM users WHERE user_id = ?")) {
            ps.setLong(1, userId);
            ResultSet rs = ps.executeQuery();
            if (rs.next()) return rs.getString("default_city");
        } catch (SQLException e) {
            log.error("getDefaultCity xatosi", e);
        }
        return "";
    }

    // ─── Saqlangan shaharlar ───

    public boolean saveCity(long userId, String city) {
        try (PreparedStatement ps = conn.prepareStatement(
                "INSERT OR IGNORE INTO saved_cities (user_id, city) VALUES (?, ?)")) {
            ps.setLong(1, userId);
            ps.setString(2, city);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("saveCity xatosi", e);
            return false;
        }
    }

    public boolean removeCity(long userId, String city) {
        try (PreparedStatement ps = conn.prepareStatement(
                "DELETE FROM saved_cities WHERE user_id = ? AND city = ?")) {
            ps.setLong(1, userId);
            ps.setString(2, city);
            return ps.executeUpdate() > 0;
        } catch (SQLException e) {
            log.error("removeCity xatosi", e);
            return false;
        }
    }

    public List<String> getSavedCities(long userId) {
        List<String> cities = new ArrayList<>();
        try (PreparedStatement ps = conn.prepareStatement(
                "SELECT city FROM saved_cities WHERE user_id = ? ORDER BY added_at")) {
            ps.setLong(1, userId);
            ResultSet rs = ps.executeQuery();
            while (rs.next()) cities.add(rs.getString("city"));
        } catch (SQLException e) {
            log.error("getSavedCities xatosi", e);
        }
        return cities;
    }

    // ─── Admin ───

    public int getTotalUsers() {
        return countQuery("SELECT COUNT(*) FROM users");
    }

    public int getTotalQueries() {
        return countQuery("SELECT COALESCE(SUM(total_queries), 0) FROM users");
    }

    public int getActiveToday() {
        return countQuery("SELECT COUNT(*) FROM users WHERE date(last_active) = date('now')");
    }

    private int countQuery(String sql) {
        try (Statement s = conn.createStatement()) {
            ResultSet rs = s.executeQuery(sql);
            if (rs.next()) return rs.getInt(1);
        } catch (SQLException e) {
            log.error("countQuery xatosi", e);
        }
        return 0;
    }

    public void close() {
        try { if (conn != null) conn.close(); } catch (SQLException ignored) {}
    }
}
