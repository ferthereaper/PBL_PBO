package PBLPBO;

import java.awt.Color;
import java.awt.Font;
import java.awt.Toolkit;
import java.awt.event.FocusAdapter;
import java.awt.event.FocusEvent;
import java.awt.Image;
import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.File;
import java.io.IOException;
import java.math.BigDecimal;
import java.sql.*;
import java.util.Locale;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.filechooser.FileNameExtensionFilter;
import javax.swing.border.Border;
import javax.swing.table.DefaultTableModel;
import javax.swing.text.AbstractDocument;
import javax.swing.text.AttributeSet;
import javax.swing.text.BadLocationException;
import javax.swing.text.DocumentFilter;

public class MenuForm {
    private static final long MAKS_UKURAN_GAMBAR = 2L * 1024 * 1024; // 2 MB


    private JFrame frame;
    private JTextField txtNama, txtHarga, txtStok;
    private JComboBox<String> cmbKategori;
    private JComboBox<Lapak> cmbLapak;
    private JButton btnPilihFoto, btnHapusFoto;
    private JLabel lblNamaFile, lblPreview, lblFotoTabel;
    private JButton btnTambah, btnSimpan, btnHapus, btnEdit, btnBatal;
    private DefaultTableModel model;
    private JTable tabel;
    private boolean gagalKoneksi = false;
    private int idDipilih = -1; // id_menu yang sedang diedit

    // keadaan foto pada form
    private byte[] gambarBytes = null;
    private String gambarMime = null;
    private boolean gambarBerubah = false; // true jika user memilih/menghapus foto

    /** Item combo lapak: tampil nama_tenant, nilainya id_pedagang. */
    private static class Lapak {
        final int id;
        final String nama;
        Lapak(int id, String nama) { this.id = id; this.nama = nama; }
        @Override public String toString() { return nama; }
    }

    // ---------- tampilan ----------

    public JFrame frame() {
        return frame;
    }

    public void tampil() {
        frame = new JFrame("Brawijaya Street Food - Kelola Menu");
        frame.setSize(640, 670);
        frame.setLocationRelativeTo(null);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setLayout(null);

        tambahLabel("Nama Menu", 30, 25);
        tambahLabel("Kategori", 30, 60);
        tambahLabel("Harga (Rp)", 30, 95);
        tambahLabel("Stok", 30, 130);
        tambahLabel("Lapak", 30, 165);
        tambahLabel("Foto Menu", 30, 200);

        txtNama = new JTextField();
        txtNama.setBounds(140, 25, 450, 25);
        frame.add(txtNama);

        cmbKategori = new JComboBox<>(new String[]{"Makanan", "Minuman", "Camilan"});
        cmbKategori.setBounds(140, 60, 450, 25);
        frame.add(cmbKategori);

        txtHarga = new JTextField();
        txtHarga.setBounds(140, 95, 450, 25);
        frame.add(txtHarga);

        txtStok = new JTextField();
        txtStok.setBounds(140, 130, 450, 25);
        frame.add(txtStok);

        // Validasi saat mengetik (bukan saat submit): pesan merah di bawah kolom
        JLabel lblErrHarga = buatLabelError(140, 120);
        JLabel lblErrStok = buatLabelError(140, 155);
        pasangValidasi(txtHarga, lblErrHarga, "Harga", false); // harga tidak boleh nol
        pasangValidasi(txtStok, lblErrStok, "Stok", true);     // stok boleh nol (habis)

        // Lapak -> disimpan ke kolom id_pedagang
        cmbLapak = new JComboBox<>();
        cmbLapak.setBounds(140, 165, 450, 25);
        frame.add(cmbLapak);

        // Foto Menu -> disimpan ke kolom gambar (isi file) dan gambar_mime (jenis file)
        btnPilihFoto = new JButton("Pilih Foto");
        btnPilihFoto.setBounds(140, 200, 110, 25);
        frame.add(btnPilihFoto);

        btnHapusFoto = new JButton("Hapus Foto");
        btnHapusFoto.setBounds(260, 200, 110, 25);
        frame.add(btnHapusFoto);

        lblNamaFile = new JLabel();
        lblNamaFile.setBounds(140, 232, 340, 25);
        frame.add(lblNamaFile);

        JLabel lblHint = new JLabel("JPG, PNG, atau WebP, maks. 2 MB (opsional)");
        lblHint.setForeground(Color.GRAY);
        lblHint.setBounds(140, 255, 340, 25);
        frame.add(lblHint);

        lblPreview = new JLabel("", SwingConstants.CENTER);
        lblPreview.setBounds(500, 195, 90, 90);
        lblPreview.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        frame.add(lblPreview);

        btnTambah = new JButton("Tambah Menu");
        btnSimpan = new JButton("Simpan Perubahan");
        btnHapus = new JButton("Hapus Menu");
        btnTambah.setBounds(30, 305, 150, 30);
        btnSimpan.setBounds(190, 305, 150, 30);
        btnHapus.setBounds(350, 305, 130, 30);
        btnSimpan.setEnabled(false);
        btnHapus.setEnabled(false);
        frame.add(btnTambah);
        frame.add(btnSimpan);
        frame.add(btnHapus);

        btnBatal = new JButton("Batal");
        btnBatal.setBounds(490, 305, 100, 30);
        btnBatal.setEnabled(false);
        frame.add(btnBatal);

        String[] kolom = {"ID", "Nama Menu", "Kategori", "Lapak", "Harga", "Stok", "Foto"};
        model = new DefaultTableModel(kolom, 0) {
            @Override
            public boolean isCellEditable(int row, int column) {
                return false;
            }
        };
        tabel = new JTable(model);
        tabel.getColumnModel().getColumn(0).setMaxWidth(50);
        tabel.getColumnModel().getColumn(6).setMaxWidth(50);
        JScrollPane sp = new JScrollPane(tabel);
        sp.setBounds(30, 355, 470, 255);
        frame.add(sp);

        btnEdit = new JButton("Edit");
        btnEdit.setBounds(510, 355, 80, 30);
        frame.add(btnEdit);

        // Preview foto otomatis untuk baris yang dipilih di tabel (terpisah dari preview form)
        lblFotoTabel = new JLabel("", SwingConstants.CENTER);
        lblFotoTabel.setBounds(510, 400, 80, 80);
        lblFotoTabel.setBorder(BorderFactory.createLineBorder(Color.GRAY));
        frame.add(lblFotoTabel);
        JLabel lblCatatanFoto = new JLabel("Foto menu", SwingConstants.CENTER);
        lblCatatanFoto.setForeground(Color.GRAY);
        lblCatatanFoto.setBounds(510, 482, 80, 20);
        frame.add(lblCatatanFoto);
        tabel.getSelectionModel().addListSelectionListener(e -> {
            if (!e.getValueIsAdjusting()) tampilFotoBarisTerpilih();
        });

        btnPilihFoto.addActionListener(e -> pilihFoto());

        btnHapusFoto.addActionListener(e -> {
            gambarBytes = null;
            gambarMime = null;
            gambarBerubah = true;
            tampilkanGambar();
        });

        // TAMBAH
        btnTambah.addActionListener(e -> {
            Input in = ambilInput();
            if (in == null) return;
            try (var c = Db.conn();
                 var ps = c.prepareStatement(
                     "INSERT INTO menu(id_pedagang, nama_menu, kategori, harga, stok, gambar, gambar_mime) "
                     + "VALUES(?,?,?,?,?,?,?)")) {
                ps.setInt(1, in.idPedagang);
                ps.setString(2, in.nama);
                ps.setString(3, in.kategori);
                ps.setBigDecimal(4, BigDecimal.valueOf(in.harga));
                ps.setInt(5, in.stok);
                if (gambarBytes != null) {
                    ps.setBytes(6, gambarBytes);
                    ps.setString(7, gambarMime);
                } else {
                    ps.setNull(6, Types.BINARY);
                    ps.setNull(7, Types.VARCHAR);
                }
                ps.executeUpdate();
                loadData();
                resetForm();
            } catch (SQLException ex) {
                tampilError(ex);
            }
        });

        // EDIT: isi form dari data lengkap di database (termasuk lapak dan foto)
        btnEdit.addActionListener(e -> {
            int row = tabel.getSelectedRow();
            if (row < 0) {
                JOptionPane.showMessageDialog(frame, "Pilih menu di tabel dulu!");
                return;
            }
            int id = Integer.parseInt(model.getValueAt(row, 0).toString());
            try (var c = Db.conn();
                 var ps = c.prepareStatement(
                     "SELECT id_pedagang, nama_menu, kategori, harga, stok, gambar, gambar_mime "
                     + "FROM menu WHERE id_menu=?" + hanyaLapakSaya())) {
                ps.setInt(1, id);
                try (var rs = ps.executeQuery()) {
                    if (!rs.next()) {
                        JOptionPane.showMessageDialog(frame, "Menu tidak ditemukan (mungkin sudah dihapus).");
                        loadData();
                        return;
                    }
                    idDipilih = id;
                    txtNama.setText(rs.getString("nama_menu"));
                    cmbKategori.setSelectedItem(rs.getString("kategori"));
                    txtHarga.setText(String.valueOf(rs.getBigDecimal("harga").longValue()));
                    txtStok.setText(String.valueOf(rs.getInt("stok")));
                    pilihLapak(rs.getInt("id_pedagang"));
                    gambarBytes = rs.getBytes("gambar");
                    gambarMime = rs.getString("gambar_mime");
                    gambarBerubah = false;
                    tampilkanGambar();
                }
            } catch (SQLException ex) {
                tampilError(ex);
                return;
            }
            btnTambah.setEnabled(false);
            btnSimpan.setEnabled(true);
            btnHapus.setEnabled(true);
            btnBatal.setEnabled(true);
        });

        // SIMPAN PERUBAHAN: foto hanya ditimpa jika user memilih/menghapus foto
        btnSimpan.addActionListener(e -> {
            Input in = ambilInput();
            if (in == null) return;
            String sql = "UPDATE menu SET id_pedagang=?, nama_menu=?, kategori=?, harga=?, stok=?"
                + (gambarBerubah ? ", gambar=?, gambar_mime=?" : "")
                + " WHERE id_menu=?" + hanyaLapakSaya();
            try (var c = Db.conn();
                 var ps = c.prepareStatement(sql)) {
                int i = 1;
                ps.setInt(i++, in.idPedagang);
                ps.setString(i++, in.nama);
                ps.setString(i++, in.kategori);
                ps.setBigDecimal(i++, BigDecimal.valueOf(in.harga));
                ps.setInt(i++, in.stok);
                if (gambarBerubah) {
                    if (gambarBytes != null) {
                        ps.setBytes(i++, gambarBytes);
                        ps.setString(i++, gambarMime);
                    } else {
                        ps.setNull(i++, Types.BINARY);
                        ps.setNull(i++, Types.VARCHAR);
                    }
                }
                ps.setInt(i, idDipilih);
                ps.executeUpdate();
                loadData();
                resetForm();
            } catch (SQLException ex) {
                tampilError(ex);
            }
        });

        btnHapus.addActionListener(e -> {
            int pilihan = JOptionPane.showConfirmDialog(frame,
                "Hapus menu \"" + txtNama.getText() + "\"?",
                "Konfirmasi", JOptionPane.YES_NO_OPTION);
            if (pilihan != JOptionPane.YES_OPTION) return;

            try (var c = Db.conn();
                 var ps = c.prepareStatement("DELETE FROM menu WHERE id_menu=?" + hanyaLapakSaya())) {
                ps.setInt(1, idDipilih);
                ps.executeUpdate();
                loadData();
                resetForm();
            } catch (SQLException ex) {
                if ("23503".equals(ex.getSQLState())) {
                    JOptionPane.showMessageDialog(frame,
                        "Menu yang pernah dipesan tidak bisa dihapus.\nAtur stoknya ke 0 saja.");
                } else {
                    tampilError(ex);
                }
            }
        });

        btnBatal.addActionListener(e -> resetForm());

        loadLapak();
        loadData();
        resetForm();
        frame.setVisible(true);

        frame.setTitle("Brawijaya Street Food - Kelola Menu  ["
            + (Sesi.sudahMasuk() ? Sesi.namaLapak() : Db.namaDb()) + "]");
        cmbLapak.setEnabled(!Sesi.sudahMasuk()); // penjual hanya mengelola lapaknya sendiri
        if (cmbLapak.getItemCount() == 0 && !gagalKoneksi) {
            JOptionPane.showMessageDialog(frame,
                "Tabel pedagang kosong di database ini.\n\n"
                + "Database : " + Db.url() + "\nUser     : " + Db.user() + "\n" + Db.sumber()
                + "\n\nPastikan database di atas benar, lalu isi tabel pedagang.");
        }
    }

    // ---------- foto ----------

    private void pilihFoto() {
        JFileChooser fc = new JFileChooser();
        fc.setFileFilter(new FileNameExtensionFilter("Gambar (jpg, jpeg, png, webp)",
            "jpg", "jpeg", "png", "webp"));
        if (fc.showOpenDialog(frame) != JFileChooser.APPROVE_OPTION) return;

        File f = fc.getSelectedFile();
        String nama = f.getName().toLowerCase(Locale.ROOT);
        String mime;
        if (nama.endsWith(".png")) mime = "image/png";
        else if (nama.endsWith(".jpg") || nama.endsWith(".jpeg")) mime = "image/jpeg";
        else if (nama.endsWith(".webp")) mime = "image/webp";
        else {
            JOptionPane.showMessageDialog(frame, "Hanya file JPG, PNG, atau WebP yang diperbolehkan.");
            return;
        }
        if (f.length() > MAKS_UKURAN_GAMBAR) {
            JOptionPane.showMessageDialog(frame, "Ukuran foto maksimal 2 MB.");
            return;
        }
        try {
            byte[] data = java.nio.file.Files.readAllBytes(f.toPath());
            // WebP tidak bisa dibaca ImageIO bawaan JDK, jadi cek tanda file (RIFF....WEBP)
            boolean valid = mime.equals("image/webp") ? isWebp(data)
                                                      : ImageIO.read(new ByteArrayInputStream(data)) != null;
            if (!valid) {
                JOptionPane.showMessageDialog(frame, "File bukan gambar yang valid.");
                return;
            }
            gambarBytes = data;
            gambarMime = mime;
            gambarBerubah = true;
            tampilkanGambar();
            lblNamaFile.setText(f.getName());
        } catch (IOException ex) {
            JOptionPane.showMessageDialog(frame, "Gagal membaca file: " + ex.getMessage(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private boolean isWebp(byte[] d) {
        return d.length > 12
            && d[0] == 'R' && d[1] == 'I' && d[2] == 'F' && d[3] == 'F'
            && d[8] == 'W' && d[9] == 'E' && d[10] == 'B' && d[11] == 'P';
    }

    /** Menampilkan preview dari gambarBytes (atau mengosongkannya). */
    private void tampilkanGambar() {
        if (gambarBytes == null) {
            lblPreview.setIcon(null);
            lblPreview.setText("");
            lblNamaFile.setText("Belum ada foto");
            return;
        }
        String info = "Foto terpasang (" + gambarMime + ", " + Math.max(1, gambarBytes.length / 1024) + " KB)";
        try {
            BufferedImage img = ImageIO.read(new ByteArrayInputStream(gambarBytes));
            if (img == null) { // mis. WebP: tersimpan normal, hanya tanpa preview
                lblPreview.setIcon(null);
                lblPreview.setText("<html><center>tanpa<br>preview</center></html>");
                lblNamaFile.setText(info);
                return;
            }
            int w = img.getWidth(), h = img.getHeight();
            double skala = Math.min(86.0 / w, 86.0 / h);
            Image kecil = img.getScaledInstance(
                Math.max(1, (int) (w * skala)), Math.max(1, (int) (h * skala)), Image.SCALE_SMOOTH);
            lblPreview.setText("");
            lblPreview.setIcon(new ImageIcon(kecil));
            lblNamaFile.setText(info);
        } catch (IOException ex) {
            lblPreview.setIcon(null);
            lblPreview.setText("?");
            lblNamaFile.setText(info);
        }
    }

    // ---------- preview foto di samping tabel ----------

    private void tampilFotoBarisTerpilih() {
        lblFotoTabel.setIcon(null);
        lblFotoTabel.setText("");
        int row = tabel.getSelectedRow();
        if (row < 0) return;
        int id = Integer.parseInt(model.getValueAt(row, 0).toString());
        try (var c = Db.conn();
             var ps = c.prepareStatement("SELECT gambar FROM menu WHERE id_menu=?")) {
            ps.setInt(1, id);
            try (var rs = ps.executeQuery()) {
                byte[] data = rs.next() ? rs.getBytes("gambar") : null;
                if (data == null) {
                    lblFotoTabel.setText("tidak ada foto");
                    return;
                }
                BufferedImage img = ImageIO.read(new ByteArrayInputStream(data));
                if (img == null) { // mis. WebP
                    lblFotoTabel.setText("<html><center>tanpa<br>preview</center></html>");
                    return;
                }
                double skala = Math.min(76.0 / img.getWidth(), 76.0 / img.getHeight());
                Image kecil = img.getScaledInstance(
                    Math.max(1, (int) (img.getWidth() * skala)),
                    Math.max(1, (int) (img.getHeight() * skala)), Image.SCALE_SMOOTH);
                lblFotoTabel.setIcon(new ImageIcon(kecil));
            }
        } catch (SQLException | IOException ex) {
            lblFotoTabel.setText("?");
        }
    }

    // ---------- validasi saat input ----------

    private static final int MAKS_DIGIT = 9;

    private JLabel buatLabelError(int x, int y) {
        JLabel l = new JLabel();
        l.setFont(l.getFont().deriveFont(Font.PLAIN, 10f));
        l.setForeground(Color.RED);
        l.setBounds(x, y, 450, 12);
        frame.add(l);
        return l;
    }

    /**
     * Memvalidasi kolom angka saat user mengetik/menempel:
     * - hanya digit yang diterima; huruf, spasi, simbol, "-" dan desimal langsung ditolak dengan pesan
     * - maksimal 9 digit
     * - nol: ditolak untuk harga (bolehNol=false), diterima untuk stok
     * - kolom dikosongkan setelah diisi -> pesan "wajib diisi" saat fokus pindah
     */
    private void pasangValidasi(JTextField field, JLabel pesan, String nama, boolean bolehNol) {
        Border normal = field.getBorder();
        Border merah = BorderFactory.createLineBorder(Color.RED);
        Runnable evaluasi = () -> {
            String t = field.getText();
            String err = null;
            if (!t.isEmpty() && !bolehNol && t.chars().allMatch(ch -> ch == '0')) {
                err = nama + " tidak boleh nol";
            }
            tampilkanPesan(field, pesan, err, normal, merah);
        };

        ((AbstractDocument) field.getDocument()).setDocumentFilter(new DocumentFilter() {
            @Override
            public void insertString(FilterBypass fb, int offset, String text, AttributeSet a)
                    throws BadLocationException {
                replace(fb, offset, 0, text, a);
            }

            @Override
            public void replace(FilterBypass fb, int offset, int length, String text, AttributeSet a)
                    throws BadLocationException {
                if (text != null && !text.isEmpty()) {
                    String err = cekKarakter(text, nama);
                    if (err == null) {
                        StringBuilder baru = new StringBuilder(fb.getDocument().getText(0, fb.getDocument().getLength()));
                        baru.replace(offset, offset + length, text);
                        if (baru.length() > MAKS_DIGIT) err = nama + " maksimal " + MAKS_DIGIT + " digit";
                        else if (baru.length() > 1 && baru.charAt(0) == '0') err = nama + " tidak boleh diawali angka 0";
                    }
                    if (err != null) {
                        Toolkit.getDefaultToolkit().beep();
                        tampilkanPesan(field, pesan, err, normal, merah);
                        return; // input ditolak
                    }
                }
                super.replace(fb, offset, length, text, a);
                evaluasi.run();
            }

            @Override
            public void remove(FilterBypass fb, int offset, int length) throws BadLocationException {
                super.remove(fb, offset, length);
                evaluasi.run();
            }
        });

        field.addFocusListener(new FocusAdapter() {
            @Override
            public void focusLost(FocusEvent e) {
                if (field.getText().trim().isEmpty() && field.isEnabled() && !btnBatalSedangDiklik()) {
                    tampilkanPesan(field, pesan, nama + " wajib diisi", normal, merah);
                }
            }
        });
    }

    /** Mengembalikan pesan kesalahan untuk karakter pertama yang tidak valid, atau null jika semua digit. */
    private String cekKarakter(String text, String nama) {
        for (char c : text.toCharArray()) {
            if (c == '-') return nama + " tidak boleh negatif";
            if (c == '.' || c == ',') return nama + " harus bilangan bulat (tanpa desimal)";
            if (c < '0' || c > '9') return nama + " harus berupa angka";
        }
        return null;
    }

    private void tampilkanPesan(JTextField field, JLabel pesan, String err, Border normal, Border merah) {
        pesan.setText(err == null ? "" : err);
        field.setBorder(err == null ? normal : merah);
    }

    private boolean btnBatalSedangDiklik() {
        return btnBatal != null && btnBatal.getModel().isArmed();
    }

    // ---------- bantu ----------

    private void tambahLabel(String teks, int x, int y) {
        JLabel l = new JLabel(teks);
        l.setBounds(x, y, 100, 25);
        frame.add(l);
    }

    /** Jika sudah login sebagai penjual, semua perintah menu dibatasi ke lapaknya sendiri. */
    private String hanyaLapakSaya() {
        return Sesi.sudahMasuk() ? " AND id_pedagang = " + Sesi.idPedagang() : "";
    }

    private void pilihLapak(int idPedagang) {
        for (int i = 0; i < cmbLapak.getItemCount(); i++) {
            if (cmbLapak.getItemAt(i).id == idPedagang) {
                cmbLapak.setSelectedIndex(i);
                return;
            }
        }
    }

    private static class Input {
        String nama, kategori;
        int idPedagang, stok;
        long harga;
    }

    private Input ambilInput() {
        String nama = txtNama.getText().trim();
        String kategori = (String) cmbKategori.getSelectedItem();
        String hargaStr = txtHarga.getText().trim();
        String stokStr = txtStok.getText().trim();
        Lapak lapak = (Lapak) cmbLapak.getSelectedItem();

        if (nama.isEmpty() || hargaStr.isEmpty() || stokStr.isEmpty()) {
            JOptionPane.showMessageDialog(frame, "Nama, harga, dan stok harus diisi!");
            return null;
        }
        if (lapak == null) {
            JOptionPane.showMessageDialog(frame, "Pilih lapak dulu!");
            return null;
        }
        if (nama.length() > 100) {
            JOptionPane.showMessageDialog(frame, "Nama menu maksimal 100 karakter.");
            return null;
        }
        if (!hargaStr.matches("\\d{1,9}") || !stokStr.matches("\\d{1,9}")) {
            JOptionPane.showMessageDialog(frame, "Harga dan stok harus berupa angka (tidak negatif)!");
            return null;
        }
        long harga = Long.parseLong(hargaStr);
        if (harga <= 0) {
            JOptionPane.showMessageDialog(frame, "Harga harus lebih dari 0!");
            return null;
        }
        Input in = new Input();
        in.nama = nama;
        in.kategori = kategori;
        in.harga = harga;
        in.stok = Integer.parseInt(stokStr);
        in.idPedagang = lapak.id;
        return in;
    }

    private void loadLapak() {
        cmbLapak.removeAllItems();
        try (var c = Db.conn();
             var ps = c.prepareStatement("SELECT id_pedagang, nama_tenant FROM pedagang "
                 + (Sesi.sudahMasuk() ? "WHERE id_pedagang = " + Sesi.idPedagang() + " " : "")
                 + "ORDER BY nama_tenant");
             var rs = ps.executeQuery()) {
            while (rs.next()) {
                cmbLapak.addItem(new Lapak(rs.getInt("id_pedagang"), rs.getString("nama_tenant")));
            }
        } catch (SQLException ex) {
            gagalKoneksi = true;
            JOptionPane.showMessageDialog(frame,
                "Gagal membaca daftar lapak: " + ex.getMessage()
                + "\n\nDatabase : " + Db.url() + "\nUser     : " + Db.user() + "\n" + Db.sumber(),
                "Error", JOptionPane.ERROR_MESSAGE);
        }
    }

    private void loadData() {
        model.setRowCount(0);
        try (var c = Db.conn();
             var ps = c.prepareStatement(
                 "SELECT m.id_menu, m.nama_menu, m.kategori, p.nama_tenant, m.harga, m.stok, "
                 + "(m.gambar IS NOT NULL) AS ada_foto "
                 + "FROM menu m JOIN pedagang p ON p.id_pedagang = m.id_pedagang "
                 + (Sesi.sudahMasuk() ? "WHERE m.id_pedagang = " + Sesi.idPedagang() + " " : "")
                 + "ORDER BY m.nama_menu");
             var rs = ps.executeQuery()) {
            while (rs.next()) {
                model.addRow(new Object[]{rs.getInt("id_menu"), rs.getString("nama_menu"),
                    rs.getString("kategori"), rs.getString("nama_tenant"),
                    rs.getBigDecimal("harga").longValue(), rs.getInt("stok"),
                    rs.getBoolean("ada_foto") ? "Ada" : "-"});
            }
        } catch (SQLException ex) {
            tampilError(ex);
        }
    }

    private void resetForm() {
        idDipilih = -1;
        txtNama.setText("");
        txtHarga.setText("");
        txtStok.setText("");
        cmbKategori.setSelectedIndex(0);
        if (Sesi.sudahMasuk()) pilihLapak(Sesi.idPedagang());
        else if (cmbLapak.getItemCount() > 0) cmbLapak.setSelectedIndex(0);
        gambarBytes = null;
        gambarMime = null;
        gambarBerubah = false;
        tampilkanGambar();
        btnTambah.setEnabled(true);
        btnSimpan.setEnabled(false);
        btnHapus.setEnabled(false);
        btnBatal.setEnabled(false);
        tabel.clearSelection();
    }

    private void tampilError(SQLException ex) {
        JOptionPane.showMessageDialog(frame, "Error database: " + ex.getMessage(),
            "Error", JOptionPane.ERROR_MESSAGE);
    }
}