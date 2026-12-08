package PBLPBO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

/** Akses data akun ke database (tabel pengguna). Menggantikan penyimpanan array lama. */
public class DataAkun {

    /** Cari akun berdasarkan username. null jika tidak ada. */
    public static Akun cariAkun(String username) throws SQLException {
        String sql = "SELECT id_pengguna, nama_pengguna, email_pengguna, kata_sandi, peran::text AS peran "
                   + "FROM pengguna WHERE LOWER(nama_pengguna) = LOWER(?) "
                   + "ORDER BY (nama_pengguna = ?) DESC LIMIT 1";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, username);
            ps.setString(2, username);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return null;
                return new Akun(rs.getInt("id_pengguna"), rs.getString("nama_pengguna"),
                        rs.getString("email_pengguna"), rs.getString("peran"),
                        rs.getString("kata_sandi"));
            }
        }
    }

    public static boolean cekUsername(String user) throws SQLException {
        return ada("SELECT 1 FROM pengguna WHERE LOWER(nama_pengguna) = LOWER(?)", user);
    }

    public static boolean cekEmail(String mail) throws SQLException {
        return ada("SELECT 1 FROM pengguna WHERE LOWER(email_pengguna) = LOWER(?)", mail);
    }

    private static boolean ada(String sql, String nilai) throws SQLException {
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, nilai);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next();
            }
        }
    }

    /** Lapak milik sebuah akun penjual. */
    public static class LapakAkun {
        public final int id;
        public final String nama;
        LapakAkun(int id, String nama) { this.id = id; this.nama = nama; }
    }

    /** Lapak (pedagang) yang terhubung ke akun ini, atau null jika belum ada. */
    public static LapakAkun cariLapak(int idPengguna) throws SQLException {
        String sql = "SELECT id_pedagang, nama_tenant FROM pedagang WHERE id_pengguna = ? LIMIT 1";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, idPengguna);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? new LapakAkun(rs.getInt(1), rs.getString(2)) : null;
            }
        }
    }

    /** Pendaftaran dari RegisterFrame selalu menjadi Pembeli (peran pelanggan). */
    public static void tambahAkun(String user, String mail, String pass) throws SQLException {
        String sql = "INSERT INTO pengguna(nama_pengguna, email_pengguna, kata_sandi, peran) "
                   + "VALUES (?, ?, ?, 'pelanggan')";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setString(1, user);
            ps.setString(2, mail);
            ps.setString(3, Database.hash(pass));
            ps.executeUpdate();
        }
    }

    /** Password cocok DAN peran sesuai dengan pilihan "Masuk sebagai". */
    public static boolean cekLogin(Akun akun, String pass, String pilihanRole) {
        return akun.peran.equals(Akun.peranDb(pilihanRole))
                && Database.cocok(pass, akun.kataSandi);
    }
}
