package PBLPBO;

import java.sql.Connection;
import java.sql.SQLException;

/**
 * Koneksi untuk form Penjual (MenuForm, PesananForm, Sesi).
 * Sekarang hanya meneruskan ke Database.java, jadi seluruh aplikasi memakai
 * satu pengaturan koneksi yang sama (db.properties tidak dipakai lagi).
 */
public final class Db {
    private Db() { }

    public static Connection conn() throws SQLException { return Database.conn(); }

    /** Dulu membaca db.properties; sekarang tidak ada properti tambahan. */
    public static String properti(String key) { return null; }

    public static String url()    { return Database.url(); }
    public static String user()   { return Database.user(); }
    public static String namaDb() { return Database.namaDb(); }
    public static String sumber() {
        return "Pengaturan koneksi ada di Database.java (atau environment variable BORDER_DB_*).";
    }
}
