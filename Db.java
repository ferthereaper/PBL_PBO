package id.ac.polinema;

import java.io.File;
import java.io.FileInputStream;
import java.io.IOException;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.util.Properties;

/**
 * Koneksi database bersama untuk semua form.
 * Konfigurasi dibaca dari db.properties (folder tempat aplikasi dijalankan),
 * lalu bisa ditimpa environment variable DB_URL, DB_USER, DB_PASS.
 */
public final class Db {
    private static final String URL_BAWAAN = "jdbc:postgresql://localhost:5432/b_order_form";

    private static Properties prop;
    private static String url, user, pass, sumber = "";

    private Db() { }

    private static synchronized void muat() {
        if (prop != null) return;
        Properties p = new Properties();
        File f = new File("db.properties");
        if (f.exists()) {
            try (FileInputStream in = new FileInputStream(f)) {
                p.load(in);
                sumber = "db.properties dibaca dari: " + f.getAbsolutePath();
            } catch (IOException ex) {
                sumber = "db.properties gagal dibaca: " + ex.getMessage();
            }
        } else {
            sumber = "db.properties TIDAK ditemukan di folder: " + f.getAbsoluteFile().getParent();
        }
        url = ambil("DB_URL", p, "db.url", URL_BAWAAN);
        user = ambil("DB_USER", p, "db.user", "postgres");
        pass = ambil("DB_PASS", p, "db.pass", p.getProperty("db.password", "")); // db.pass atau db.password
        prop = p;
    }

    private static String ambil(String env, Properties p, String key, String def) {
        String v = System.getenv(env);
        if (v != null && !v.isEmpty()) return v;
        return p.getProperty(key, def);
    }

    public static Connection conn() throws SQLException {
        muat();
        return DriverManager.getConnection(url, user, pass);
    }

    /** Nilai properti lain di db.properties (mis. lapak.id), atau null. */
    public static String properti(String key) {
        muat();
        String v = prop.getProperty(key);
        return v == null || v.trim().isEmpty() ? null : v.trim();
    }

    public static String url() { muat(); return url; }
    public static String user() { muat(); return user; }
    public static String sumber() { muat(); return sumber; }
    public static String namaDb() { muat(); return url.substring(url.lastIndexOf('/') + 1); }
}
