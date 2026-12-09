package PBLPBO;

import java.awt.BorderLayout;
import java.awt.Component;
import java.awt.GridLayout;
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
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTable;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableCellRenderer;

/**
 * Form Riwayat Transaksi (hanya baca): pesanan lapak yang sudah selesai atau dibatalkan.
 * Pesanan yang masih berjalan ada di PesananForm. Lapak diambil dari Sesi.
 */
public class RiwayatForm {
    private JFrame frame;
    private JComboBox<String> cmbStatus;
    private DefaultTableModel model;
    private JTable tabel;
    private JLabel lblRingkas;

    private static class Baris {
        int id;
        String kode, pemesan, status;
        long total;
    }
    private final List<Baris> daftar = new ArrayList<>();

    public JFrame frame() {
        return frame;
    }

    public void tampil() {
        frame = new JFrame("Brawijaya Street Food - Riwayat Transaksi  [" + Sesi.namaLapak() + "]");
        frame.setSize(860, 520);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setLayout(null);

        JLabel l = new JLabel("Status");
        l.setBounds(30, 15, 60, 25);
        frame.add(l);
        cmbStatus = new JComboBox<>(new String[]{"Semua", "selesai", "dibatalkan"});
        cmbStatus.setBounds(90, 15, 200, 25);
        frame.add(cmbStatus);
        JButton btnMuat = new JButton("Muat Ulang");
        btnMuat.setBounds(310, 15, 120, 25);
        frame.add(btnMuat);

        model = new DefaultTableModel(
            new String[]{"No. Pesanan", "Tanggal", "Pemesan", "Total (Rp)", "Status", "Aksi"}, 0) {
            @Override
            public boolean isCellEditable(int r, int c) { return false; }
        };
        tabel = new JTable(model);
        tabel.setRowHeight(26);
        tabel.getColumnModel().getColumn(0).setPreferredWidth(150);
        tabel.getColumnModel().getColumn(1).setPreferredWidth(120);
        tabel.getColumnModel().getColumn(5).setPreferredWidth(70);
        tabel.getColumnModel().getColumn(5).setCellRenderer(new TableCellRenderer() {
            @Override
            public Component getTableCellRendererComponent(JTable t, Object v, boolean sel,
                    boolean focus, int r, int c) {
                return new JButton("Detail");
            }
        });
        // klik kolom Aksi (atau klik ganda baris) membuka detail
        tabel.addMouseListener(new java.awt.event.MouseAdapter() {
            @Override
            public void mouseClicked(java.awt.event.MouseEvent e) {
                int r = tabel.rowAtPoint(e.getPoint());
                int c = tabel.columnAtPoint(e.getPoint());
                if (r < 0) return;
                if (c == 5 || e.getClickCount() == 2) bukaDetail(r);
            }
        });
        JScrollPane sp = new JScrollPane(tabel);
        sp.setBounds(30, 55, 790, 360);
        frame.add(sp);

        lblRingkas = new JLabel("");
        lblRingkas.setBounds(30, 425, 790, 25);
        frame.add(lblRingkas);
        JLabel info = new JLabel("Pesanan yang masih berjalan ada di form Daftar Pesanan.");
        info.setBounds(30, 450, 790, 25);
        frame.add(info);

        btnMuat.addActionListener(e -> muat());
        cmbStatus.addActionListener(e -> muat());
        frame.setVisible(true);
        muat();
    }

    private void muat() {
        String filter = (String) cmbStatus.getSelectedItem();
        SimpleDateFormat fmt = new SimpleDateFormat("dd/MM/yyyy HH:mm");
        model.setRowCount(0);
        daftar.clear();
        long omzet = 0;
        int selesai = 0, batal = 0;
        try (Connection c = Db.conn();
             PreparedStatement ps = c.prepareStatement(
                 "SELECT o.id_pesanan, o.kode_pesanan, "
                 + "       COALESCE(o.nama_pemesan, u.nama_pengguna, '-') AS pemesan, "
                 + "       o.tgl_pesanan, o.total_harga, o.status_pesanan::text AS status "
                 + "FROM pesanan o "
                 + "LEFT JOIN pengguna u ON u.id_pengguna = o.id_pengguna "
                 + "WHERE o.id_pedagang = ? AND o.status_pesanan::text IN ('selesai', 'dibatalkan') "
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
                    b.total = rs.getBigDecimal("total_harga").longValue();
                    b.status = rs.getString("status");
                    daftar.add(b);
                    model.addRow(new Object[]{b.kode, fmt.format(rs.getTimestamp("tgl_pesanan")),
                        b.pemesan, rupiah(b.total), b.status, "Detail"});
                    if (b.status.equals("selesai")) { selesai++; omzet += b.total; } else batal++;
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
        lblRingkas.setText(selesai + " selesai (Rp " + rupiah(omzet) + "), " + batal + " dibatalkan");
    }

    private void bukaDetail(int r) {
        Baris b = daftar.get(r);
        DefaultTableModel mi = new DefaultTableModel(
            new String[]{"Menu", "Jumlah", "Harga Satuan", "Subtotal", "Catatan"}, 0) {
            @Override
            public boolean isCellEditable(int row, int col) { return false; }
        };
        String metode = "-", bayar = "-";
        try (Connection c = Db.conn()) {
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT i.nama_menu, i.jumlah, i.harga_satuan, i.subtotal_item, COALESCE(i.catatan, '-') "
                    + "FROM item_pesanan i JOIN pesanan o ON o.id_pesanan = i.id_pesanan "
                    + "WHERE i.id_pesanan = ? AND o.id_pedagang = ? ORDER BY i.id_item_pesanan")) {
                ps.setInt(1, b.id);
                ps.setInt(2, Sesi.idPedagang());
                try (ResultSet rs = ps.executeQuery()) {
                    while (rs.next()) {
                        mi.addRow(new Object[]{rs.getString(1), rs.getInt(2),
                            rupiah(rs.getBigDecimal(3).longValue()),
                            rupiah(rs.getBigDecimal(4).longValue()), rs.getString(5)});
                    }
                }
            }
            try (PreparedStatement ps = c.prepareStatement(
                    "SELECT b.metode_pembayaran::text, b.status_pembayaran::text "
                    + "FROM pembayaran b JOIN pesanan o ON o.id_pesanan = b.id_pesanan "
                    + "WHERE b.id_pesanan = ? AND o.id_pedagang = ?")) {
                ps.setInt(1, b.id);
                ps.setInt(2, Sesi.idPedagang());
                try (ResultSet rs = ps.executeQuery()) {
                    if (rs.next()) { metode = rs.getString(1); bayar = rs.getString(2); }
                }
            }
        } catch (SQLException ex) {
            tampilError(ex);
            return;
        }
        JDialog d = new JDialog(frame, "Detail Pesanan " + b.kode, true);
        JPanel atas = new JPanel(new GridLayout(4, 1));
        atas.setBorder(BorderFactory.createEmptyBorder(10, 15, 5, 15));
        atas.add(new JLabel("Pemesan : " + b.pemesan));
        atas.add(new JLabel("Status : " + b.status));
        atas.add(new JLabel("Pembayaran : " + metode + " (" + bayar + ")"));
        atas.add(new JLabel("Total : Rp " + rupiah(b.total)));
        d.add(atas, BorderLayout.NORTH);
        d.add(new JScrollPane(new JTable(mi)), BorderLayout.CENTER);
        JButton tutup = new JButton("Tutup");
        tutup.addActionListener(e -> d.dispose());
        JPanel bawah = new JPanel();
        bawah.add(tutup);
        d.add(bawah, BorderLayout.SOUTH);
        d.setSize(560, 340);
        d.setLocationRelativeTo(frame);
        d.setVisible(true);
    }

    private static String rupiah(long n) {
        return NumberFormat.getIntegerInstance(Locale.of("id", "ID")).format(n);
    }

    private void tampilError(SQLException ex) {
        JOptionPane.showMessageDialog(frame, "Gagal mengakses database:\n" + ex.getMessage(),
            "Error", JOptionPane.ERROR_MESSAGE);
    }
}