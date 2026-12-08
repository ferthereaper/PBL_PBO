package PBLPBO;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.sql.Types;
import java.text.NumberFormat;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.Iterator;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Random;

public class BrawijayaPembeli extends JFrame {

    // =====================================================================
    //  MODEL DATA
    // =====================================================================
    static class Produk {
        int id;
        String nama, kategori;
        int harga, stok;

        Produk(int id, String nama, String kategori, int harga, int stok) {
            this.id = id;
            this.nama = nama;
            this.kategori = kategori;
            this.harga = harga;
            this.stok = stok;
        }
    }

    static class Lapak {
        int id;
        String nama, kategori;
        boolean buka = true;
        List<Produk> menu = new ArrayList<>();

        Lapak(int id, String nama, String kategori) {
            this.id = id;
            this.nama = nama;
            this.kategori = kategori;
        }
    }

    static class ItemKeranjang {
        Produk produk;
        int jumlah = 1;
        String catatan = "";

        ItemKeranjang(Produk produk) {
            this.produk = produk;
        }
    }

    static class ItemPesanan {
        String nama, catatan;
        int jumlah, harga;

        ItemPesanan(String nama, int jumlah, int harga, String catatan) {
            this.nama = nama;
            this.jumlah = jumlah;
            this.harga = harga;
            this.catatan = catatan;
        }

        int subtotal() {
            return jumlah * harga;
        }
    }

    /** Dilempar saat stok di database tidak cukup ketika menyimpan pesanan. */
    static class StokKurangException extends Exception {
        StokKurangException(String pesan) {
            super(pesan);
        }
    }

    static class Pesanan {
        String noPesanan, lapak, pemesan, waktu, status;
        int total;
        List<ItemPesanan> item = new ArrayList<>();
    }

    // =====================================================================
    //  STATE APLIKASI
    // =====================================================================
    private static final DateTimeFormatter FMT =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"));

    private final List<Lapak> daftarLapak = new ArrayList<>();

    private final boolean guest;            // true = guest, false = login
    private final Akun akunAktif;           // null jika guest
    private Lapak lapakAktif = null;
    private final List<ItemKeranjang> keranjang = new ArrayList<>();
    private List<Pesanan> riwayat = new ArrayList<>();

    // =====================================================================
    //  KOMPONEN UI
    // =====================================================================
    private final CardLayout pageCards = new CardLayout();
    private final JPanel pages = new JPanel(pageCards);

    // header / navigasi
    private JLabel lblUser;
    private JButton navDaftar, navMenu, navKeranjang, navRiwayat;

    // daftar lapak
    private JTextField txtCariLapak;
    private JPanel gridLapak;

    // menu
    private JLabel lblNamaLapak;
    private JButton btnLihatKeranjang;
    private JTextField txtCariMenu;
    private JPanel gridMenu;

    // keranjang
    private JLabel lblSubKeranjang, lblTotal, lblInfoPemesan;
    private JPanel listKeranjang;
    private JTextField txtNamaPemesan;

    // riwayat
    private JLabel lblInfoRiwayat;
    private DefaultTableModel modelRiwayat;
    private JTable tabelRiwayat;
    private JTextArea txtDetail;

    /** akun == null berarti masuk sebagai tamu (guest). */
    public BrawijayaPembeli(Akun akun) {
        this.akunAktif = akun;
        this.guest = (akun == null);

        setTitle("Brawijaya StreetFood - Pembeli");
        setSize(1000, 700);
        setLocationRelativeTo(null);
        setDefaultCloseOperation(EXIT_ON_CLOSE);

        add(buatAplikasi());
        mulaiSesi();
    }

    // =====================================================================
    //  DATABASE (JDBC - PostgreSQL, koneksi lewat class Database)
    // =====================================================================

    // Daftar lapak dari tabel pedagang
    private void muatLapakDariDb() {
        daftarLapak.clear();
        String sql = "SELECT id_pedagang, nama_tenant, kategori_lapak, status_toko::text AS status_toko "
                   + "FROM pedagang ORDER BY nama_tenant";
        try (Connection c = Database.conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                Lapak l = new Lapak(rs.getInt("id_pedagang"), rs.getString("nama_tenant"),
                        rs.getString("kategori_lapak"));
                l.buka = "buka".equalsIgnoreCase(rs.getString("status_toko"));
                daftarLapak.add(l);
            }
        } catch (SQLException ex) {
            Database.tampilError(this, ex);
        }
    }

    // Menu 1 lapak dari tabel menu (stok selalu terbaru)
    private void muatMenuDariDb(Lapak l) {
        l.menu.clear();
        String sql = "SELECT id_menu, nama_menu, kategori, harga, stok FROM menu "
                   + "WHERE id_pedagang = ? ORDER BY nama_menu";
        try (Connection c = Database.conn(); PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, l.id);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    l.menu.add(new Produk(rs.getInt("id_menu"), rs.getString("nama_menu"),
                            rs.getString("kategori"), rs.getBigDecimal("harga").intValue(),
                            rs.getInt("stok")));
                }
            }
        } catch (SQLException ex) {
            Database.tampilError(this, ex);
        }
    }

    // Riwayat pesanan akun yang login (pesanan + item-itemnya)
    private void muatRiwayatDariDb() {
        riwayat = new ArrayList<>();
        if (akunAktif == null) return;

        Map<Integer, Pesanan> peta = new HashMap<>();
        String sqlPesanan = "SELECT o.id_pesanan, o.kode_pesanan, p.nama_tenant, o.nama_pemesan, "
                          + "o.tgl_pesanan, o.total_harga, o.status_pesanan::text AS status "
                          + "FROM pesanan o JOIN pedagang p ON p.id_pedagang = o.id_pedagang "
                          + "WHERE o.id_pengguna = ? ORDER BY o.tgl_pesanan DESC";
        String sqlItem = "SELECT i.id_pesanan, i.nama_menu, i.jumlah, i.harga_satuan, i.catatan "
                       + "FROM item_pesanan i JOIN pesanan o ON o.id_pesanan = i.id_pesanan "
                       + "WHERE o.id_pengguna = ? ORDER BY i.id_item_pesanan";
        try (Connection c = Database.conn()) {
            try (PreparedStatement ps = c.prepareStatement(sqlPesanan)) {
                ps.setInt(1, akunAktif.id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Pesanan p = new Pesanan();
                        p.noPesanan = rs.getString("kode_pesanan");
                        p.lapak = rs.getString("nama_tenant");
                        p.pemesan = rs.getString("nama_pemesan");
                        p.waktu = rs.getTimestamp("tgl_pesanan").toLocalDateTime().format(FMT);
                        p.total = rs.getBigDecimal("total_harga").intValue();
                        p.status = labelStatus(rs.getString("status"));
                        riwayat.add(p);
                        peta.put(rs.getInt("id_pesanan"), p);
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(sqlItem)) {
                ps.setInt(1, akunAktif.id);
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        Pesanan p = peta.get(rs.getInt("id_pesanan"));
                        if (p == null) continue;
                        p.item.add(new ItemPesanan(rs.getString("nama_menu"), rs.getInt("jumlah"),
                                rs.getBigDecimal("harga_satuan").intValue(), rs.getString("catatan")));
                    }
                }
            }
        } catch (SQLException ex) {
            Database.tampilError(this, ex);
        }
    }

    private static String labelStatus(String s) {
        if (s == null || s.isEmpty()) return "-";
        return Character.toUpperCase(s.charAt(0)) + s.substring(1);
    }

    // Simpan pesanan + item + pembayaran QRIS (lunas) dan kurangi stok, dalam 1 transaksi.
    // Mengembalikan kode pesanan yang benar-benar tersimpan.
    private String simpanPesananDb(String kode, Timestamp dibuat, String pemesan, Lapak lapak, int total)
            throws SQLException, StokKurangException {
        for (int percobaan = 0; ; percobaan++) {
            try {
                simpanSekali(kode, dibuat, pemesan, lapak, total);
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

    private void simpanSekali(String kode, Timestamp dibuat, String pemesan, Lapak lapak, int total)
            throws SQLException, StokKurangException {
        try (Connection c = Database.conn()) {
            c.setAutoCommit(false);
            try {
                // 1. kurangi stok (gagal jika stok di database sudah tidak cukup)
                for (ItemKeranjang it : keranjang) {
                    try (PreparedStatement ps = c.prepareStatement(
                            "UPDATE menu SET stok = stok - ? "
                          + "WHERE id_menu = ? AND id_pedagang = ? AND stok >= ?")) {
                        ps.setInt(1, it.jumlah);
                        ps.setInt(2, it.produk.id);
                        ps.setInt(3, lapak.id);
                        ps.setInt(4, it.jumlah);
                        if (ps.executeUpdate() == 0) {
                            throw new StokKurangException("Stok " + it.produk.nama + " tidak mencukupi.");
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
                    if (akunAktif == null) ps.setNull(2, Types.INTEGER);
                    else ps.setInt(2, akunAktif.id);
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
                for (ItemKeranjang it : keranjang) {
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
            } catch (SQLException | StokKurangException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    // =====================================================================
    //  SESI (guest / akun login)
    // =====================================================================
    private void mulaiSesi() {
        lapakAktif = null;
        keranjang.clear();

        if (guest) {
            riwayat = new ArrayList<>();
            txtNamaPemesan.setText("");
            txtNamaPemesan.setEditable(true);
            lblUser.setText("Mode: Guest");
            lblInfoPemesan.setText("Nama pemesan (wajib diisi untuk guest)");
            lblInfoRiwayat.setText("Riwayat guest hanya tersimpan selama aplikasi dibuka.");
        } else {
            txtNamaPemesan.setText(akunAktif.username);
            txtNamaPemesan.setEditable(false);
            lblUser.setText("Login: " + akunAktif.username);
            lblInfoPemesan.setText("Nama pemesan (dari akun login)");
            lblInfoRiwayat.setText("Riwayat pesanan akun " + akunAktif.username + " (dari database).");
            muatRiwayatDariDb();
        }

        txtCariLapak.setText("");
        navMenu.setEnabled(false);

        muatLapakDariDb();
        isiDaftarLapak();
        refreshKeranjang();
        isiRiwayat();
        tampilkan("daftar");
    }

    private void keluar() {
        int ok = JOptionPane.showConfirmDialog(this,
                "Keluar dari sesi ini? Keranjang akan dikosongkan.",
                "Keluar", JOptionPane.YES_NO_OPTION);
        if (ok == JOptionPane.YES_OPTION) {
            keranjang.clear();
            Main.bukaLogin();
            dispose();
        }
    }

    // =====================================================================
    //  KERANGKA APLIKASI (header + navigasi + halaman)
    // =====================================================================
    private JPanel buatAplikasi() {
        JPanel app = new JPanel(new BorderLayout());

        // Header
        JPanel header = new JPanel(new BorderLayout());
        JPanel atas = new JPanel(new BorderLayout());
        atas.add(new JLabel("  BRAWIJAYA StreetFood"), BorderLayout.WEST);
        JPanel kanan = new JPanel(new FlowLayout(FlowLayout.RIGHT));
        lblUser = new JLabel("Mode: Guest");
        JButton btnKeluar = new JButton("Keluar");
        btnKeluar.addActionListener(e -> keluar());
        kanan.add(lblUser);
        kanan.add(btnKeluar);
        atas.add(kanan, BorderLayout.EAST);

        JPanel nav = new JPanel(new FlowLayout(FlowLayout.LEFT));
        navDaftar = new JButton("Daftar Lapak");
        navMenu = new JButton("Menu");
        navKeranjang = new JButton("Keranjang");
        navRiwayat = new JButton("Riwayat");
        navMenu.setEnabled(false);
        navDaftar.addActionListener(e -> {
            muatLapakDariDb();
            isiDaftarLapak();
            tampilkan("daftar");
        });
        navMenu.addActionListener(e -> {
            if (lapakAktif != null) tampilkan("menu");
        });
        navKeranjang.addActionListener(e -> tampilkan("keranjang"));
        navRiwayat.addActionListener(e -> {
            if (!guest) {
                muatRiwayatDariDb();
                isiRiwayat();
            }
            tampilkan("riwayat");
        });
        nav.add(navDaftar);
        nav.add(navMenu);
        nav.add(navKeranjang);
        nav.add(navRiwayat);

        header.add(atas, BorderLayout.NORTH);
        header.add(nav, BorderLayout.SOUTH);

        // Halaman
        pages.add(buatHalamanDaftar(), "daftar");
        pages.add(buatHalamanMenu(), "menu");
        pages.add(buatHalamanKeranjang(), "keranjang");
        pages.add(buatHalamanRiwayat(), "riwayat");

        app.add(header, BorderLayout.NORTH);
        app.add(pages, BorderLayout.CENTER);
        app.add(new JLabel("\u00A9 2026 Brawijaya Street Food. Jl. Besar Ijen No.25A, Klojen, Kota Malang.",
                SwingConstants.CENTER), BorderLayout.SOUTH);
        return app;
    }

    private void tampilkan(String halaman) {
        pageCards.show(pages, halaman);
    }

    // =====================================================================
    //  HALAMAN DAFTAR LAPAK
    // =====================================================================
    private JPanel buatHalamanDaftar() {
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel judul = new JPanel(new GridLayout(2, 1));
        judul.add(bold("Daftar Lapak", 20f));
        judul.add(new JLabel("Pilih lapak favoritmu untuk melihat menu dan memesan."));

        JPanel cari = new JPanel(new BorderLayout(5, 0));
        cari.add(new JLabel("Cari: "), BorderLayout.WEST);
        txtCariLapak = new JTextField();
        cari.add(txtCariLapak, BorderLayout.CENTER);
        onChange(txtCariLapak, this::isiDaftarLapak);

        JPanel atas = new JPanel(new BorderLayout(0, 10));
        atas.add(judul, BorderLayout.NORTH);
        atas.add(cari, BorderLayout.SOUTH);

        gridLapak = new JPanel(new GridLayout(0, 4, 10, 10));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(gridLapak, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(wrap);
        sp.setBorder(null);

        p.add(atas, BorderLayout.NORTH);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private void isiDaftarLapak() {
        gridLapak.removeAll();
        String q = txtCariLapak.getText().trim().toLowerCase();
        for (Lapak l : daftarLapak) {
            if (!q.isEmpty() && !l.nama.toLowerCase().contains(q)
                    && !l.kategori.toLowerCase().contains(q)) continue;
            gridLapak.add(buatKartuLapak(l));
        }
        if (gridLapak.getComponentCount() == 0) {
            gridLapak.add(new JLabel("Lapak tidak ditemukan."));
        }
        gridLapak.revalidate();
        gridLapak.repaint();
    }

    private JPanel buatKartuLapak(Lapak l) {
        JPanel card = new JPanel(new BorderLayout(8, 8));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));

        JLabel avatar = new JLabel(l.nama.substring(0, 1), SwingConstants.CENTER);
        avatar.setFont(avatar.getFont().deriveFont(Font.BOLD, 20f));
        avatar.setPreferredSize(new Dimension(50, 50));
        avatar.setBorder(BorderFactory.createEtchedBorder());

        JPanel info = new JPanel(new GridLayout(0, 1, 2, 2));
        info.add(bold(l.nama, 13f));
        info.add(new JLabel(l.kategori));
        info.add(new JLabel(l.buka ? "Buka" : "Tutup"));

        JPanel atas = new JPanel(new BorderLayout(10, 0));
        atas.add(avatar, BorderLayout.WEST);
        atas.add(info, BorderLayout.CENTER);

        JButton btn = new JButton(l.buka ? "Lihat Menu" : "Tutup");
        btn.setEnabled(l.buka);
        btn.addActionListener(e -> pilihLapak(l));

        card.add(atas, BorderLayout.CENTER);
        card.add(btn, BorderLayout.SOUTH);
        return card;
    }

    private void pilihLapak(Lapak l) {
        if (!keranjang.isEmpty() && lapakAktif != null && lapakAktif.id != l.id) {
            int ok = JOptionPane.showConfirmDialog(this,
                    "Keranjang berisi pesanan dari " + lapakAktif.nama + ".\n"
                    + "Kosongkan keranjang dan pindah ke " + l.nama + "?",
                    "Pindah Lapak", JOptionPane.YES_NO_OPTION);
            if (ok != JOptionPane.YES_OPTION) return;
            keranjang.clear();
        }
        muatMenuDariDb(l);
        lapakAktif = l;
        sinkronkanKeranjang();
        lblNamaLapak.setText(l.nama);
        txtCariMenu.setText("");
        navMenu.setEnabled(true);
        refreshKeranjang();
        isiMenu();
        tampilkan("menu");
    }

    // =====================================================================
    //  HALAMAN MENU
    // =====================================================================
    private JPanel buatHalamanMenu() {
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel teks = new JPanel(new GridLayout(2, 1));
        lblNamaLapak = bold("-", 20f);
        teks.add(lblNamaLapak);
        teks.add(new JLabel("Halaman Pesanan: pilih menu, lalu lanjut ke keranjang."));

        btnLihatKeranjang = new JButton("Lihat Keranjang");
        btnLihatKeranjang.addActionListener(e -> tampilkan("keranjang"));

        JPanel judul = new JPanel(new BorderLayout());
        judul.add(teks, BorderLayout.WEST);
        judul.add(btnLihatKeranjang, BorderLayout.EAST);

        JPanel cari = new JPanel(new BorderLayout(5, 0));
        cari.add(new JLabel("Cari menu: "), BorderLayout.WEST);
        txtCariMenu = new JTextField();
        cari.add(txtCariMenu, BorderLayout.CENTER);
        onChange(txtCariMenu, this::isiMenu);

        JPanel atas = new JPanel(new BorderLayout(0, 10));
        atas.add(judul, BorderLayout.NORTH);
        atas.add(cari, BorderLayout.SOUTH);

        gridMenu = new JPanel(new GridLayout(0, 4, 10, 10));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(gridMenu, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(wrap);
        sp.setBorder(null);
        sp.getVerticalScrollBar().setUnitIncrement(16);

        p.add(atas, BorderLayout.NORTH);
        p.add(sp, BorderLayout.CENTER);
        return p;
    }

    private void isiMenu() {
        gridMenu.removeAll();
        if (lapakAktif != null) {
            String q = txtCariMenu.getText().trim().toLowerCase();
            for (Produk pr : lapakAktif.menu) {
                if (!q.isEmpty() && !pr.nama.toLowerCase().contains(q)
                        && !pr.kategori.toLowerCase().contains(q)) continue;
                gridMenu.add(buatKartuProduk(pr));
            }
            if (gridMenu.getComponentCount() == 0) {
                gridMenu.add(new JLabel("Menu tidak ditemukan."));
            }
        }
        gridMenu.revalidate();
        gridMenu.repaint();
    }

    private JPanel buatKartuProduk(Produk pr) {
        JPanel card = new JPanel(new BorderLayout(5, 8));
        card.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(10, 10, 10, 10)));

        int di = jumlahDiKeranjang(pr);
        JPanel info = new JPanel(new GridLayout(0, 1, 2, 4));
        info.add(bold(pr.nama + (di > 0 ? "  (x" + di + ")" : ""), 13f));
        info.add(new JLabel(pr.kategori));
        info.add(bold(rp(pr.harga), 14f));
        info.add(new JLabel(pr.stok <= 0 ? "Habis" : "Stok " + pr.stok));

        JButton btn = new JButton(pr.stok <= 0 ? "Stok habis" : "+ Tambah");
        btn.setEnabled(pr.stok > 0);
        btn.addActionListener(e -> tambahKeKeranjang(pr));

        card.add(info, BorderLayout.CENTER);
        card.add(btn, BorderLayout.SOUTH);
        return card;
    }

    private void tambahKeKeranjang(Produk pr) {
        ItemKeranjang it = cariItem(pr);
        int sudah = (it == null) ? 0 : it.jumlah;
        if (sudah >= pr.stok) {
            pesan("Stok " + pr.nama + " tidak mencukupi.");
            return;
        }
        if (it == null) keranjang.add(new ItemKeranjang(pr));
        else it.jumlah++;
        refreshKeranjang();
        isiMenu();
    }

    // =====================================================================
    //  HALAMAN KERANJANG / CHECKOUT
    //  - Guest : kolom nama pemesan WAJIB diisi
    //  - Login : nama pemesan otomatis dari akun (tidak bisa diubah)
    // =====================================================================
    private JPanel buatHalamanKeranjang() {
        JPanel p = new JPanel(new BorderLayout(15, 15));
        p.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        // Judul
        JPanel judul = new JPanel(new GridLayout(2, 1));
        judul.add(bold("Halaman Checkout", 20f));
        lblSubKeranjang = new JLabel();
        judul.add(lblSubKeranjang);
        p.add(judul, BorderLayout.NORTH);

        // Kiri: detail pesanan
        JPanel kiri = new JPanel(new BorderLayout(5, 5));
        kiri.setBorder(BorderFactory.createTitledBorder("Detail Pesanan"));
        JPanel kepala = new JPanel(new GridLayout(1, 4, 10, 0));
        kepala.add(bold("MENU", 11f));
        kepala.add(bold("JUMLAH", 11f));
        kepala.add(bold("SUBTOTAL", 11f));
        kepala.add(new JLabel(""));
        kiri.add(kepala, BorderLayout.NORTH);

        listKeranjang = new JPanel();
        listKeranjang.setLayout(new BoxLayout(listKeranjang, BoxLayout.Y_AXIS));
        JPanel wrap = new JPanel(new BorderLayout());
        wrap.add(listKeranjang, BorderLayout.NORTH);
        JScrollPane sp = new JScrollPane(wrap);
        sp.setHorizontalScrollBarPolicy(ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        sp.getVerticalScrollBar().setUnitIncrement(16);
        kiri.add(sp, BorderLayout.CENTER);
        p.add(kiri, BorderLayout.CENTER);

        // Kanan: ringkasan
        JPanel ringkasan = new JPanel(new GridLayout(0, 1, 5, 8));
        ringkasan.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createTitledBorder("Ringkasan"),
                BorderFactory.createEmptyBorder(5, 10, 10, 10)));

        JPanel barisTotal = new JPanel(new BorderLayout());
        barisTotal.add(new JLabel("Total Pesanan"), BorderLayout.WEST);
        lblTotal = bold("Rp 0", 16f);
        barisTotal.add(lblTotal, BorderLayout.EAST);

        lblInfoPemesan = new JLabel("Nama pemesan");
        txtNamaPemesan = new JTextField();

        JButton btnBayar = new JButton("Bayar dengan QRIS");
        JButton btnTambahLain = new JButton("+ Tambah menu lain");
        JButton btnKosongkan = new JButton("Kosongkan Keranjang");

        ringkasan.add(barisTotal);
        ringkasan.add(lblInfoPemesan);
        ringkasan.add(txtNamaPemesan);
        ringkasan.add(btnBayar);
        ringkasan.add(btnTambahLain);
        ringkasan.add(btnKosongkan);

        JPanel kananWrap = new JPanel(new BorderLayout());
        kananWrap.add(ringkasan, BorderLayout.NORTH);
        kananWrap.setPreferredSize(new Dimension(300, 0));
        p.add(kananWrap, BorderLayout.EAST);

        btnBayar.addActionListener(e -> bayar());
        btnTambahLain.addActionListener(e -> tampilkan(lapakAktif == null ? "daftar" : "menu"));
        btnKosongkan.addActionListener(e -> {
            if (keranjang.isEmpty()) {
                pesan("Keranjang sudah kosong.");
                return;
            }
            int ok = JOptionPane.showConfirmDialog(this, "Kosongkan semua isi keranjang?",
                    "Kosongkan Keranjang", JOptionPane.YES_NO_OPTION);
            if (ok == JOptionPane.YES_OPTION) {
                keranjang.clear();
                refreshKeranjang();
                isiMenu();
            }
        });
        return p;
    }

    private void refreshKeranjang() {
        listKeranjang.removeAll();
        int n = jumlahItem();
        navKeranjang.setText(n > 0 ? "Keranjang (" + n + ")" : "Keranjang");
        btnLihatKeranjang.setText(n > 0 ? "Lihat Keranjang (" + n + ")" : "Lihat Keranjang");

        if (keranjang.isEmpty()) {
            lblSubKeranjang.setText("Keranjang masih kosong. Pilih menu dari lapak dulu.");
            listKeranjang.add(new JLabel("Belum ada menu di keranjang."));
        } else {
            lblSubKeranjang.setText("Periksa pesananmu dari " + lapakAktif.nama + " sebelum membayar.");
            for (ItemKeranjang it : keranjang) {
                listKeranjang.add(buatBarisKeranjang(it));
                listKeranjang.add(Box.createVerticalStrut(5));
            }
        }
        lblTotal.setText(rp(totalKeranjang()));
        listKeranjang.revalidate();
        listKeranjang.repaint();
    }

    private JPanel buatBarisKeranjang(ItemKeranjang it) {
        JPanel row = new JPanel(new GridLayout(1, 4, 10, 0));
        row.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createEtchedBorder(),
                BorderFactory.createEmptyBorder(6, 6, 6, 6)));

        // Kolom 1: menu + catatan
        JPanel kolMenu = new JPanel();
        kolMenu.setLayout(new BoxLayout(kolMenu, BoxLayout.Y_AXIS));
        kolMenu.add(bold(it.produk.nama, 13f));
        kolMenu.add(new JLabel(rp(it.produk.harga) + " / porsi"));
        JTextField txtCatatan = new JTextField(it.catatan);
        txtCatatan.setBorder(BorderFactory.createTitledBorder("Catatan, mis. tidak pedas"));
        onChange(txtCatatan, () -> it.catatan = txtCatatan.getText());
        kolMenu.add(txtCatatan);

        // Kolom 2: jumlah
        JButton btnMin = new JButton("-");
        JButton btnPlus = new JButton("+");
        JLabel lblJml = bold(String.valueOf(it.jumlah), 13f);
        JPanel jml = new JPanel(new FlowLayout(FlowLayout.LEFT, 5, 0));
        jml.add(btnMin);
        jml.add(lblJml);
        jml.add(btnPlus);
        btnMin.setEnabled(it.jumlah > 1);

        btnMin.addActionListener(e -> {
            if (it.jumlah > 1) {
                it.jumlah--;
                refreshKeranjang();
                isiMenu();
            }
        });
        btnPlus.addActionListener(e -> {
            if (it.jumlah >= it.produk.stok) {
                pesan("Stok " + it.produk.nama + " hanya tersisa " + it.produk.stok + ".");
                return;
            }
            it.jumlah++;
            refreshKeranjang();
            isiMenu();
        });

        // Kolom 3: subtotal
        JLabel lblSub = new JLabel(rp(it.jumlah * it.produk.harga));

        // Kolom 4: hapus
        JButton btnHapus = new JButton("Hapus");
        btnHapus.addActionListener(e -> {
            keranjang.remove(it);
            refreshKeranjang();
            isiMenu();
        });

        row.add(kolMenu);
        row.add(tengah(jml));
        row.add(tengah(lblSub));
        row.add(tengah(btnHapus));
        row.setMaximumSize(new Dimension(Integer.MAX_VALUE, row.getPreferredSize().height));
        return row;
    }

    // =====================================================================
    //  PEMBAYARAN QRIS (DEMO)
    // =====================================================================
    private void bayar() {
        if (keranjang.isEmpty()) {
            pesan("Keranjang masih kosong!");
            return;
        }
        String pemesan = txtNamaPemesan.getText().trim();
        if (guest && pemesan.isEmpty()) {
            pesan("Nama pemesan wajib diisi untuk guest!");
            txtNamaPemesan.requestFocus();
            return;
        }
        for (ItemKeranjang it : keranjang) {
            if (it.jumlah > it.produk.stok) {
                pesan("Stok " + it.produk.nama + " tidak mencukupi. Sisa: " + it.produk.stok);
                return;
            }
        }
        bukaPembayaran(pemesan);
    }

    private void bukaPembayaran(String pemesan) {
        final int total = totalKeranjang();
        final String no = buatNoPesanan();
        final Timestamp dibuat = new Timestamp(System.currentTimeMillis());
        final String waktu = LocalDateTime.now().format(FMT);
        final Lapak lapak = lapakAktif;

        JDialog d = new JDialog(this, "Pembayaran QRIS", true);
        d.setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));

        JLabel judul = bold("Selesaikan Pembayaran", 18f);
        JLabel petunjuk = new JLabel("Scan QRIS dan bayar sebelum waktu habis.");
        JLabel lblWaktu = bold(formatWaktu(300), 28f);

        JPanel qr = new JPanel(new GridBagLayout());
        qr.setBorder(BorderFactory.createEtchedBorder());
        qr.add(new JLabel("<html><center>QRIS CONTOH<br>(bukan QR asli)</center></html>"));
        qr.setPreferredSize(new Dimension(200, 200));
        qr.setMaximumSize(new Dimension(200, 200));

        JLabel lblTotalBayar = bold("Total Transaksi: " + rp(total), 14f);

        JLabel langkah = new JLabel("<html><body style='width:320px'>"
                + "1. Buka aplikasi pembayaran (LinkAja, Dana, GoPay, atau e-wallet lainnya).<br>"
                + "2. Scan QRIS, kemudian bayar.</body></html>");
        JLabel demo = new JLabel("<html><body style='width:320px'>"
                + "<b>Mode demo:</b> belum terhubung ke layanan pembayaran. "
                + "Gunakan tombol di bawah untuk mensimulasikan pembayaran.</body></html>");

        StringBuilder sb = new StringBuilder();
        sb.append("No Pesanan : ").append(no).append("\n");
        sb.append("Lapak      : ").append(lapak.nama).append("\n");
        sb.append("Pemesan    : ").append(pemesan).append("\n");
        sb.append("Tanggal    : ").append(waktu).append("\n");
        sb.append("Status     : Menunggu Pembayaran\n\n");
        for (ItemKeranjang it : keranjang) {
            sb.append(it.produk.nama).append(" x").append(it.jumlah)
                    .append("  ").append(rp(it.jumlah * it.produk.harga)).append("\n");
        }
        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane spArea = new JScrollPane(area);
        spArea.setPreferredSize(new Dimension(340, 120));
        spArea.setMaximumSize(new Dimension(340, 120));

        JButton btnBayar = new JButton("Simulasi: Saya Sudah Bayar");
        JButton btnBatal = new JButton("Batalkan Pembayaran");
        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        tombol.add(btnBayar);
        tombol.add(btnBatal);

        p.add(tengahX(judul));
        p.add(tengahX(petunjuk));
        p.add(Box.createVerticalStrut(5));
        p.add(tengahX(lblWaktu));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(qr));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(lblTotalBayar));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(langkah));
        p.add(Box.createVerticalStrut(6));
        p.add(tengahX(demo));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(spArea));
        p.add(Box.createVerticalStrut(10));
        p.add(tengahX(tombol));

        // hasil: 0 = dibatalkan/ditutup, 1 = dibayar, 2 = waktu habis
        final int[] hasil = {0};
        final int[] sisa = {300}; // 5 menit
        final Timer[] timer = new Timer[1];
        timer[0] = new Timer(1000, e -> {
            sisa[0]--;
            lblWaktu.setText(formatWaktu(sisa[0]));
            if (sisa[0] <= 0) {
                hasil[0] = 2;
                d.dispose();
            }
        });
        timer[0].start();

        btnBayar.addActionListener(e -> {
            hasil[0] = 1;
            d.dispose();
        });
        btnBatal.addActionListener(e -> {
            hasil[0] = 0;
            d.dispose();
        });

        d.add(new JScrollPane(p));
        d.setSize(440, 700);
        d.setLocationRelativeTo(this);
        d.setVisible(true); // menunggu sampai dialog ditutup
        timer[0].stop();

        if (hasil[0] == 1) {
            selesaikanPesanan(no, dibuat, waktu, pemesan, lapak, total);
        } else if (hasil[0] == 2) {
            pesan("Waktu pembayaran habis. Pembayaran dibatalkan, keranjang tetap tersimpan.");
        }
    }

    // Setelah pembayaran sukses -> simpan ke database, pesanan masuk Riwayat
    private void selesaikanPesanan(String kodeAwal, Timestamp dibuat, String waktu, String pemesan,
                                   Lapak lapak, int total) {
        String no;
        try {
            no = simpanPesananDb(kodeAwal, dibuat, pemesan, lapak, total);
        } catch (StokKurangException ex) {
            pesan(ex.getMessage() + "\nPesanan tidak disimpan. Silakan sesuaikan keranjang.");
            muatMenuDariDb(lapak);
            sinkronkanKeranjang();
            refreshKeranjang();
            isiMenu();
            return;
        } catch (SQLException ex) {
            Database.tampilError(this, ex);
            return;
        }

        // stok lokal ikut berkurang
        for (ItemKeranjang it : keranjang) {
            it.produk.stok -= it.jumlah;
        }

        if (guest) {
            Pesanan ps = new Pesanan();
            ps.noPesanan = no;
            ps.lapak = lapak.nama;
            ps.pemesan = pemesan;
            ps.waktu = waktu;
            ps.total = total;
            ps.status = "Menunggu";
            for (ItemKeranjang it : keranjang) {
                ps.item.add(new ItemPesanan(it.produk.nama, it.jumlah, it.produk.harga, it.catatan));
            }
            riwayat.add(0, ps);
        } else {
            muatRiwayatDariDb();
        }
        keranjang.clear();

        refreshKeranjang();
        isiMenu();
        isiRiwayat();
        tampilkan("riwayat");
        pesan("Pembayaran berhasil! Pesanan " + no + " sudah tersimpan dan masuk ke Riwayat.");
    }

    // =====================================================================
    //  HALAMAN RIWAYAT
    // =====================================================================
    private JPanel buatHalamanRiwayat() {
        JPanel p = new JPanel(new BorderLayout(10, 10));
        p.setBorder(BorderFactory.createEmptyBorder(15, 15, 15, 15));

        JPanel judul = new JPanel(new GridLayout(2, 1));
        judul.add(bold("Riwayat Pesanan", 20f));
        lblInfoRiwayat = new JLabel();
        judul.add(lblInfoRiwayat);
        p.add(judul, BorderLayout.NORTH);

        String[] kolom = {"No Pesanan", "Lapak", "Tanggal", "Pemesan", "Total", "Status"};
        modelRiwayat = new DefaultTableModel(kolom, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tabelRiwayat = new JTable(modelRiwayat);
        tabelRiwayat.getSelectionModel().addListSelectionListener(e -> {
            if (e.getValueIsAdjusting()) return;
            int row = tabelRiwayat.getSelectedRow();
            if (row >= 0 && row < riwayat.size()) tampilDetail(riwayat.get(row));
        });

        txtDetail = new JTextArea(10, 40);
        txtDetail.setEditable(false);
        txtDetail.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane spDetail = new JScrollPane(txtDetail);
        spDetail.setBorder(BorderFactory.createTitledBorder("Detail Pesanan"));

        JSplitPane split = new JSplitPane(JSplitPane.VERTICAL_SPLIT, new JScrollPane(tabelRiwayat), spDetail);
        split.setResizeWeight(0.5);
        p.add(split, BorderLayout.CENTER);
        return p;
    }

    private void isiRiwayat() {
        modelRiwayat.setRowCount(0);
        for (Pesanan ps : riwayat) {
            modelRiwayat.addRow(new Object[]{ps.noPesanan, ps.lapak, ps.waktu,
                    ps.pemesan, rp(ps.total), ps.status});
        }
        txtDetail.setText(riwayat.isEmpty()
                ? "Belum ada riwayat pesanan.\nRiwayat muncul setelah pembayaran dan pemesanan selesai."
                : "Pilih pesanan di tabel untuk melihat detail.");
    }

    private void tampilDetail(Pesanan ps) {
        StringBuilder sb = new StringBuilder();
        sb.append("No Pesanan : ").append(ps.noPesanan).append("\n");
        sb.append("Lapak      : ").append(ps.lapak).append("\n");
        sb.append("Tanggal    : ").append(ps.waktu).append("\n");
        sb.append("Pemesan    : ").append(ps.pemesan).append("\n");
        sb.append("Status     : ").append(ps.status).append("\n");
        sb.append("--------------------------------------------\n");
        for (ItemPesanan it : ps.item) {
            sb.append(it.nama).append("  x").append(it.jumlah)
                    .append("  ").append(rp(it.subtotal())).append("\n");
            if (it.catatan != null && !it.catatan.trim().isEmpty()) {
                sb.append("   Catatan: ").append(it.catatan.trim()).append("\n");
            }
        }
        sb.append("--------------------------------------------\n");
        sb.append("Total      : ").append(rp(ps.total)).append("\n");
        txtDetail.setText(sb.toString());
        txtDetail.setCaretPosition(0);
    }

    // =====================================================================
    //  UTILITAS
    // =====================================================================
    private ItemKeranjang cariItem(Produk pr) {
        for (ItemKeranjang it : keranjang) {
            if (it.produk.id == pr.id) return it;
        }
        return null;
    }

    // Setelah menu dimuat ulang dari database: samakan isi keranjang dengan stok terbaru
    private void sinkronkanKeranjang() {
        boolean berubah = false;
        Iterator<ItemKeranjang> iter = keranjang.iterator();
        while (iter.hasNext()) {
            ItemKeranjang it = iter.next();
            Produk baru = null;
            if (lapakAktif != null) {
                for (Produk p : lapakAktif.menu) {
                    if (p.id == it.produk.id) baru = p;
                }
            }
            if (baru == null || baru.stok <= 0) {
                iter.remove();
                berubah = true;
                continue;
            }
            it.produk = baru;
            if (it.jumlah > baru.stok) {
                it.jumlah = baru.stok;
                berubah = true;
            }
        }
        if (berubah) {
            pesan("Sebagian isi keranjang disesuaikan dengan stok terbaru.");
        }
    }

    private int jumlahDiKeranjang(Produk pr) {
        ItemKeranjang it = cariItem(pr);
        return it == null ? 0 : it.jumlah;
    }

    private int jumlahItem() {
        int n = 0;
        for (ItemKeranjang it : keranjang) n += it.jumlah;
        return n;
    }

    private int totalKeranjang() {
        int t = 0;
        for (ItemKeranjang it : keranjang) t += it.jumlah * it.produk.harga;
        return t;
    }

    private String buatNoPesanan() {
        String huruf = "ABCDEFGHJKLMNPQRSTUVWXYZ0123456789";
        Random r = new Random();
        StringBuilder sb = new StringBuilder("BSF-");
        sb.append(LocalDateTime.now().format(DateTimeFormatter.ofPattern("yyMMdd")));
        sb.append("-");
        for (int i = 0; i < 6; i++) sb.append(huruf.charAt(r.nextInt(huruf.length())));
        return sb.toString();
    }

    private static String formatWaktu(int detik) {
        return String.format("%02d:%02d", detik / 60, detik % 60);
    }

    private static String rp(int n) {
        return "Rp " + NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")).format(n);
    }

    private static JLabel bold(String teks, float ukuran) {
        JLabel l = new JLabel(teks);
        l.setFont(l.getFont().deriveFont(Font.BOLD, ukuran));
        return l;
    }

    // taruh komponen di tengah secara vertikal, rata kiri
    private static JPanel tengah(JComponent c) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.WEST;
        g.weightx = 1;
        p.add(c, g);
        return p;
    }

    // rata tengah untuk BoxLayout vertikal
    private static JComponent tengahX(JComponent c) {
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        return c;
    }

    private void onChange(JTextField f, Runnable aksi) {
        f.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { aksi.run(); }
            public void removeUpdate(DocumentEvent e) { aksi.run(); }
            public void changedUpdate(DocumentEvent e) { aksi.run(); }
        });
    }

    private void pesan(String isi) {
        JOptionPane.showMessageDialog(this, isi);
    }
}
