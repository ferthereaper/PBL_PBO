package id.ac.polinema;

import java.awt.Component;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import javax.swing.JComboBox;
import javax.swing.JOptionPane;

/**
 * Menyimpan lapak (pedagang) yang sedang aktif.
 *
 * UNTUK INTEGRASI LOGIN: setelah login pedagang berhasil, cukup panggil
 *     Sesi.masuk(idPedagang, namaLapak);
 * lalu buka Main. Semua form (mis. Daftar Pesanan) otomatis memakai lapak itu.
 * Saat logout panggil Sesi.keluar().
 */
public final class Sesi {
    private static Integer idPedagang;
    private static String namaLapak;

    private Sesi() { }

    public static void masuk(int id, String nama) {
        idPedagang = id;
        namaLapak = nama;
    }

    public static void keluar() {
        idPedagang = null;
        namaLapak = null;
    }

    public static boolean sudahMasuk() { return idPedagang != null; }

    public static int idPedagang() {
        if (idPedagang == null) throw new IllegalStateException("Belum masuk sebagai pedagang");
        return idPedagang;
    }

    public static String namaLapak() { return namaLapak == null ? "-" : namaLapak; }

    private static class Item {
        final int id;
        final String nama;
        Item(int id, String nama) { this.id = id; this.nama = nama; }
        @Override public String toString() { return nama; }
    }

    /**
     * PENGGANTI SEMENTARA LOGIN. Dipakai hanya jika belum ada login yang memanggil masuk().
     * Urutan: sudah masuk -> pakai itu; ada lapak.id di db.properties (atau env LAPAK_ID) -> pakai itu;
     * selain itu tampilkan dialog pilih lapak. Hapus pemanggilan ini di Main setelah login teman terpasang.
     */
    public static boolean pastikanLapak(Component parent) {
        if (sudahMasuk()) return true;
        try (Connection c = Db.conn()) {
            String cfg = System.getenv("LAPAK_ID");
            if (cfg == null || cfg.isEmpty()) cfg = Db.properti("lapak.id");
            if (cfg != null) {
                try (PreparedStatement ps = c.prepareStatement(
                        "SELECT nama_tenant FROM pedagang WHERE id_pedagang = ?")) {
                    ps.setInt(1, Integer.parseInt(cfg.trim()));
                    try (ResultSet rs = ps.executeQuery()) {
                        if (rs.next()) {
                            masuk(Integer.parseInt(cfg.trim()), rs.getString(1));
                            return true;
                        }
                    }
                } catch (NumberFormatException ex) {
                    // lapak.id bukan angka -> lanjut ke dialog
                }
            }
            JComboBox<Item> combo = new JComboBox<>();
            try (PreparedStatement ps = c.prepareStatement(
                     "SELECT id_pedagang, nama_tenant FROM pedagang ORDER BY nama_tenant");
                 ResultSet rs = ps.executeQuery()) {
                while (rs.next()) combo.addItem(new Item(rs.getInt(1), rs.getString(2)));
            }
            if (combo.getItemCount() == 0) {
                JOptionPane.showMessageDialog(parent, "Belum ada data pedagang di database.\n"
                    + "Jalankan database/02_skema_dan_seed.sql dulu.");
                return false;
            }
            int pilih = JOptionPane.showConfirmDialog(parent,
                new Object[]{"Pilih lapak (sementara, sebelum login terpasang):", combo},
                "Masuk sebagai lapak", JOptionPane.OK_CANCEL_OPTION, JOptionPane.QUESTION_MESSAGE);
            if (pilih != JOptionPane.OK_OPTION) return false;
            Item it = (Item) combo.getSelectedItem();
            masuk(it.id, it.nama);
            return true;
        } catch (SQLException ex) {
            JOptionPane.showMessageDialog(parent,
                "Gagal terhubung ke database: " + ex.getMessage()
                + "\n\nDatabase : " + Db.url() + "\nUser     : " + Db.user() + "\n" + Db.sumber(),
                "Error", JOptionPane.ERROR_MESSAGE);
            return false;
        }
    }
}
