package PBLPBO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Random;

/**
 * Semua akses database untuk halaman pembeli (JDBC PostgreSQL, koneksi lewat class Database).
 * Class ini tidak menampilkan dialog apa pun: error dilempar sebagai SQLException
 * dan ditampilkan oleh pemanggil (PembeliFrame).
 */
final class PembeliRepository {

    private PembeliRepository() { }

    // Daftar lapak dari tabel pedagang
    static List<PembeliLapak> semuaLapak() throws SQLException {
        List<PembeliLapak> hasil = new ArrayList<>();
        String sql = "SELECT id_pedagang, nama_tenant, kategori_lapak, status_toko::text AS status_toko "
                   + "FROM pedagang ORDER BY nama_tenant";
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                PembeliLapak l = new PembeliLapak(rs.getInt("id_pedagang"), rs.getString("nama_tenant"),
                        rs.getString("kategori_lapak"));
                l.buka = "buka".equalsIgnoreCase(rs.getString("status_toko"));
                hasil.add(l);
            }
        }
        return hasil;
    }

    // Menu 1 lapak dari tabel menu (stok selalu terbaru); mengisi l.menu
    static void muatMenu(PembeliLapak l) throws SQLException {
        l.menu.clear();
        String sql = "SELECT id_menu, nama_menu, kategori, harga, stok FROM menu "
                   + "WHERE id_pedagang = ? ORDER BY nama_menu";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, l.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    l.menu.add(new PembeliProduk(rs.getInt("id_menu"), rs.getString("nama_menu"),
                            rs.getString("kategori"), rs.getBigDecimal("harga").intValue(),
                            rs.getInt("stok")));
                }
            }
        }
    }

    // Riwayat pesanan satu akun (pesanan + item-itemnya)
    static List<PembeliPesanan> riwayat(int idPengguna) throws SQLException {
        List<PembeliPesanan> hasil = new ArrayList<>();
        Map<Integer, PembeliPesanan> peta = new HashMap<>();
        String sqlPesanan = "SELECT o.id_pesanan, o.kode_pesanan, p.nama_tenant, o.nama_pemesan, "
                          + "o.tgl_pesanan, o.total_harga, o.status_pesanan::text AS status "
                          + "FROM pesanan o JOIN pedagang p ON p.id_pedagang = o.id_pedagang "
                          + "WHERE o.id_pengguna = ? ORDER BY o.tgl_pesanan DESC";
        String sqlItem = "SELECT i.id_pesanan, i.nama_menu, i.jumlah, i.harga_satuan, i.catatan "
                       + "FROM item_pesanan i JOIN pesanan o ON o.id_pesanan = i.id_pesanan "
                       + "WHERE o.id_pengguna = ? ORDER BY i.id_item_pesanan";
        try (Connection c = Database.conn()) {
            try (PreparedStatement ps = c.prepareStatement(sqlPesanan)) {
                ps.setInt(1, idPengguna);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PembeliPesanan p = new PembeliPesanan();
                        p.noPesanan = rs.getString("kode_pesanan");
                        p.lapak = rs.getString("nama_tenant");
                        p.pemesan = rs.getString("nama_pemesan");
                        p.waktu = rs.getTimestamp("tgl_pesanan").toLocalDateTime().format(PembeliUtil.FMT_WAKTU);
                        p.total = rs.getBigDecimal("total_harga").intValue();
                        p.status = labelStatus(rs.getString("status"));
                        hasil.add(p);
                        peta.put(rs.getInt("id_pesanan"), p);
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(sqlItem)) {
                ps.setInt(1, idPengguna);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        PembeliPesanan p = peta.get(rs.getInt("id_pesanan"));
                        if (p == null) continue;
                        p.item.add(new PembeliItemPesanan(rs.getString("nama_menu"), rs.getInt("jumlah"),
                                rs.getBigDecimal("harga_satuan").intValue(), rs.getString("catatan")));
                    }
                }
            }
        }
        return hasil;
    }

    private static String labelStatus(String s) {
        if (s == null || s.isEmpty()) return "-";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    /**
     * Simpan pesanan + item + pembayaran QRIS (lunas) dan kurangi stok, dalam 1 transaksi.
     * idPengguna == null untuk guest. Mengembalikan kode pesanan yang benar-benar tersimpan.
     */
    static String simpan(String kode, Timestamp dibuat, String pemesan, PembeliLapak lapak, int total,
                         Integer idPengguna, List<PembeliItemKeranjang> keranjang)
            throws SQLException, PembeliStokKurangException {
        for (int percobaan = 0; ; percobaan++) {
            try {
                simpanSekali(kode, dibuat, pemesan, lapak, total, idPengguna, keranjang);
                return kode;
            } catch (SQLException ex) {
                // kode_pesanan bentrok (sangat jarang) -> buat kode baru lalu coba lagi
                if (percobaan < 2 && "23505".equals(ex.getSQLState())) {
                    kode = buatNoPesanan();
                    continue;
                }
                throw ex;
            }
        }
    }

    private static void simpanSekali(String kode, Timestamp dibuat, String pemesan, PembeliLapak lapak, int total,
                                     Integer idPengguna, List<PembeliItemKeranjang> keranjang)
            throws SQLException, PembeliStokKurangException {
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            try {
                // 1. kurangi stok (gagal jika stok di database sudah tidak cukup)
                for (PembeliItemKeranjang it : keranjang) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE menu SET stok = stok - ? "
                          + "WHERE id_menu = ? AND id_pedagang = ? AND stok >= ?")) {
                        ps.setInt(1, it.jumlah);
                        ps.setInt(2, it.produk.id);
                        ps.setInt(3, lapak.id);
                        ps.setInt(4, it.jumlah);
                        if (ps.executeUpdate() == 0) {
                            throw new PembeliStokKurangException("Stok " + it.produk.nama + " tidak mencukupi.");
                        }
                    }
                }

                // 2. pesanan
                int idPesanan;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO pesanan(kode_pesanan, id_pengguna, nama_pemesan, id_pedagang, "
                      + "tgl_pesanan, total_harga, status_pesanan) "
                      + "VALUES (?, ?, ?, ?, ?, ?, 'menunggu') RETURNING id_pesanan")) {
                    ps.setString(1, kode);
                    if (idPengguna == null) ps.setNull(2, Types.INTEGER);
                    else ps.setInt(2, idPengguna);
                    ps.setString(3, pemesan);
                    ps.setInt(4, lapak.id);
                    ps.setTimestamp(5, dibuat);
                    ps.setInt(6, total);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        idPesanan = rs.getInt(1);
                    }
                }

                // 3. item pesanan
                for (PembeliItemKeranjang it : keranjang) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "INSERT INTO item_pesanan(id_pesanan, id_menu, id_pedagang, nama_menu, "
                          + "jumlah, harga_satuan, subtotal_item, catatan) VALUES (?,?,?,?,?,?,?,?)")) {
                        ps.setInt(1, idPesanan);
                        ps.setInt(2, it.produk.id);
                        ps.setInt(3, lapak.id);
                        ps.setString(4, it.produk.nama);
                        ps.setInt(5, it.jumlah);
                        ps.setInt(6, it.produk.harga);
                        ps.setInt(7, it.jumlah * it.produk.harga);
                        String cat = it.catatan == null ? "" : it.catatan.trim();
                        if (cat.isEmpty()) ps.setNull(8, Types.VARCHAR);
                        else ps.setString(8, cat);
                        ps.executeUpdate();
                    }
                }

                // 4. pembayaran QRIS (simulasi: langsung lunas)
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO pembayaran(id_pesanan, metode_pembayaran, jumlah_bayar, "
                      + "status_pembayaran, dibuat_pada, kedaluwarsa_pada, tgl_pembayaran) "
                      + "VALUES (?, 'qris', ?, 'lunas', ?, ?, now())")) {
                    ps.setInt(1, idPesanan);
                    ps.setInt(2, total);
                    ps.setTimestamp(3, dibuat);
                    ps.setTimestamp(4, new Timestamp(dibuat.getTime() + 5 * 60 * 1000L));
                    ps.executeUpdate();
                }

                c.commit();
            } catch (SQLException | PembeliStokKurangException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    /** Contoh hasil: BSF-261209-K7X2PQ */
    static String buatNoPesanan() {
        String huruf = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789";
        Random r = new Random();
        StringBuilder sb = new StringBuilder("BSF-");
        sb.append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd")));
        sb.append("-");
        for (int i = 0; i < 6; i++) sb.append(huruf.charAt(r.nextInt(huruf.length())));
        return sb.toString();
    }
}
