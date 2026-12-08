package PBLPBO;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
import java.text.SimpleDateFormat;
import java.util.ArrayList;
import java.util.List;
import java.util.Locale;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.border.TitledBorder;
import javax.swing.table.DefaultTableModel;

/**
 * Form Daftar Pesanan: hanya pesanan yang MASIH BERJALAN (menunggu, diproses, siap).
 * Pesanan yang sudah selesai atau dibatalkan pindah ke form Riwayat (RiwayatForm).
 * Hanya menampilkan pesanan milik lapak yang aktif (lihat Sesi), jadi tidak ada pilihan/kolom lapak.
 */
public class PesananForm {
    /** Urutan status sesuai enum status_pesanan di database (diisi di muatDaftarStatus). */
    private final List<String> urutanStatus = new ArrayList<>();

    private JFrame frame;
    private JComboBox<String> cmbStatus, cmbStatusBaru;
    private JButton btnMuat, btnUbah, btnBatalkan, btnLunas;
    private DefaultTableModel modelPesanan, modelItem;
    private JTable tabelPesanan;
    private JLabel lblDetail, lblTotal, lblStatusSekarang, lblMetode, lblStatusBayar, lblDibayar;
    private boolean memuat = false;

    /** Data per baris tabel pesanan (urutannya sama dengan baris). */
    private static class Baris {
        int id;
        String kode, pemesan, status;
        long total;
    }
    private final List<Baris> daftar = new ArrayList<>();
    private Baris terpilih = null;
    private String metodeBayar = null, statusBayar = null;

    public JFrame frame() {
        return frame;
    }

    public void tampil() {
        frame = new JFrame("Brawijaya Street Food - Daftar Pesanan  [" + Sesi.namaLapak() + "]");
        frame.setSize(900, 600);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setLayout(null);

        tambahLabel("Status", 30, 15, 60);
        cmbStatus = new JComboBox<>(new String[]{"Semua"});
        cmbStatus.setBounds(90, 15, 200, 25);
        frame.add(cmbStatus);
        btnMuat = new JButton("Muat Ulang");
        btnMuat.setBounds(310, 15, 120, 25);
        frame.add(btnMuat);

        tambahLabel("Daftar Pesanan", 30, 50, 200);
        modelPesanan = new DefaultTableModel(
            new String[]{"Kode Pesanan", "Pemesan", "Tanggal", "Total (Rp)", "Status", "Pembayaran"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        tabelPesanan = new JTable(modelPesanan);
        tabelPesanan.setSelectionMode(javax.swing.ListSelectionModel.SINGLE_SELECTION);
        tabelPesanan.getColumnModel().getColumn(0).setPreferredWidth(140);
        tabelPesanan.getColumnModel().getColumn(4).setPreferredWidth(140);
        JScrollPane sp1 = new JScrollPane(tabelPesanan);
        sp1.setBounds(30, 75, 820, 150);
        frame.add(sp1);

        lblDetail = tambahLabel("Detail Pesanan", 30, 240, 560);
        modelItem = new DefaultTableModel(
            new String[]{"Menu", "Jumlah", "Harga Satuan", "Subtotal", "Catatan"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JScrollPane sp2 = new JScrollPane(new JTable(modelItem));
        sp2.setBounds(30, 265, 560, 120);
        frame.add(sp2);
        lblTotal = tambahLabel("", 30, 392, 400);
        lblTotal.setFont(lblTotal.getFont().deriveFont(14f));

        // panel ubah status
        JPanel pStatus = new JPanel(null);
        pStatus.setBorder(new TitledBorder("Ubah Status Pesanan"));
        pStatus.setBounds(610, 240, 240, 150);
        frame.add(pStatus);
        lblStatusSekarang = new JLabel("Status sekarang: -");
        lblStatusSekarang.setBounds(15, 25, 210, 22);
        pStatus.add(lblStatusSekarang);
        cmbStatusBaru = new JComboBox<>();
        cmbStatusBaru.setBounds(15, 55, 210, 25);
        pStatus.add(cmbStatusBaru);
        btnUbah = new JButton("Ubah Status");
        btnUbah.setBounds(15, 90, 105, 28);
        pStatus.add(btnUbah);
        btnBatalkan = new JButton("Batalkan");
        btnBatalkan.setBounds(125, 90, 100, 28);
        pStatus.add(btnBatalkan);

        // panel pembayaran
        JPanel pBayar = new JPanel(null);
        pBayar.setBorder(new TitledBorder("Pembayaran"));
        pBayar.setBounds(610, 400, 240, 135);
        frame.add(pBayar);
        lblMetode = new JLabel("Metode : -");
        lblMetode.setBounds(15, 22, 210, 22);
        pBayar.add(lblMetode);
        lblStatusBayar = new JLabel("Status : -");
        lblStatusBayar.setBounds(15, 44, 210, 22);
        pBayar.add(lblStatusBayar);
        lblDibayar = new JLabel("Dibayar : -");
        lblDibayar.setBounds(15, 66, 210, 22);
        pBayar.add(lblDibayar);
        btnLunas = new JButton("Tandai Lunas (Tunai)");
        btnLunas.setBounds(15, 95, 210, 28);
        pBayar.add(btnLunas);

        // aksi
        btnMuat.addActionListener(e -> muatPesanan());
        cmbStatus.addActionListener(e -> {
            if (!memuat) muatPesanan();
        });
        tabelPesanan.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting() && !memuat) pilihBaris();
        });
        btnUbah.addActionListener(e -> ubahStatus((String) cmbStatusBaru.getSelectedItem()));
        btnBatalkan.addActionListener(e -> {
            if (terpilih == null) return;
            int ok = JOptionPane.showConfirmDialog(frame,
                "Batalkan pesanan " + terpilih.kode + "?", "Konfirmasi", JOptionPane.YES_NO_OPTION);
            if (ok == JOptionPane.YES_OPTION) ubahStatus("dibatalkan");
        });
        btnLunas.addActionListener(e -> tandaiLunas());

        kosongkanDetail();
        muatDaftarStatus();
        muatPesanan();
        frame.setVisible(true);
    }

    // ---------- pemuatan data ----------

    private void muatDaftarStatus() {
        memuat = true;
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT e::text FROM unnest(enum_range(NULL::status_pesanan)) AS e "
                 + "WHERE e::text IN ('menunggu', 'diproses', 'siap')");
             ResultSet rs = ps.executeQuery()) {
            cmbStatus.removeAllItems();
            cmbStatus.addItem("Semua");
            urutanStatus.clear();
            while (rs.next()) {
                cmbStatus.addItem(rs.getString(1));
                urutanStatus.add(rs.getString(1));
            }
        } catch (SQLException ex) {
            tampilError(ex);
        } finally {
            memuat = false;
        }
    }

    private void muatPesanan() {
        Integer idTerpilih = terpilih == null ? null : terpilih.id;
        String filter = (String) cmbStatus.getSelectedItem();
        if (filter == null) filter = "Semua";
        SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm");

        memuat = true;
        modelPesanan.setRowCount(0);
        daftar.clear();
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT o.id_pesanan, o.kode_pesanan, "
                 + "       COALESCE(o.nama_pemesan, u.nama_pengguna, '-') AS pemesan, "
                 + "       o.tgl_pesanan, o.total_harga, o.status_pesanan::text AS status, "
                 + "       COALESCE(b.status_pembayaran::text, '-') AS bayar "
                 + "FROM pesanan o "
                 + "LEFT JOIN pengguna u ON u.id_pengguna = o.id_pengguna "
                 + "LEFT JOIN pembayaran b ON b.id_pesanan = o.id_pesanan "
                 + "WHERE o.id_pedagang = ? AND o.status_pesanan::text IN ('menunggu', 'diproses', 'siap') "
                 + "  AND (?::text = 'Semua' OR o.status_pesanan::text = ?) "
                 + "ORDER BY o.tgl_pesanan DESC, o.id_pesanan DESC")) {
            ps.setInt(1, Sesi.idPedagang());
            ps.setString(2, filter);
            ps.setString(3, filter);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    Baris b = new Baris();
                    b.id = rs.getInt("id_pesanan");
                    b.kode = rs.getString("kode_pesanan");
                    b.pemesan = rs.getString("pemesan");
                    b.status = rs.getString("status");
                    b.total = rs.getBigDecimal("total_harga").longValue();
                    daftar.add(b);
                    modelPesanan.addRow(new Object[]{b.kode, b.pemesan,
                        fmt.format(rs.getTimestamp("tgl_pesanan")), b.total, b.status,
                        rs.getString("bayar")});
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        } finally {
            memuat = false;
        }

        // pertahankan pilihan jika pesanannya masih ada
        terpilih = null;
        if (idTerpilih != null) {
            for (int i = 0; i < daftar.size(); i++) {
                if (daftar.get(i).id == idTerpilih) {
                    memuat = true;
                    tabelPesanan.setRowSelectionInterval(i, i);
                    memuat = false;
                    break;
                }
            }
        }
        pilihBaris();
    }

    private void pilihBaris() {
        int row = tabelPesanan.getSelectedRow();
        if (row < 0 || row >= daftar.size()) {
            terpilih = null;
            kosongkanDetail();
            return;
        }
        terpilih = daftar.get(row);
        lblDetail.setText("Detail Pesanan " + terpilih.kode + "  (" + terpilih.pemesan + ")");
        lblTotal.setText("Total: Rp " + rupiah(terpilih.total));
        muatItem();
        muatPembayaran();
        aturTombolStatus();
    }

    private void muatItem() {
        modelItem.setRowCount(0);
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT i.nama_menu, i.jumlah, i.harga_satuan, i.subtotal_item, COALESCE(i.catatan, '-') "
                 + "FROM item_pesanan i JOIN pesanan o ON o.id_pesanan = i.id_pesanan "
                 + "WHERE i.id_pesanan = ? AND o.id_pedagang = ? ORDER BY i.id_item_pesanan")) {
            ps.setInt(1, terpilih.id);
            ps.setInt(2, Sesi.idPedagang());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    modelItem.addRow(new Object[]{rs.getString(1), rs.getInt(2),
                        rs.getBigDecimal(3).longValue(), rs.getBigDecimal(4).longValue(), rs.getString(5)});
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
    }

    private void muatPembayaran() {
        metodeBayar = null;
        statusBayar = null;
        lblMetode.setText("Metode : -");
        lblStatusBayar.setText("Status : Belum ada pembayaran");
        lblDibayar.setText("Dibayar : -");
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT b.metode_pembayaran::text, b.status_pembayaran::text, b.jumlah_bayar "
                 + "FROM pembayaran b JOIN pesanan o ON o.id_pesanan = b.id_pesanan "
                 + "WHERE b.id_pesanan = ? AND o.id_pedagang = ?")) {
            ps.setInt(1, terpilih.id);
            ps.setInt(2, Sesi.idPedagang());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    metodeBayar = rs.getString(1);
                    statusBayar = rs.getString(2);
                    lblMetode.setText("Metode : " + namaMetode(metodeBayar));
                    lblStatusBayar.setText("Status : " + statusBayar);
                    lblDibayar.setText("Dibayar : Rp " + rupiah(rs.getBigDecimal(3).longValue()));
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
        btnLunas.setEnabled(terpilih != null && "tunai".equals(metodeBayar)
            && "pending".equals(statusBayar) && !"dibatalkan".equals(terpilih.status));
    }

    private void aturTombolStatus() {
        cmbStatusBaru.removeAllItems();
        lblStatusSekarang.setText("Status sekarang: " + terpilih.status);
        List<String> berikut = berikutnya(terpilih.status);
        for (String s : berikut) cmbStatusBaru.addItem(s);
        btnUbah.setEnabled(!berikut.isEmpty());
        cmbStatusBaru.setEnabled(!berikut.isEmpty());
        btnBatalkan.setEnabled(!"selesai".equals(terpilih.status) && !"dibatalkan".equals(terpilih.status));
    }

    /**
     * Status berikutnya = status sesudahnya pada urutan enum di database (tanpa 'dibatalkan').
     * Jadi otomatis cocok dengan skema: menunggu > diproses > selesai, atau jika enum punya 'siap',
     * menunggu > diproses > siap > selesai.
     */
    private List<String> berikutnya(String status) {
        if ("selesai".equals(status) || "dibatalkan".equals(status)) return List.of();
        List<String> alur = new ArrayList<>(urutanStatus);
        if (alur.isEmpty()) alur = new ArrayList<>(List.of("menunggu", "diproses", "selesai"));
        alur.remove("dibatalkan");
        int i = alur.indexOf(status);
        return (i < 0 || i + 1 >= alur.size()) ? List.of() : List.of(alur.get(i + 1));
    }

    private void kosongkanDetail() {
        modelItem.setRowCount(0);
        lblDetail.setText("Detail Pesanan");
        lblTotal.setText("");
        lblStatusSekarang.setText("Status sekarang: -");
        cmbStatusBaru.removeAllItems();
        cmbStatusBaru.setEnabled(false);
        btnUbah.setEnabled(false);
        btnBatalkan.setEnabled(false);
        lblMetode.setText("Metode : -");
        lblStatusBayar.setText("Status : -");
        lblDibayar.setText("Dibayar : -");
        btnLunas.setEnabled(false);
    }

    // ---------- aksi ----------

    /** Mengubah status pesanan; gagal jika status di database sudah berubah sejak dimuat. */
    private void ubahStatus(String baru) {
        if (terpilih == null || baru == null) return;
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "UPDATE pesanan SET status_pesanan = ?::status_pesanan, "
                 + "       tgl_selesai = CASE WHEN ?::text = 'selesai' THEN now() ELSE tgl_selesai END "
                 + "WHERE id_pesanan = ? AND id_pedagang = ? AND status_pesanan::text = ?")) {
            ps.setString(1, baru);
            ps.setString(2, baru);
            ps.setInt(3, terpilih.id);
            ps.setInt(4, Sesi.idPedagang());
            ps.setString(5, terpilih.status);
            if (ps.executeUpdate() == 0) {
                JOptionPane.showMessageDialog(frame,
                    "Status pesanan sudah berubah di tempat lain. Data dimuat ulang.");
            } else if (baru.equals("selesai") || baru.equals("dibatalkan")) {
                JOptionPane.showMessageDialog(frame,
                    "Pesanan " + terpilih.kode + " " + baru + " dan dipindahkan ke Riwayat.");
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
        muatPesanan();
    }

    private void tandaiLunas() {
        if (terpilih == null) return;
        int ok = JOptionPane.showConfirmDialog(frame,
            "Tandai pembayaran tunai pesanan " + terpilih.kode + " sebagai lunas?",
            "Konfirmasi", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "UPDATE pembayaran b SET status_pembayaran = 'lunas', tgl_pembayaran = now() "
                 + "FROM pesanan o "
                 + "WHERE o.id_pesanan = b.id_pesanan AND o.id_pesanan = ? AND o.id_pedagang = ? "
                 + "  AND b.metode_pembayaran::text = 'tunai' AND b.status_pembayaran::text = 'pending'")) {
            ps.setInt(1, terpilih.id);
            ps.setInt(2, Sesi.idPedagang());
            if (ps.executeUpdate() == 0) {
                JOptionPane.showMessageDialog(frame,
                    "Pembayaran tidak bisa diubah (sudah lunas atau bukan tunai). Data dimuat ulang.");
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
        muatPesanan();
    }

    // ---------- bantu ----------

    private JLabel tambahLabel(String teks, int x, int y, int lebar) {
        JLabel l = new JLabel(teks);
        l.setBounds(x, y, lebar, 25);
        frame.add(l);
        return l;
    }

    private static String rupiah(long n) {
        return NumberFormat.getIntegerInstance(new Locale("id", "ID")).format(n);
    }

    private static String namaMetode(String m) {
        switch (m) {
            case "qris": return "QRIS";
            case "tunai": return "Tunai";
            case "transfer": return "Transfer";
            case "e-wallet": return "E-wallet";
            default: return m;
        }
    }

    private void tampilError(SQLException ex) {
        JOptionPane.showMessageDialog(frame,
            "Error database: " + ex.getMessage() + "\n\nDatabase : " + Db.url(),
            "Error", JOptionPane.ERROR_MESSAGE);
    }
}
