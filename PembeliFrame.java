package PBLPBO;

import static PBLPBO.PembeliUtil.bold;
import static PBLPBO.PembeliUtil.rp;
import static PBLPBO.PembeliUtil.tengah;
import static PBLPBO.PembeliUtil.FMT_WAKTU;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import java.awt.*;
import java.sql.SQLException;
import java.sql.Timestamp;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;

/**
 * Halaman pembeli (guest atau akun login): daftar lapak, menu, keranjang, pembayaran QRIS, riwayat.
 * Model data: PembeliProduk, PembeliLapak, PembeliItemKeranjang, PembeliItemPesanan, PembeliPesanan.
 * Akses database: PembeliRepository. Dialog bayar: PembeliDialogQris. Fungsi format/tampilan: PembeliUtil.
 */
public class PembeliFrame extends JFrame {

    // =====================================================================
    //  STATE APLIKASI
    // =====================================================================
    private final List<PembeliLapak> daftarLapak = new ArrayList<>();

    private final boolean guest;            // true = guest, false = login
    private final Akun akunAktif;           // null jika guest
    private PembeliLapak lapakAktif = null;
    private final List<PembeliItemKeranjang> keranjang = new ArrayList<>();
    private List<PembeliPesanan> riwayat = new ArrayList<>();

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
    public PembeliFrame(Akun akun) {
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
    //  DATABASE (query ada di class PembeliRepository; error ditampilkan di sini)
    // =====================================================================
    private void muatLapakDariDb() {
        daftarLapak.clear();
        try {
            daftarLapak.addAll(PembeliRepository.semuaLapak());
        } catch (SQLException ex) {
            Database.tampilError(this, ex);
        }
    }

    private void muatMenuDariDb(PembeliLapak l) {
        try {
            PembeliRepository.muatMenu(l);
        } catch (SQLException ex) {
            Database.tampilError(this, ex);
        }
    }

    private void muatRiwayatDariDb() {
        riwayat = new ArrayList<>();
        if (akunAktif == null) return;
        try {
            riwayat = PembeliRepository.riwayat(akunAktif.id);
        } catch (SQLException ex) {
            Database.tampilError(this, ex);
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
        for (PembeliLapak l : daftarLapak) {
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

    private JPanel buatKartuLapak(PembeliLapak l) {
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

    private void pilihLapak(PembeliLapak l) {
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
            for (PembeliProduk pr : lapakAktif.menu) {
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

    private JPanel buatKartuProduk(PembeliProduk pr) {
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

    private void tambahKeKeranjang(PembeliProduk pr) {
        PembeliItemKeranjang it = cariItem(pr);
        int sudah = (it == null) ? 0 : it.jumlah;
        if (sudah >= pr.stok) {
            pesan("Stok " + pr.nama + " tidak mencukupi.");
            return;
        }
        if (it == null) keranjang.add(new PembeliItemKeranjang(pr));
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
            for (PembeliItemKeranjang it : keranjang) {
                listKeranjang.add(buatBarisKeranjang(it));
                listKeranjang.add(Box.createVerticalStrut(5));
            }
        }
        lblTotal.setText(rp(totalKeranjang()));
        listKeranjang.revalidate();
        listKeranjang.repaint();
    }

    private JPanel buatBarisKeranjang(PembeliItemKeranjang it) {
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
        for (PembeliItemKeranjang it : keranjang) {
            if (it.jumlah > it.produk.stok) {
                pesan("Stok " + it.produk.nama + " tidak mencukupi. Sisa: " + it.produk.stok);
                return;
            }
        }
        bukaPembayaran(pemesan);
    }

    private void bukaPembayaran(String pemesan) {
        final int total = totalKeranjang();
        final String no = PembeliRepository.buatNoPesanan();
        final Timestamp dibuat = new Timestamp(System.currentTimeMillis());
        final String waktu = LocalDateTime.now().format(FMT_WAKTU);
        final PembeliLapak lapak = lapakAktif;

        int hasil = new PembeliDialogQris(this, no, waktu, pemesan, lapak, total, keranjang).tampilkan();

        if (hasil == PembeliDialogQris.DIBAYAR) {
            selesaikanPesanan(no, dibuat, waktu, pemesan, lapak, total);
        } else if (hasil == PembeliDialogQris.WAKTU_HABIS) {
            pesan("Waktu pembayaran habis. Pembayaran dibatalkan, keranjang tetap tersimpan.");
        }
    }

    // Setelah pembayaran sukses -> simpan ke database, pesanan masuk Riwayat
    private void selesaikanPesanan(String kodeAwal, Timestamp dibuat, String waktu, String pemesan,
                                   PembeliLapak lapak, int total) {
        String no;
        try {
            no = PembeliRepository.simpan(kodeAwal, dibuat, pemesan, lapak, total,
                    akunAktif == null ? null : akunAktif.id, keranjang);
        } catch (PembeliStokKurangException ex) {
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
        for (PembeliItemKeranjang it : keranjang) {
            it.produk.stok -= it.jumlah;
        }

        if (guest) {
            PembeliPesanan ps = new PembeliPesanan();
            ps.noPesanan = no;
            ps.lapak = lapak.nama;
            ps.pemesan = pemesan;
            ps.waktu = waktu;
            ps.total = total;
            ps.status = "Menunggu";
            for (PembeliItemKeranjang it : keranjang) {
                ps.item.add(new PembeliItemPesanan(it.produk.nama, it.jumlah, it.produk.harga, it.catatan));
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
        for (PembeliPesanan ps : riwayat) {
            modelRiwayat.addRow(new Object[]{ps.noPesanan, ps.lapak, ps.waktu,
                    ps.pemesan, rp(ps.total), ps.status});
        }
        txtDetail.setText(riwayat.isEmpty()
                ? "Belum ada riwayat pesanan.\nRiwayat muncul setelah pembayaran dan pemesanan selesai."
                : "Pilih pesanan di tabel untuk melihat detail.");
    }

    private void tampilDetail(PembeliPesanan ps) {
        StringBuilder sb = new StringBuilder();
        sb.append("No Pesanan : ").append(ps.noPesanan).append("\n");
        sb.append("Lapak      : ").append(ps.lapak).append("\n");
        sb.append("Tanggal    : ").append(ps.waktu).append("\n");
        sb.append("Pemesan    : ").append(ps.pemesan).append("\n");
        sb.append("Status     : ").append(ps.status).append("\n");
        sb.append("--------------------------------------------\n");
        for (PembeliItemPesanan it : ps.item) {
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
    private PembeliItemKeranjang cariItem(PembeliProduk pr) {
        for (PembeliItemKeranjang it : keranjang) {
            if (it.produk.id == pr.id) return it;
        }
        return null;
    }

    // Setelah menu dimuat ulang dari database: samakan isi keranjang dengan stok terbaru
    private void sinkronkanKeranjang() {
        boolean berubah = false;
        Iterator<PembeliItemKeranjang> iter = keranjang.iterator();
        while (iter.hasNext()) {
            PembeliItemKeranjang it = iter.next();
            PembeliProduk baru = null;
            if (lapakAktif != null) {
                for (PembeliProduk p : lapakAktif.menu) {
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

    private int jumlahDiKeranjang(PembeliProduk pr) {
        PembeliItemKeranjang it = cariItem(pr);
        return it == null ? 0 : it.jumlah;
    }

    private int jumlahItem() {
        int n = 0;
        for (PembeliItemKeranjang it : keranjang) n += it.jumlah;
        return n;
    }

    private int totalKeranjang() {
        int t = 0;
        for (PembeliItemKeranjang it : keranjang) t += it.jumlah * it.produk.harga;
        return t;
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