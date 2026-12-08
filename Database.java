package PBLPBO;

import java.awt.Component;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import javax.swing.JOptionPane;
import org.mindrot.jbcrypt.BCrypt;

/**
 * Satu-satunya tempat pengaturan koneksi database untuk seluruh aplikasi.
 * Nilainya sama dengan yang dipakai TambahLapak.java sebelumnya (Supabase pooler).
 *
 * Opsional: nilai bisa ditimpa lewat environment variable
 * BORDER_DB_URL, BORDER_DB_USER, BORDER_DB_PASS (agar password tidak perlu
 * tersimpan di kode jika proyek dibagikan / masuk ke Git).
 */
public class Database {

    private static final String URL  = env("BORDER_DB_URL",
            "jdbc:postgresql://aws-0-ap-southeast-2.pooler.supabase.com:5432/postgres?sslmode=require");
    private static final String USER = env("BORDER_DB_USER", "postgres.vmxljrfceuyeyogmfqzs");
    private static final String PASS = env("BORDER_DB_PASS", "Museumbrawijaya5");

    private static String env(String nama, String bawaan) {
        String v = System.getenv(nama);
        return (v == null || v.isEmpty()) ? bawaan : v;
    }

    public static String url()  { return URL; }
    public static String user() { return USER; }

    /** Nama database untuk judul jendela (tanpa parameter di belakang URL). */
    public static String namaDb() {
        String n = URL.substring(URL.lastIndexOf('/') + 1);
        int q = n.indexOf('?');
        return q < 0 ? n : n.substring(0, q);
    }

    public static Connection conn() throws SQLException {
        return DriverManager.getConnection(URL, USER, PASS);
    }

    // ===== Password (bcrypt, kompatibel dengan hash $2y$ milik aplikasi web/PHP) =====
    public static String hash(String pass) {
        String h = BCrypt.hashpw(pass, BCrypt.gensalt(10));
        return "$2y$" + h.substring(4); // prefix $2y$ agar sama dengan PHP
    }

    public static boolean cocok(String passPolos, String hash) {
        if (passPolos == null || hash == null) return false;
        try {
            // jBCrypt hanya mengenal prefix $2a$, jadi $2y$ / $2b$ disamakan dulu
            if (hash.startsWith("$2y$") || hash.startsWith("$2b$") || hash.startsWith("$2x$")) {
                hash = "$2a$" + hash.substring(4);
            }
            return BCrypt.checkpw(passPolos, hash);
        } catch (IllegalArgumentException ex) {
            return false;
        }
    }

    public static void tampilError(Component parent, Exception ex) {
        String msg = ex.getMessage();
        if (ex instanceof SQLException && "23505".equals(((SQLException) ex).getSQLState())) {
            msg = "Data sudah ada (username atau email sudah dipakai).";
        }
        JOptionPane.showMessageDialog(parent, "Terjadi kesalahan database:\n" + msg,
                "Error", JOptionPane.ERROR_MESSAGE);
    }
}
