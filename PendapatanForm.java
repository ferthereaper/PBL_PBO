package id.ac.polinema;

import java.awt.Color;
import java.awt.Font;
import java.awt.GridLayout;
import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.text.NumberFormat;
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
import javax.swing.SwingConstants;
import javax.swing.table.DefaultTableModel;

/**
 * Form Pendapatan: ringkasan pemasukan harian, mingguan, bulanan, dan tahunan
 * beserta tabel rekap per periode (Harian, Bulanan, Tahunan).
 * Dihitung dari pesanan berstatus 'selesai' milik lapak aktif (zona waktu WIB).
 */
public class PendapatanForm {
    private JFrame frame;
    private JLabel lblHari, lblJmlHari;
    private JLabel lblMinggu, lblJmlMinggu;
    private JLabel lblBulan, lblJmlBulan;
    private JLabel lblTahun, lblJmlTahun;
    private JComboBox<String> cmbPeriode;
    private JLabel lblTotalRekap;
    private DefaultTableModel modelRekap;

    public JFrame frame() {
        return frame;
    }

    public void tampil() {
        frame = new JFrame("Brawijaya Street Food - Pendapatan  [" + Sesi.namaLapak() + "]");
        frame.setSize(860, 560);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setLayout(null);

        JLabel lblJudul = new JLabel("Ringkasan Pendapatan - " + Sesi.namaLapak());
        lblJudul.setFont(lblJudul.getFont().deriveFont(Font.BOLD, 16f));
        lblJudul.setBounds(25, 15, 620, 28);
        frame.add(lblJudul);

        JButton btnMuat = new JButton("Muat Ulang");
        btnMuat.setBounds(705, 15, 125, 28);
        frame.add(btnMuat);

        // 4 kartu ringkasan (Hari Ini, Minggu Ini, Bulan Ini, Tahun Ini) - sesuai pendapatan.php
        JPanel pKartu = new JPanel(new GridLayout(1, 4, 12, 0));
        pKartu.setBounds(25, 55, 805, 100);
        frame.add(pKartu);

        lblHari = buatLabelNilai();
        lblJmlHari = buatLabelSub();
        pKartu.add(buatKartu("Hari Ini", lblHari, lblJmlHari));

        lblMinggu = buatLabelNilai();
        lblJmlMinggu = buatLabelSub();
        pKartu.add(buatKartu("Minggu Ini", lblMinggu, lblJmlMinggu));

        lblBulan = buatLabelNilai();
        lblJmlBulan = buatLabelSub();
        pKartu.add(buatKartu("Bulan Ini", lblBulan, lblJmlBulan));

        lblTahun = buatLabelNilai();
        lblJmlTahun = buatLabelSub();
        pKartu.add(buatKartu("Tahun Ini", lblTahun, lblJmlTahun));

        // Filter rekap harian / bulanan / tahunan
        JLabel lPeriode = new JLabel("Rekap Periode");
        lPeriode.setBounds(25, 172, 100, 25);
        frame.add(lPeriode);

        cmbPeriode = new JComboBox<>(new String[]{"Harian", "Bulanan", "Tahunan"});
        cmbPeriode.setBounds(125, 172, 160, 25);
        frame.add(cmbPeriode);

        lblTotalRekap = new JLabel("", SwingConstants.RIGHT);
        lblTotalRekap.setBounds(300, 172, 530, 25);
        frame.add(lblTotalRekap);

        modelRekap = new DefaultTableModel(
            new String[]{"Periode", "Jumlah Pesanan Selesai", "Total Pendapatan (Rp)"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        JTable tabel = new JTable(modelRekap);
        tabel.setRowHeight(24);
        JScrollPane sp = new JScrollPane(tabel);
        sp.setBounds(25, 208, 805, 270);
        frame.add(sp);

        JLabel lblNotice = new JLabel("Dihitung dari pesanan berstatus Selesai (zona waktu WIB).");
        lblNotice.setForeground(new Color(90, 90, 90));
        lblNotice.setBounds(25, 486, 805, 24);
        frame.add(lblNotice);

        btnMuat.addActionListener(e -> muatSemua());
        cmbPeriode.addActionListener(e -> muatRekap());

        frame.setVisible(true);
        muatSemua();
    }

    private JLabel buatLabelNilai() {
        JLabel l = new JLabel("Rp 0");
        l.setFont(l.getFont().deriveFont(Font.BOLD, 16f));
        return l;
    }

    private JLabel buatLabelSub() {
        JLabel l = new JLabel("0 pesanan selesai");
        l.setForeground(new Color(90, 90, 90));
        l.setFont(l.getFont().deriveFont(11f));
        return l;
    }

    private JPanel buatKartu(String judul, JLabel nilai, JLabel sub) {
        JPanel p = new JPanel(new GridLayout(3, 1, 2, 2));
        p.setBackground(Color.WHITE);
        p.setBorder(BorderFactory.createCompoundBorder(
            BorderFactory.createLineBorder(new Color(200, 200, 200)),
            BorderFactory.createEmptyBorder(10, 12, 10, 12)));
        JLabel lJudul = new JLabel(judul);
        lJudul.setForeground(new Color(80, 80, 80));
        p.add(lJudul);
        p.add(nilai);
        p.add(sub);
        return p;
    }

    private void muatSemua() {
        muatRingkasan();
        muatRekap();
    }

    /**
     * Memuat ringkasan Hari Ini, Minggu Ini, Bulan Ini, Tahun Ini (zona waktu Asia/Jakarta).
     * Dihitung langsung dari tabel pesanan berstatus 'selesai' agar selalu real-time.
     */
    private void muatRingkasan() {
        String sql =
            "SELECT "
            + "  COALESCE(SUM(total_harga) FILTER (WHERE (COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta')::date "
            + "      = (NOW() AT TIME ZONE 'Asia/Jakarta')::date), 0) AS hari, "
            + "  COUNT(*) FILTER (WHERE (COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta')::date "
            + "      = (NOW() AT TIME ZONE 'Asia/Jakarta')::date) AS jml_hari, "
            + "  COALESCE(SUM(total_harga) FILTER (WHERE date_trunc('week', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') "
            + "      = date_trunc('week', NOW() AT TIME ZONE 'Asia/Jakarta')), 0) AS minggu, "
            + "  COUNT(*) FILTER (WHERE date_trunc('week', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') "
            + "      = date_trunc('week', NOW() AT TIME ZONE 'Asia/Jakarta')) AS jml_minggu, "
            + "  COALESCE(SUM(total_harga) FILTER (WHERE date_trunc('month', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') "
            + "      = date_trunc('month', NOW() AT TIME ZONE 'Asia/Jakarta')), 0) AS bulan, "
            + "  COUNT(*) FILTER (WHERE date_trunc('month', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') "
            + "      = date_trunc('month', NOW() AT TIME ZONE 'Asia/Jakarta')) AS jml_bulan, "
            + "  COALESCE(SUM(total_harga) FILTER (WHERE date_trunc('year', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') "
            + "      = date_trunc('year', NOW() AT TIME ZONE 'Asia/Jakarta')), 0) AS tahun, "
            + "  COUNT(*) FILTER (WHERE date_trunc('year', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') "
            + "      = date_trunc('year', NOW() AT TIME ZONE 'Asia/Jakarta')) AS jml_tahun "
            + "FROM pesanan "
            + "WHERE id_pedagang = ? AND status_pesanan = 'selesai'";

        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Sesi.idPedagang());
            try (ResultSet rs = ps.executeQuery()) {
                if (rs.next()) {
                    lblHari.setText("Rp " + rupiah(rs.getBigDecimal("hari").longValue()));
                    lblJmlHari.setText(rs.getInt("jml_hari") + " pesanan selesai");

                    lblMinggu.setText("Rp " + rupiah(rs.getBigDecimal("minggu").longValue()));
                    lblJmlMinggu.setText(rs.getInt("jml_minggu") + " pesanan selesai");

                    lblBulan.setText("Rp " + rupiah(rs.getBigDecimal("bulan").longValue()));
                    lblJmlBulan.setText(rs.getInt("jml_bulan") + " pesanan selesai");

                    lblTahun.setText("Rp " + rupiah(rs.getBigDecimal("tahun").longValue()));
                    lblJmlTahun.setText(rs.getInt("jml_tahun") + " pesanan selesai");
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
    }

    private void muatRekap() {
        String periode = (String) cmbPeriode.getSelectedItem();
        if (periode == null) periode = "Harian";

        String sql;
        switch (periode) {
            case "Bulanan":
                sql = "SELECT to_char(bln, 'MM/YYYY') AS label, COUNT(*) AS jumlah, COALESCE(SUM(total_harga), 0) AS omzet "
                    + "FROM (SELECT date_trunc('month', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') AS bln, total_harga "
                    + "      FROM pesanan WHERE id_pedagang = ? AND status_pesanan = 'selesai') s "
                    + "GROUP BY bln ORDER BY bln DESC";
                break;
            case "Tahunan":
                sql = "SELECT to_char(thn, 'YYYY') AS label, COUNT(*) AS jumlah, COALESCE(SUM(total_harga), 0) AS omzet "
                    + "FROM (SELECT date_trunc('year', COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta') AS thn, total_harga "
                    + "      FROM pesanan WHERE id_pedagang = ? AND status_pesanan = 'selesai') s "
                    + "GROUP BY thn ORDER BY thn DESC";
                break;
            default: // Harian
                sql = "SELECT to_char(tgl, 'DD/MM/YYYY') AS label, COUNT(*) AS jumlah, COALESCE(SUM(total_harga), 0) AS omzet "
                    + "FROM (SELECT (COALESCE(tgl_selesai, tgl_pesanan) AT TIME ZONE 'Asia/Jakarta')::date AS tgl, total_harga "
                    + "      FROM pesanan WHERE id_pedagang = ? AND status_pesanan = 'selesai') s "
                    + "GROUP BY tgl ORDER BY tgl DESC";
                break;
        }

        modelRekap.setRowCount(0);
        int totalPesanan = 0;
        long totalOmzet = 0;
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(sql)) {
            ps.setInt(1, Sesi.idPedagang());
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) {
                    int jml = rs.getInt("jumlah");
                    long omzet = rs.getBigDecimal("omzet").longValue();
                    totalPesanan += jml;
                    totalOmzet += omzet;
                    modelRekap.addRow(new Object[]{rs.getString("label"), jml, rupiah(omzet)});
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }

        lblTotalRekap.setText("Total (" + periode + "): " + totalPesanan + " pesanan  |  Rp " + rupiah(totalOmzet));
    }

    private static String rupiah(long n) {
        return NumberFormat.getIntegerInstance(new Locale("id", "ID")).format(n);
    }

    private void tampilError(SQLException ex) {
        JOptionPane.showMessageDialog(frame,
            "Error database: " + ex.getMessage() + "\n\nDatabase : " + Db.url(),
            "Error", JOptionPane.ERROR_MESSAGE);
    }
}
