package PBLPBO;

import javax.swing.*;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.table.DefaultTableModel;
import javax.swing.table.TableColumnModel;
import javax.swing.table.TableRowSorter;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;
import javax.swing.text.JTextComponent;
import java.awt.*;
import java.sql.*;
import java.util.regex.Pattern;

public class TambahLapak {

    private static final Color WARNA_KETERANGAN = new Color(90, 90, 90);
    static final String[] KATEGORI = {"Pilih kategori", "Minuman", "Camilan", "Makanan"};

    // Indeks kolom pada model tabel (3 kolom pertama tampil, sisanya untuk data internal)
    static final int C_NAMA        = 0;
    static final int C_KATEGORI    = 1;
    static final int C_STATUS_TOKO = 2;
    static final int C_ID_PEDAGANG = 3;
    static final int C_ID_PENGGUNA = 4;
    static final int C_TELP        = 5;
    static final int C_USERNAME    = 6;
    static final int C_EMAIL       = 7;

    static JFrame frame;
    static JTabbedPane tabs;
    static DefaultTableModel model;
    static JTable tabel;
    static TableRowSorter<DefaultTableModel> sorter;
    static JTextField txtCari;
    static JLabel lblJumlah, lblTitle, lblPassHint;

    // Field Input Form
    static JTextField txtNamaLapak, txtNoTelp, txtUsername, txtEmail;
    static JPasswordField txtPassword;
    static JComboBox<String> cbKategori;
    static JButton btnSimpan, btnBatal;

    static int editIdPedagang = -1;
    static int editIdPengguna = -1;

    // =====================================================================
    //  DATABASE (JDBC - POSTGRESQL)
    // =====================================================================
    // Koneksi & hash password dipusatkan di class Database (pengaturan sama seperti sebelumnya)
    private static Connection conn() throws SQLException {
        return Database.conn();
    }

    static String hash(String pass) {
        return Database.hash(pass);
    }

    // READ: isi tabel GUI dari PostgreSQL (pedagang JOIN pengguna)
    static void muatData() {
        model.setRowCount(0);
        String sql = "SELECT pd.id_pedagang, pd.id_pengguna, pd.nama_tenant, pd.kategori_lapak, "
                   + "COALESCE(pd.status_toko::text, 'tutup') AS status_toko, "
                   + "COALESCE(pd.nomor_telepon, '') AS no_telepon, "
                   + "pg.nama_pengguna, pg.email_pengguna "
                   + "FROM pedagang pd JOIN pengguna pg ON pg.id_pengguna = pd.id_pengguna "
                   + "ORDER BY pd.id_pedagang DESC";
        try (Connection c = conn();
             PreparedStatement ps = c.prepareStatement(sql);
             ResultSet rs = ps.executeQuery()) {
            while (rs.next()) {
                model.addRow(new Object[]{
                    rs.getString("nama_tenant"),
                    rs.getString("kategori_lapak"),
                    rs.getString("status_toko"),
                    rs.getInt("id_pedagang"),
                    rs.getInt("id_pengguna"),
                    rs.getString("no_telepon"),
                    rs.getString("nama_pengguna"),
                    rs.getString("email_pengguna")
                });
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
        if (lblJumlah != null) {
            lblJumlah.setText("Total lapak terdaftar: " + model.getRowCount());
        }
    }

    // CREATE: buat akun pengguna (peran pedagang) + data pedagang dalam 1 transaksi
    static void create(String nama, String kategori, String telp,
                       String user, String email, String pass) throws SQLException {
        try (Connection c = conn()) {
            c.setAutoCommit(false);
            try {
                int idPengguna;
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO pengguna(nama_pengguna, email_pengguna, kata_sandi, nomor_telepon, peran) "
                      + "VALUES (?, ?, ?, ?, 'pedagang') RETURNING id_pengguna")) {
                    ps.setString(1, user);
                    ps.setString(2, email);
                    ps.setString(3, hash(pass));
                    ps.setString(4, telp);
                    try (ResultSet rs = ps.executeQuery()) {
                        rs.next();
                        idPengguna = rs.getInt(1);
                    }
                }
                try (PreparedStatement ps = c.prepareStatement(
                        "INSERT INTO pedagang(id_pengguna, nama_tenant, kategori_lapak, nomor_telepon) "
                      + "VALUES (?, ?, ?, ?)")) {
                    ps.setInt(1, idPengguna);
                    ps.setString(2, nama);
                    ps.setString(3, kategori);
                    ps.setString(4, telp);
                    ps.executeUpdate();
                }
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    // UPDATE: password hanya diganti jika diisi
    static void update(int idPedagang, int idPengguna, String nama, String kategori, String telp,
                       String user, String email, String pass) throws SQLException {
        try (Connection c = conn()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement(
                        "UPDATE pedagang SET nama_tenant=?, kategori_lapak=?, nomor_telepon=? WHERE id_pedagang=?")) {
                    ps.setString(1, nama);
                    ps.setString(2, kategori);
                    ps.setString(3, telp);
                    ps.setInt(4, idPedagang);
                    ps.executeUpdate();
                }
                boolean gantiPass = !pass.isEmpty();
                String sql = "UPDATE pengguna SET nama_pengguna=?, email_pengguna=?, nomor_telepon=?"
                           + (gantiPass ? ", kata_sandi=?" : "") + " WHERE id_pengguna=?";
                try (PreparedStatement ps = c.prepareStatement(sql)) {
                    int i = 1;
                    ps.setString(i++, user);
                    ps.setString(i++, email);
                    ps.setString(i++, telp);
                    if (gantiPass) ps.setString(i++, hash(pass));
                    ps.setInt(i, idPengguna);
                    ps.executeUpdate();
                }
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    // DELETE: hapus data pedagang & akun pengguna terkait dalam 1 transaksi
    static void delete(int idPedagang, int idPengguna) throws SQLException {
        try (Connection c = conn()) {
            c.setAutoCommit(false);
            try {
                try (PreparedStatement ps = c.prepareStatement("DELETE FROM pedagang WHERE id_pedagang = ?")) {
                    ps.setInt(1, idPedagang);
                    ps.executeUpdate();
                }
                if (idPengguna > 0) {
                    try (PreparedStatement ps = c.prepareStatement("DELETE FROM pengguna WHERE id_pengguna = ?")) {
                        ps.setInt(1, idPengguna);
                        ps.executeUpdate();
                    }
                }
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            }
        }
    }

    // =====================================================================
    //  BANTUAN GUI & LOGIKA FORM
    // =====================================================================
    private static void pasangFilterAngka(JTextComponent field) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                    throws BadLocationException {
                if (string != null && string.matches("[0-9]*")) {
                    super.insertString(fb, offset, string, attr);
                }
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                    throws BadLocationException {
                if (text != null && text.matches("[0-9]*")) {
                    super.replace(fb, offset, length, text, attrs);
                }
            }
        });
    }

    private static void pasangFilterTanpaSpasi(JTextComponent field) {
        ((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String string, AttributeSet attr)
                    throws BadLocationException {
                if (string != null && !string.matches(".*\\s.*")) {
                    super.insertString(fb, offset, string, attr);
                }
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet attrs)
                    throws BadLocationException {
                if (text != null && !text.matches(".*\\s.*")) {
                    super.replace(fb, offset, length, text, attrs);
                }
            }
        });
    }

    static void tampilError(Exception ex) {
        String msg = ex.getMessage();
        if (ex instanceof SQLException && "23505".equals(((SQLException) ex).getSQLState())) {
            msg = "Username atau email sudah dipakai akun lain.";
        }
        JOptionPane.showMessageDialog(frame, "Terjadi kesalahan database:\n" + msg,
                "Error", JOptionPane.ERROR_MESSAGE);
    }

    static boolean inputValid() {
        boolean edit = editIdPedagang != -1;

        String nama = txtNamaLapak.getText().trim();
        String telp = txtNoTelp.getText().trim();
        String user = txtUsername.getText().trim();
        String email = txtEmail.getText().trim();
        String password = new String(txtPassword.getPassword()).trim();

        if (nama.isEmpty() || cbKategori.getSelectedIndex() == 0
                || telp.isEmpty() || user.isEmpty() || email.isEmpty()) {
            JOptionPane.showMessageDialog(frame,
                    "Semua field wajib diisi, silakan pilih Kategori Lapak!",
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            return false;
        }

        // Validasi nomor telepon: angka saja (0-9)
        if (!telp.matches("^[0-9]+$")) {
            JOptionPane.showMessageDialog(frame,
                    "No Telepon hanya boleh berisi angka saja!",
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            txtNoTelp.requestFocusInWindow();
            return false;
        }

        // Validasi format email
        if (!email.matches("^[^@\\s]+@[^@\\s]+\\.[^@\\s]+$")) {
            JOptionPane.showMessageDialog(frame,
                    "Format email tidak valid!",
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            txtEmail.requestFocusInWindow();
            return false;
        }

        // Validasi password: minimal 8 karakter (saat tambah baru, atau saat edit jika diisi)
        if (!edit && password.length() < 8) {
            JOptionPane.showMessageDialog(frame,
                    "Password Penjual minimal harus 8 karakter!",
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            txtPassword.requestFocusInWindow();
            return false;
        }

        if (edit && !password.isEmpty() && password.length() < 8) {
            JOptionPane.showMessageDialog(frame,
                    "Password baru minimal harus 8 karakter (atau kosongkan jika tidak ingin diubah)!",
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            txtPassword.requestFocusInWindow();
            return false;
        }

        // Aturan sama dengan LoginFrame/RegisterFrame agar akun penjual bisa login
        String errUser = Validator.username(user);
        if (!errUser.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Username: " + errUser,
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            txtUsername.requestFocusInWindow();
            return false;
        }
        String errMail = Validator.email(email);
        if (!errMail.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Email: " + errMail,
                    "Peringatan", JOptionPane.WARNING_MESSAGE);
            txtEmail.requestFocusInWindow();
            return false;
        }
        if (!password.isEmpty()) {
            String errPass = Validator.password(password);
            if (!errPass.isEmpty()) {
                JOptionPane.showMessageDialog(frame, "Password: " + errPass,
                        "Peringatan", JOptionPane.WARNING_MESSAGE);
                txtPassword.requestFocusInWindow();
                return false;
            }
        }

        return true;
    }

    static void modeForm(boolean edit) {
        lblTitle.setText(edit ? "Edit Lapak" : "Tambah Lapak");
        btnSimpan.setText(edit ? "Update" : "Create");
        lblPassHint.setText(edit
                ? "Minimal 8 karakter (kosongkan jika tidak ingin mengubah password)."
                : "Minimal 8 karakter.");
        btnBatal.setVisible(edit);
        tabs.setTitleAt(1, edit ? "Edit Lapak" : "Tambah Lapak");
    }

    static void resetForm() {
        txtNamaLapak.setText("");
        cbKategori.setSelectedIndex(0);
        txtNoTelp.setText("");
        txtUsername.setText("");
        txtEmail.setText("");
        txtPassword.setText("");

        editIdPedagang = -1;
        editIdPengguna = -1;
        modeForm(false);
    }

    static void bukaTabTambah() {
        resetForm();
        tabs.setSelectedIndex(1);
        txtNamaLapak.requestFocusInWindow();
    }

    static void bukaTabEdit(int modelRow) {
        resetForm();
        editIdPedagang = (int) model.getValueAt(modelRow, C_ID_PEDAGANG);
        editIdPengguna = (int) model.getValueAt(modelRow, C_ID_PENGGUNA);

        txtNamaLapak.setText(String.valueOf(model.getValueAt(modelRow, C_NAMA)));

        String kat = String.valueOf(model.getValueAt(modelRow, C_KATEGORI));
        boolean ada = false;
        for (int i = 0; i < cbKategori.getItemCount(); i++) {
            if (cbKategori.getItemAt(i).equalsIgnoreCase(kat)) {
                cbKategori.setSelectedIndex(i);
                ada = true;
                break;
            }
        }
        if (!ada && !kat.isEmpty()) {
            cbKategori.addItem(kat);
            cbKategori.setSelectedItem(kat);
        }

        txtNoTelp.setText(String.valueOf(model.getValueAt(modelRow, C_TELP)));
        txtUsername.setText(String.valueOf(model.getValueAt(modelRow, C_USERNAME)));
        txtEmail.setText(String.valueOf(model.getValueAt(modelRow, C_EMAIL)));
        txtPassword.setText("");

        modeForm(true);
        tabs.setSelectedIndex(1);
        txtNamaLapak.requestFocusInWindow();
    }

    static void saringTabel() {
        String q = txtCari.getText().trim();
        if (q.isEmpty()) {
            sorter.setRowFilter(null);
        } else {
            sorter.setRowFilter(RowFilter.regexFilter("(?i)" + Pattern.quote(q), C_NAMA));
        }
    }

    // =====================================================================
    //  TAB 1: DAFTAR LAPAK
    // =====================================================================
    static JPanel buatTabDaftar() {
        JPanel panel = new JPanel(null);

        JLabel lblJudulDaftar = new JLabel("Daftar Lapak");
        lblJudulDaftar.setFont(new Font("SansSerif", Font.BOLD, 26));
        lblJudulDaftar.setBounds(30, 15, 400, 35);
        panel.add(lblJudulDaftar);

        lblJumlah = new JLabel("Total lapak terdaftar: 0");
        lblJumlah.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblJumlah.setForeground(WARNA_KETERANGAN);
        lblJumlah.setBounds(30, 48, 350, 20);
        panel.add(lblJumlah);

        JButton btnKeTambah = new JButton("+ Tambah Lapak");
        btnKeTambah.setBounds(650, 22, 150, 35);
        btnKeTambah.addActionListener(e -> bukaTabTambah());
        panel.add(btnKeTambah);

        JButton btnKeluar = new JButton("Keluar");
        btnKeluar.setBounds(520, 22, 120, 35);
        btnKeluar.addActionListener(e -> {
            int ok = JOptionPane.showConfirmDialog(frame, "Keluar dari akun admin?",
                    "Keluar", JOptionPane.YES_NO_OPTION);
            if (ok == JOptionPane.YES_OPTION) {
                Main.bukaLogin();
                frame.dispose();
            }
        });
        panel.add(btnKeluar);

        JLabel lblCari = new JLabel("Cari:");
        lblCari.setBounds(30, 82, 45, 28);
        panel.add(lblCari);

        txtCari = new JTextField();
        txtCari.setBounds(75, 82, 585, 28);
        txtCari.getDocument().addDocumentListener(new DocumentListener() {
            public void insertUpdate(DocumentEvent e) { saringTabel(); }
            public void removeUpdate(DocumentEvent e) { saringTabel(); }
            public void changedUpdate(DocumentEvent e) { saringTabel(); }
        });
        panel.add(txtCari);

        String[] kolom = {
            "Nama Lapak", "Kategori", "Status Toko",
            "ID Lapak", "ID Pengguna", "Telepon", "Username", "Email"
        };
        model = new DefaultTableModel(kolom, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };

        tabel = new JTable(model);
        sorter = new TableRowSorter<>(model);
        tabel.setRowSorter(sorter);

        // Sembunyikan kolom internal (indeks 3..7) dari tampilan tabel
        TableColumnModel cm = tabel.getColumnModel();
        for (int i = kolom.length - 1; i > C_STATUS_TOKO; i--) {
            cm.removeColumn(cm.getColumn(i));
        }

        JScrollPane scrollPane = new JScrollPane(tabel);
        scrollPane.setBounds(30, 122, 630, 525);
        panel.add(scrollPane);

        JButton btnEdit = new JButton("Edit");
        JButton btnView = new JButton("View Detail");
        JButton btnHapus = new JButton("Delete");

        btnEdit.setBounds(680, 122, 120, 35);
        btnView.setBounds(680, 167, 120, 35);
        btnHapus.setBounds(680, 212, 120, 35);

        panel.add(btnEdit);
        panel.add(btnView);
        panel.add(btnHapus);

        // VIEW DETAIL
        btnView.addActionListener(e -> {
            int viewRow = tabel.getSelectedRow();
            if (viewRow == -1) {
                JOptionPane.showMessageDialog(frame, "Pilih baris di tabel terlebih dahulu!");
                return;
            }
            int modelRow = tabel.convertRowIndexToModel(viewRow);
            String detail = "ID Lapak: " + model.getValueAt(modelRow, C_ID_PEDAGANG) +
                           "\nNama Lapak: " + model.getValueAt(modelRow, C_NAMA) +
                           "\nKategori: " + model.getValueAt(modelRow, C_KATEGORI) +
                           "\nStatus Toko: " + model.getValueAt(modelRow, C_STATUS_TOKO) +
                           "\nNo Telepon: " + model.getValueAt(modelRow, C_TELP) +
                           "\nUsername Penjual: " + model.getValueAt(modelRow, C_USERNAME) +
                           "\nEmail Penjual: " + model.getValueAt(modelRow, C_EMAIL);
            JOptionPane.showMessageDialog(frame, detail, "Detail Lapak", JOptionPane.INFORMATION_MESSAGE);
        });

        // EDIT (pindah ke tab 2 dalam mode edit)
        btnEdit.addActionListener(e -> {
            int viewRow = tabel.getSelectedRow();
            if (viewRow == -1) {
                JOptionPane.showMessageDialog(frame, "Pilih baris terlebih dahulu!");
                return;
            }
            int modelRow = tabel.convertRowIndexToModel(viewRow);
            bukaTabEdit(modelRow);
        });

        // DELETE
        btnHapus.addActionListener(e -> {
            int viewRow = tabel.getSelectedRow();
            if (viewRow == -1) {
                JOptionPane.showMessageDialog(frame, "Pilih baris yang ingin dihapus terlebih dahulu!");
                return;
            }
            int pilihan = JOptionPane.showConfirmDialog(
                frame,
                "Apakah Anda yakin ingin menghapus data lapak ini beserta akun penjualnya?",
                "Konfirmasi Hapus",
                JOptionPane.YES_NO_OPTION
            );
            if (pilihan != JOptionPane.YES_OPTION) return;

            int modelRow = tabel.convertRowIndexToModel(viewRow);
            int idPedagang = (int) model.getValueAt(modelRow, C_ID_PEDAGANG);
            int idPengguna = (int) model.getValueAt(modelRow, C_ID_PENGGUNA);

            try {
                delete(idPedagang, idPengguna);
                muatData();
                JOptionPane.showMessageDialog(frame, "Lapak berhasil dihapus!");
            } catch (SQLException ex) {
                tampilError(ex);
            }
        });

        return panel;
    }

    // =====================================================================
    //  TAB 2: TAMBAH / EDIT LAPAK
    // =====================================================================
    static JPanel buatTabTambah() {
        JPanel panel = new JPanel(null);

        lblTitle = new JLabel("Tambah Lapak");
        lblTitle.setFont(new Font("SansSerif", Font.BOLD, 26));
        lblTitle.setBounds(30, 15, 400, 35);
        panel.add(lblTitle);

        JLabel lblSubtitle = new JLabel("Daftarkan mitra lapak baru beserta akun penjualnya.");
        lblSubtitle.setFont(new Font("SansSerif", Font.PLAIN, 12));
        lblSubtitle.setForeground(WARNA_KETERANGAN);
        lblSubtitle.setBounds(30, 48, 500, 20);
        panel.add(lblSubtitle);

        // ================= PANEL DATA LAPAK =================
        JPanel panelLapak = new JPanel();
        panelLapak.setLayout(null);
        panelLapak.setBorder(BorderFactory.createTitledBorder("Data Lapak"));
        panelLapak.setBounds(30, 80, 770, 130);
        panel.add(panelLapak);

        JLabel lblNama = new JLabel("Nama Lapak");
        lblNama.setBounds(20, 25, 200, 20);
        panelLapak.add(lblNama);

        txtNamaLapak = new JTextField();
        txtNamaLapak.setBounds(20, 48, 350, 30);
        panelLapak.add(txtNamaLapak);

        JLabel lblKategori = new JLabel("Kategori Lapak");
        lblKategori.setBounds(400, 25, 200, 20);
        panelLapak.add(lblKategori);

        cbKategori = new JComboBox<>(KATEGORI);
        cbKategori.setBounds(400, 48, 350, 30);
        panelLapak.add(cbKategori);

        JLabel lblNoTelp = new JLabel("No Telepon");
        lblNoTelp.setBounds(20, 82, 200, 18);
        panelLapak.add(lblNoTelp);

        txtNoTelp = new JTextField();
        txtNoTelp.setBounds(20, 98, 350, 26);
        pasangFilterAngka(txtNoTelp);
        panelLapak.add(txtNoTelp);

        // ================= PANEL AKUN PENJUAL =================
        JPanel panelAkun = new JPanel();
        panelAkun.setLayout(null);
        panelAkun.setBorder(BorderFactory.createTitledBorder("Akun Penjual"));
        panelAkun.setBounds(30, 225, 770, 235);
        panel.add(panelAkun);

        JLabel lblInfoAkun = new JLabel("Dipakai pemilik lapak untuk masuk sebagai Penjual / Kasir.");
        lblInfoAkun.setFont(new Font("SansSerif", Font.ITALIC, 11));
        lblInfoAkun.setForeground(WARNA_KETERANGAN);
        lblInfoAkun.setBounds(20, 25, 450, 15);
        panelAkun.add(lblInfoAkun);

        JLabel lblUsername = new JLabel("Username Penjual");
        lblUsername.setBounds(20, 48, 200, 20);
        panelAkun.add(lblUsername);

        txtUsername = new JTextField();
        txtUsername.setBounds(20, 70, 350, 30);
        pasangFilterTanpaSpasi(txtUsername);
        panelAkun.add(txtUsername);

        JLabel lblEmail = new JLabel("Email Penjual");
        lblEmail.setBounds(400, 48, 200, 20);
        panelAkun.add(lblEmail);

        txtEmail = new JTextField();
        txtEmail.setBounds(400, 70, 350, 30);
        pasangFilterTanpaSpasi(txtEmail);
        panelAkun.add(txtEmail);

        JLabel lblPassword = new JLabel("Password Penjual");
        lblPassword.setBounds(20, 115, 200, 20);
        panelAkun.add(lblPassword);

        txtPassword = new JPasswordField();
        txtPassword.setBounds(20, 138, 730, 30);
        pasangFilterTanpaSpasi(txtPassword);
        panelAkun.add(txtPassword);

        lblPassHint = new JLabel("Minimal 8 karakter.");
        lblPassHint.setFont(new Font("SansSerif", Font.PLAIN, 11));
        lblPassHint.setForeground(WARNA_KETERANGAN);
        lblPassHint.setBounds(20, 172, 520, 15);
        panelAkun.add(lblPassHint);

        // ================= TOMBOL SIMPAN / BATAL =================
        btnSimpan = new JButton("Create");
        btnSimpan.setBounds(30, 480, 120, 35);
        panel.add(btnSimpan);

        btnBatal = new JButton("Batal");
        btnBatal.setBounds(160, 480, 100, 35);
        btnBatal.setVisible(false);
        panel.add(btnBatal);

        btnSimpan.addActionListener(e -> {
            if (!inputValid()) return;
            String nama = txtNamaLapak.getText().trim();
            String kat = (String) cbKategori.getSelectedItem();
            String telp = txtNoTelp.getText().trim();
            String user = txtUsername.getText().trim();
            String email = txtEmail.getText().trim();
            String pass = new String(txtPassword.getPassword()).trim();

            try {
                if (editIdPedagang == -1) {
                    create(nama, kat, telp, user, email, pass);
                    JOptionPane.showMessageDialog(frame, "Lapak berhasil ditambahkan!");
                } else {
                    update(editIdPedagang, editIdPengguna, nama, kat, telp, user, email, pass);
                    JOptionPane.showMessageDialog(frame, "Lapak berhasil diubah!");
                }
                muatData();
                resetForm();
                tabs.setSelectedIndex(0);
            } catch (SQLException ex) {
                tampilError(ex);
            }
        });

        btnBatal.addActionListener(e -> {
            resetForm();
            tabs.setSelectedIndex(0);
        });

        return panel;
    }

    // =====================================================================
    //  MAIN
    // =====================================================================
    public static void tampil(Akun admin) {
        SwingUtilities.invokeLater(() -> {
            frame = new JFrame("Manajemen Lapak - B-Order (Admin: " + admin.username + ")");
            frame.setSize(850, 760);
            frame.setLocationRelativeTo(null);
            frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);

            tabs = new JTabbedPane();
            tabs.addTab("Daftar Lapak", buatTabDaftar());
            tabs.addTab("Tambah Lapak", buatTabTambah());

            tabs.addChangeListener(e -> {
                if (tabs.getSelectedIndex() == 0) {
                    muatData();
                }
            });

            frame.add(tabs);
            muatData();
            frame.setVisible(true);
        });
    }
}
