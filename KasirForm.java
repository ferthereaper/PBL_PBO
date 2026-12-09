package PBLPBO;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridLayout;
import java.math.BigDecimal;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.text.NumberFormat;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.format.DateTimeFormatter;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

/**
 * Form Kasir (Khusus Tunai): mencatat pesanan yang dibeli langsung di lapak (tidak lewat QR).
 * Sisi kiri menampilkan daftar menu lapak (- / +), sisi kanan menampilkan daftar menu yang
 * sedang dipesan (keranjang), total harga otomatis, nama pembeli (opsional), dan tombol simpan.
 */
public class KasirForm {
    private static final ZoneId WIB = ZoneId.of("Asia/Jakarta");

    private JFrame frame;
    private JTextField txtNamaPembeli;
    private JPanel panelDaftarMenu;
    private JPanel panelKeranjang;
    private JLabel lblTotal;
    private JButton btnReset, btnSimpan;

    private static class BarisMenu {
        int idMenu;
        String nama;
        long harga;
        int stok;
        int jumlah;
        JLabel lblJumlah;
        JButton btnKurang, btnTambah;
    }

    private final List<BarisMenu> daftarMenu = new ArrayList<>();
    private long totalHarga = 0;

    public JFrame frame() {
        return frame;
    }

    public void tampil() {
        frame = new JFrame("Brawijaya Street Food - Kasir (Tunai)  [" + Sesi.namaLapak() + "]");
        frame.setSize(900, 560);
        frame.setMinimumSize(new Dimension(780, 480));
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);

        JPanel root = new JPanel(new BorderLayout(14, 12));
        root.setBorder(BorderFactory.createEmptyBorder(16, 18, 16, 18));
        frame.setContentPane(root);

        // ---------- HEADER ATAS ----------
        JPanel pHeader = new JPanel(new BorderLayout(10, 0));
        JPanel pTeksJudul = new JPanel();
        pTeksJudul.setLayout(new BoxLayout(pTeksJudul, BoxLayout.Y_AXIS));

        JLabel lblJudul = new JLabel("Catat Pesanan (Kasir)");
        lblJudul.setFont(lblJudul.getFont().deriveFont(Font.BOLD, 18f));
        JLabel lblSub = new JLabel("Pilih menu & jumlah — otomatis dicatat sebagai pembayaran tunai lunas.");
        lblSub.setForeground(new Color(90, 90, 90));
        lblSub.setFont(lblSub.getFont().deriveFont(12f));

        pTeksJudul.add(lblJudul);
        pTeksJudul.add(Box.createVerticalStrut(3));
        pTeksJudul.add(lblSub);
        pHeader.add(pTeksJudul, BorderLayout.CENTER);

        JButton btnMuatUlang = new JButton("Muat Ulang");
        JPanel pBtnMuat = new JPanel(new FlowLayout(FlowLayout.RIGHT, 0, 2));
        pBtnMuat.add(btnMuatUlang);
        pHeader.add(pBtnMuat, BorderLayout.EAST);

        root.add(pHeader, BorderLayout.NORTH);

        // ---------- KIRI: PILIH MENU ----------
        JPanel pKiri = new JPanel(new BorderLayout(0, 8));
        JLabel lblPilihMenu = new JLabel("Pilih Menu");
        lblPilihMenu.setFont(lblPilihMenu.getFont().deriveFont(Font.BOLD, 14f));
        pKiri.add(lblPilihMenu, BorderLayout.NORTH);

        panelDaftarMenu = new JPanel();
        panelDaftarMenu.setLayout(new BoxLayout(panelDaftarMenu, BoxLayout.Y_AXIS));
        panelDaftarMenu.setBorder(BorderFactory.createEmptyBorder(6, 6, 6, 6));

        JScrollPane spMenu = new JScrollPane(panelDaftarMenu);
        spMenu.setBorder(BorderFactory.createLineBorder(new Color(215, 215, 215)));
        spMenu.getVerticalScrollBar().setUnitIncrement(16);
        pKiri.add(spMenu, BorderLayout.CENTER);

        root.add(pKiri, BorderLayout.CENTER);

        // ---------- KANAN: PESANAN DI KASIR (KERANJANG) ----------
        JPanel pKanan = new JPanel(new BorderLayout(0, 10));
        pKanan.setPreferredSize(new Dimension(380, 0));
        pKanan.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(210, 210, 210)),
            BorderFactory.createEmptyBorder(12, 14, 14, 14)));
        pKanan.setBackground(Color.WHITE);

        // Judul keranjang + header kolom (MENU | JUMLAH | SUBTOTAL)
        JPanel pKananAtas = new JPanel();
        pKananAtas.setOpaque(false);
        pKananAtas.setLayout(new BoxLayout(pKananAtas, BoxLayout.Y_AXIS));

        JLabel lblKeranjangJudul = new JLabel("Pesanan di Kasir");
        lblKeranjangJudul.setFont(lblKeranjangJudul.getFont().deriveFont(Font.BOLD, 15f));
        lblKeranjangJudul.setAlignmentX(0f);
        pKananAtas.add(lblKeranjangJudul);
        pKananAtas.add(Box.createVerticalStrut(10));

        JPanel pKolomHeader = new JPanel(new BorderLayout(6, 0));
        pKolomHeader.setOpaque(false);
        pKolomHeader.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(225, 225, 225)),
            BorderFactory.createEmptyBorder(0, 0, 6, 0)));
        pKolomHeader.setAlignmentX(0f);

        JLabel hMenu = new JLabel("MENU");
        hMenu.setFont(hMenu.getFont().deriveFont(Font.BOLD, 11f));
        hMenu.setForeground(new Color(110, 110, 110));

        JPanel pKolomKanan = new JPanel(new GridLayout(1, 2, 8, 0));
        pKolomKanan.setOpaque(false);
        pKolomKanan.setPreferredSize(new Dimension(185, 16));
        JLabel hJml = new JLabel("JUMLAH", SwingConstants.CENTER);
        hJml.setFont(hJml.getFont().deriveFont(Font.BOLD, 11f));
        hJml.setForeground(new Color(110, 110, 110));
        JLabel hSub = new JLabel("SUBTOTAL", SwingConstants.RIGHT);
        hSub.setFont(hSub.getFont().deriveFont(Font.BOLD, 11f));
        hSub.setForeground(new Color(110, 110, 110));
        pKolomKanan.add(hJml);
        pKolomKanan.add(hSub);

        pKolomHeader.add(hMenu, BorderLayout.CENTER);
        pKolomHeader.add(pKolomKanan, BorderLayout.EAST);
        pKananAtas.add(pKolomHeader);

        pKanan.add(pKananAtas, BorderLayout.NORTH);

        // Isi daftar menu yang dipesan / di keranjang
        panelKeranjang = new JPanel();
        panelKeranjang.setBackground(Color.WHITE);
        panelKeranjang.setLayout(new BoxLayout(panelKeranjang, BoxLayout.Y_AXIS));

        JScrollPane spKeranjang = new JScrollPane(panelKeranjang);
        spKeranjang.setBorder(BorderFactory.createEmptyBorder());
        spKeranjang.getViewport().setBackground(Color.WHITE);
        spKeranjang.getVerticalScrollBar().setUnitIncrement(16);
        pKanan.add(spKeranjang, BorderLayout.CENTER);

        // Bagian bawah kanan: Total, Nama Pembeli (opsional), Reset & Simpan
        JPanel pKananBawah = new JPanel();
        pKananBawah.setOpaque(false);
        pKananBawah.setLayout(new BoxLayout(pKananBawah, BoxLayout.Y_AXIS));
        pKananBawah.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createMatteBorder(1, 0, 0, 0, new Color(220, 220, 220)),
            BorderFactory.createEmptyBorder(10, 0, 0, 0)));

        JPanel pBarisTotal = new JPanel(new BorderLayout());
        pBarisTotal.setOpaque(false);
        pBarisTotal.setAlignmentX(0f);
        JLabel lTotalKet = new JLabel("Total");
        lTotalKet.setFont(lTotalKet.getFont().deriveFont(Font.BOLD, 14f));
        lblTotal = new JLabel("Rp 0", SwingConstants.RIGHT);
        lblTotal.setFont(lblTotal.getFont().deriveFont(Font.BOLD, 18f));
        pBarisTotal.add(lTotalKet, BorderLayout.WEST);
        pBarisTotal.add(lblTotal, BorderLayout.EAST);
        pKananBawah.add(pBarisTotal);
        pKananBawah.add(Box.createVerticalStrut(10));

        JLabel lNama = new JLabel("Nama Pembeli (opsional)");
        lNama.setFont(lNama.getFont().deriveFont(12f));
        lNama.setAlignmentX(0f);
        pKananBawah.add(lNama);
        pKananBawah.add(Box.createVerticalStrut(4));

        txtNamaPembeli = new JTextField();
        txtNamaPembeli.setMaximumSize(new Dimension(Integer.MAX_VALUE, 30));
        txtNamaPembeli.setPreferredSize(new Dimension(200, 30));
        txtNamaPembeli.setAlignmentX(0f);
        txtNamaPembeli.setToolTipText("Kosongkan jika pembeli langsung tanpa nama");
        pKananBawah.add(txtNamaPembeli);
        pKananBawah.add(Box.createVerticalStrut(12));

        JPanel pTombol = new JPanel(new BorderLayout(8, 0));
        pTombol.setOpaque(false);
        pTombol.setAlignmentX(0f);
        btnReset = new JButton("Reset");
        btnReset.setPreferredSize(new Dimension(80, 36));
        btnSimpan = new JButton("Simpan Pesanan (Tunai)");
        btnSimpan.setFont(btnSimpan.getFont().deriveFont(Font.BOLD, 13f));
        btnSimpan.setPreferredSize(new Dimension(200, 36));
        pTombol.add(btnReset, BorderLayout.WEST);
        pTombol.add(btnSimpan, BorderLayout.CENTER);
        pKananBawah.add(pTombol);

        pKanan.add(pKananBawah, BorderLayout.SOUTH);

        root.add(pKanan, BorderLayout.EAST);

        // Listener
        btnMuatUlang.addActionListener(e -> muatMenu());
        btnReset.addActionListener(e -> resetPilihan());
        btnSimpan.addActionListener(e -> simpanPesanan());

        muatMenu();
        frame.setVisible(true);
    }

    // ---------- muat menu milik lapak aktif ----------

    private void muatMenu() {
        panelDaftarMenu.removeAll();
        daftarMenu.clear();

        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT id_menu, nama_menu, harga, stok "
                 + "FROM menu WHERE id_pedagang = ? ORDER BY nama_menu")) {
            ps.setInt(1, Sesi.idPedagang());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    BarisMenu m = new BarisMenu();
                    m.idMenu = rs.getInt("id_menu");
                    m.nama = rs.getString("nama_menu");
                    m.harga = rs.getBigDecimal("harga").longValue();
                    m.stok = rs.getInt("stok");
                    m.jumlah = 0;
                    daftarMenu.add(m);
                    panelDaftarMenu.add(buatKartuMenu(m));
                    panelDaftarMenu.add(Box.createVerticalStrut(8));
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }

        if (daftarMenu.isEmpty()) {
            JLabel kosong = new JLabel("Belum ada menu pada lapak ini. Tambahkan menu di form Kelola Menu.");
            kosong.setForeground(Color.GRAY);
            kosong.setBorder(BorderFactory.createEmptyBorder(20, 12, 20, 12));
            panelDaftarMenu.add(kosong);
        }

        panelDaftarMenu.revalidate();
        panelDaftarMenu.repaint();
        perbaruiKeranjang();
    }

    private JPanel buatKartuMenu(BarisMenu m) {
        JPanel kartu = new JPanel(new BorderLayout(12, 0));
        kartu.setBackground(Color.WHITE);
        kartu.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(220, 220, 220)),
            BorderFactory.createEmptyBorder(10, 14, 10, 14)));
        kartu.setMaximumSize(new Dimension(Integer.MAX_VALUE, 64));

        // Info kiri: nama menu & harga + stok
        JPanel pInfo = new JPanel();
        pInfo.setOpaque(false);
        pInfo.setLayout(new BoxLayout(pInfo, BoxLayout.Y_AXIS));

        JLabel lNama = new JLabel(m.nama);
        lNama.setFont(lNama.getFont().deriveFont(Font.BOLD, 13.5f));
        String infoStok = m.stok > 0 ? ("Stok " + m.stok) : "Stok habis";
        JLabel lSub = new JLabel("Rp " + rupiah(m.harga) + "  ·  " + infoStok);
        lSub.setFont(lSub.getFont().deriveFont(12f));
        lSub.setForeground(m.stok > 0 ? new Color(100, 100, 100) : new Color(185, 45, 45));

        pInfo.add(lNama);
        pInfo.add(Box.createVerticalStrut(2));
        pInfo.add(lSub);
        kartu.add(pInfo, BorderLayout.CENTER);

        // Kontrol kanan: tombol -, angka jumlah, tombol +
        JPanel pKontrol = new JPanel(new FlowLayout(FlowLayout.RIGHT, 6, 4));
        pKontrol.setOpaque(false);

        m.btnKurang = new JButton("-");
        m.btnKurang.setPreferredSize(new Dimension(42, 30));
        m.btnKurang.setEnabled(false);

        m.lblJumlah = new JLabel("0", SwingConstants.CENTER);
        m.lblJumlah.setFont(m.lblJumlah.getFont().deriveFont(Font.BOLD, 14f));
        m.lblJumlah.setPreferredSize(new Dimension(32, 30));

        m.btnTambah = new JButton("+");
        m.btnTambah.setPreferredSize(new Dimension(42, 30));
        m.btnTambah.setEnabled(m.stok > 0);

        m.btnKurang.addActionListener(e -> ubahJumlah(m, -1));
        m.btnTambah.addActionListener(e -> ubahJumlah(m, 1));

        pKontrol.add(m.btnKurang);
        pKontrol.add(m.lblJumlah);
        pKontrol.add(m.btnTambah);
        kartu.add(pKontrol, BorderLayout.EAST);

        return kartu;
    }

    private void ubahJumlah(BarisMenu m, int delta) {
        int baru = m.jumlah + delta;
        if (baru < 0 || baru > m.stok) return;
        m.jumlah = baru;
        m.lblJumlah.setText(String.valueOf(m.jumlah));
        m.btnKurang.setEnabled(m.jumlah > 0);
        m.btnTambah.setEnabled(m.jumlah < m.stok);
        perbaruiKeranjang();
    }

    /** Memperbarui daftar menu yang dipesan di panel keranjang kanan dan total harga. */
    private void perbaruiKeranjang() {
        panelKeranjang.removeAll();
        long sum = 0;
        int jumlahItem = 0;

        for (BarisMenu m : daftarMenu) {
            if (m.jumlah <= 0) continue;
            jumlahItem++;
            long subtotal = m.harga * m.jumlah;
            sum += subtotal;

            JPanel baris = new JPanel(new BorderLayout(6, 0));
            baris.setBackground(Color.WHITE);
            baris.setBorder(BorderFactory.createCompoundBorder(
                BorderFactory.createMatteBorder(0, 0, 1, 0, new Color(240, 240, 240)),
                BorderFactory.createEmptyBorder(8, 0, 8, 0)));
            baris.setMaximumSize(new Dimension(Integer.MAX_VALUE, 54));

            // Kolom 1: Nama menu & harga satuan
            JPanel pNama = new JPanel();
            pNama.setOpaque(false);
            pNama.setLayout(new BoxLayout(pNama, BoxLayout.Y_AXIS));
            JLabel lMenu = new JLabel(m.nama);
            lMenu.setFont(lMenu.getFont().deriveFont(Font.BOLD, 12.5f));
            JLabel lHarga = new JLabel("Rp " + rupiah(m.harga));
            lHarga.setFont(lHarga.getFont().deriveFont(11f));
            lHarga.setForeground(new Color(110, 110, 110));
            pNama.add(lMenu);
            pNama.add(Box.createVerticalStrut(2));
            pNama.add(lHarga);
            baris.add(pNama, BorderLayout.CENTER);

            // Kolom 2 & 3: Kontrol jumlah (- jml +) & Subtotal
            JPanel pKananItem = new JPanel(new BorderLayout(6, 0));
            pKananItem.setOpaque(false);
            pKananItem.setPreferredSize(new Dimension(185, 36));

            JPanel pJml = new JPanel(new FlowLayout(FlowLayout.CENTER, 3, 4));
            pJml.setOpaque(false);
            JButton bMin = new JButton("-");
            bMin.setMargin(new java.awt.Insets(1, 5, 1, 5));
            bMin.setPreferredSize(new Dimension(28, 24));
            JLabel lQty = new JLabel(String.valueOf(m.jumlah), SwingConstants.CENTER);
            lQty.setFont(lQty.getFont().deriveFont(Font.BOLD, 12.5f));
            lQty.setPreferredSize(new Dimension(22, 24));
            JButton bPlus = new JButton("+");
            bPlus.setMargin(new java.awt.Insets(1, 5, 1, 5));
            bPlus.setPreferredSize(new Dimension(28, 24));
            bPlus.setEnabled(m.jumlah < m.stok);

            bMin.addActionListener(e -> ubahJumlah(m, -1));
            bPlus.addActionListener(e -> ubahJumlah(m, 1));

            pJml.add(bMin);
            pJml.add(lQty);
            pJml.add(bPlus);

            JLabel lSub = new JLabel("Rp " + rupiah(subtotal), SwingConstants.RIGHT);
            lSub.setFont(lSub.getFont().deriveFont(Font.BOLD, 12.5f));

            pKananItem.add(pJml, BorderLayout.WEST);
            pKananItem.add(lSub, BorderLayout.CENTER);
            baris.add(pKananItem, BorderLayout.EAST);

            panelKeranjang.add(baris);
        }

        if (jumlahItem == 0) {
            JLabel kosong = new JLabel("Belum ada menu yang dipilih.");
            kosong.setForeground(new Color(140, 140, 140));
            kosong.setFont(kosong.getFont().deriveFont(12f));
            kosong.setBorder(BorderFactory.createEmptyBorder(18, 2, 18, 2));
            panelKeranjang.add(kosong);
        }

        panelKeranjang.revalidate();
        panelKeranjang.repaint();

        totalHarga = sum;
        lblTotal.setText("Rp " + rupiah(totalHarga));
        btnSimpan.setEnabled(totalHarga > 0);
        btnReset.setEnabled(totalHarga > 0);
    }

    private void resetPilihan() {
        txtNamaPembeli.setText("");
        for (BarisMenu m : daftarMenu) {
            m.jumlah = 0;
            m.lblJumlah.setText("0");
            m.btnKurang.setEnabled(false);
            m.btnTambah.setEnabled(m.stok > 0);
        }
        perbaruiKeranjang();
    }

    // ---------- simpan pesanan tunai ----------

    private void simpanPesanan() {
        List<BarisMenu> dipilih = new ArrayList<>();
        for (BarisMenu m : daftarMenu) {
            if (m.jumlah > 0) dipilih.add(m);
        }
        if (dipilih.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Pilih minimal 1 menu terlebih dahulu.");
            return;
        }

        String pemesan = formatPemesan(txtNamaPembeli.getText());

        try (Connection c = Db.conn()) {
            c.setAutoCommit(false);
            try {
                // 1. Validasi & kurangi stok menu secara atomik
                try (PreparedStatement psStok = c.prepareStatement(
                        "UPDATE menu SET stok = stok - ? "
                        + "WHERE id_menu = ? AND id_pedagang = ? AND stok >= ?")) {
                    for (BarisMenu m : dipilih) {
                        psStok.setInt(1, m.jumlah);
                        psStok.setInt(2, m.idMenu);
                        psStok.setInt(3, Sesi.idPedagang());
                        psStok.setInt(4, m.jumlah);
                        if (psStok.executeUpdate() == 0) {
                            c.rollback();
                            JOptionPane.showMessageDialog(frame,
                                "Stok menu \"" + m.nama + "\" tidak mencukupi. Daftar menu dimuat ulang.",
                                "Stok Tidak Cukup", JOptionPane.WARNING_MESSAGE);
                            muatMenu();
                            return;
                        }
                    }
                }

                // 2. Buat kode pesanan unik kasir: KSR-YYYYMMDD-NNN (WIB)
                String kodePesanan = buatKodeKasir(c);

                // 3. Simpan ke tabel pesanan (langsung selesai)
                int idPesanan;
                try (PreparedStatement psOrder = c.prepareStatement(
                        "INSERT INTO pesanan "
                        + "(kode_pesanan, nama_pemesan, id_pedagang, tgl_pesanan, total_harga, status_pesanan, tgl_selesai) "
                        + "VALUES (?, ?, ?, now(), ?, 'selesai'::status_pesanan, now()) "
                        + "RETURNING id_pesanan")) {
                    psOrder.setString(1, kodePesanan);
                    psOrder.setString(2, pemesan);
                    psOrder.setInt(3, Sesi.idPedagang());
                    psOrder.setBigDecimal(4, BigDecimal.valueOf(totalHarga));
                    try (ResultSet rs = psOrder.executeQuery()) {
                        rs.next();
                        idPesanan = rs.getInt(1);
                    }
                }

                // 4. Simpan item pesanan
                try (PreparedStatement psItem = c.prepareStatement(
                        "INSERT INTO item_pesanan "
                        + "(id_pesanan, id_menu, id_pedagang, nama_menu, jumlah, harga_satuan, subtotal_item, catatan) "
                        + "VALUES (?, ?, ?, ?, ?, ?, ?, ?)")) {
                    for (BarisMenu m : dipilih) {
                        psItem.setInt(1, idPesanan);
                        psItem.setInt(2, m.idMenu);
                        psItem.setInt(3, Sesi.idPedagang());
                        psItem.setString(4, m.nama);
                        psItem.setInt(5, m.jumlah);
                        psItem.setBigDecimal(6, BigDecimal.valueOf(m.harga));
                        psItem.setBigDecimal(7, BigDecimal.valueOf(m.harga * m.jumlah));
                        psItem.setNull(8, Types.VARCHAR);
                        psItem.addBatch();
                    }
                    psItem.executeBatch();
                }

                // 5. Simpan pembayaran khusus tunai & lunas
                try (PreparedStatement psBayar = c.prepareStatement(
                        "INSERT INTO pembayaran "
                        + "(id_pesanan, metode_pembayaran, jumlah_bayar, status_pembayaran, tgl_pembayaran) "
                        + "VALUES (?, 'tunai'::metode_pembayaran, ?, 'lunas'::status_pembayaran, now())")) {
                    psBayar.setInt(1, idPesanan);
                    psBayar.setBigDecimal(2, BigDecimal.valueOf(totalHarga));
                    psBayar.executeUpdate();
                }

                c.commit();

                JOptionPane.showMessageDialog(frame,
                    "Pesanan berhasil disimpan!\n\n"
                    + "Kode Pesanan : " + kodePesanan + "\n"
                    + "Pemesan      : " + pemesan + "\n"
                    + "Total        : Rp " + rupiah(totalHarga) + "\n"
                    + "Pembayaran   : Tunai (Lunas)",
                    "Transaksi Berhasil", JOptionPane.INFORMATION_MESSAGE);

                txtNamaPembeli.setText("");
                muatMenu();
            } catch (SQLException ex) {
                try { c.rollback(); } catch (SQLException ignored) { }
                throw ex;
            } finally {
                try { c.setAutoCommit(true); } catch (SQLException ignored) { }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
    }

    private String buatKodeKasir(Connection c) throws SQLException {
        String tgl = LocalDate.now(WIB).format(DateTimeFormatter.BASIC_ISO_DATE);
        String prefix = "KSR-" + tgl + "-";
        int urutan = 1;
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT COALESCE(MAX(CAST(SUBSTRING(kode_pesanan FROM '[0-9]+$') AS INTEGER)), 0) + 1 "
                + "FROM pesanan WHERE kode_pesanan LIKE ?")) {
            ps.setString(1, prefix + "%");
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) urutan = rs.getInt(1);
            }
        }
        return String.format("%s%03d", prefix, urutan);
    }

    private static String formatPemesan(String namaRaw) {
        String nama = namaRaw == null ? "" : namaRaw.trim();
        String hasil = nama.isEmpty() ? "Pelanggan Langsung" : nama;
        return hasil.length() > 100 ? hasil.substring(0, 100) : hasil;
    }

    private static String rupiah(long n) {
        return NumberFormat.getIntegerInstance(Locale.of("id", "ID")).format(n);
    }

    private void tampilError(SQLException ex) {
        JOptionPane.showMessageDialog(frame,
            "Error database: " + ex.getMessage() + "\n\nDatabase : " + Db.url(),
            "Error", JOptionPane.ERROR_MESSAGE);
    }
}