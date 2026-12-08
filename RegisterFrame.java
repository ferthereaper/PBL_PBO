package PBLPBO;

import java.awt.Color;
import java.awt.Font;

import java.sql.SQLException;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

public class RegisterFrame extends JFrame {

    private JTextField txtUsername;
    private JTextField txtEmail;
    private JPasswordField txtPassword;
    private JPasswordField txtKonfirmasiPassword;

    private JLabel lblErrorUsername;
    private JLabel lblErrorEmail;
    private JLabel lblErrorPassword;
    private JLabel lblErrorKonfirmasi;

    private final LoginFrame induk;

    public RegisterFrame(LoginFrame induk) {
        this.induk = induk;
        setSize(400, 650);
        setTitle("Buat Akun Baru");
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        setLayout(null);

        // Judul
        JLabel lblJudul = new JLabel("Buat Akun Baru", SwingConstants.CENTER);
        lblJudul.setBounds(40, 20, 300, 30);
        add(lblJudul);

        // Deskripsi
        JLabel lblDeskripsi = new JLabel(
                "<html><center>Daftar untuk menikmati layanan Brawijaya Street Food.</center></html>",
                SwingConstants.CENTER);
        lblDeskripsi.setBounds(30, 55, 320, 40);
        add(lblDeskripsi);

        // Username
        JLabel lblUsername = new JLabel("Username");
        lblUsername.setBounds(40, 100, 300, 25);
        add(lblUsername);

        txtUsername = new JTextField();
        txtUsername.setBounds(40, 125, 300, 30);
        add(txtUsername);

        lblErrorUsername = buatLabelError(158);
        add(lblErrorUsername);

        // Email
        JLabel lblEmail = new JLabel("Email");
        lblEmail.setBounds(40, 185, 300, 25);
        add(lblEmail);

        txtEmail = new JTextField();
        txtEmail.setBounds(40, 210, 300, 30);
        add(txtEmail);

        lblErrorEmail = buatLabelError(243);
        add(lblErrorEmail);

        // Password
        JLabel lblPassword = new JLabel("Password");
        lblPassword.setBounds(40, 270, 300, 25);
        add(lblPassword);

        txtPassword = new JPasswordField();
        txtPassword.setBounds(40, 295, 300, 30);
        add(txtPassword);

        lblErrorPassword = buatLabelError(328);
        add(lblErrorPassword);

        // Konfirmasi Password
        JLabel lblKonfirmasi = new JLabel("Konfirmasi Password");
        lblKonfirmasi.setBounds(40, 355, 300, 25);
        add(lblKonfirmasi);

        txtKonfirmasiPassword = new JPasswordField();
        txtKonfirmasiPassword.setBounds(40, 380, 300, 30);
        add(txtKonfirmasiPassword);

        lblErrorKonfirmasi = buatLabelError(413);
        add(lblErrorKonfirmasi);

        // Validasi langsung saat mengetik
        Validator.pasangLive(lblErrorUsername,
                () -> txtUsername.getText(),
                teks -> Validator.username(teks),
                txtUsername);

        Validator.pasangLive(lblErrorEmail,
                () -> txtEmail.getText(),
                teks -> Validator.email(teks),
                txtEmail);

        Validator.pasangLive(lblErrorPassword,
                () -> new String(txtPassword.getPassword()),
                teks -> Validator.password(teks),
                txtPassword);

        // Konfirmasi dicek ulang jika password ATAU konfirmasi berubah
        Validator.pasangLive(lblErrorKonfirmasi,
                () -> new String(txtKonfirmasiPassword.getPassword()),
                teks -> Validator.konfirmasi(
                        new String(txtPassword.getPassword()), teks),
                txtKonfirmasiPassword, txtPassword);

        // Tombol Daftar
        JButton btnDaftar = new JButton("Daftar Sekarang");
        btnDaftar.setBounds(40, 445, 300, 40);

        btnDaftar.addActionListener(e -> {

            String username = txtUsername.getText();
            String email = txtEmail.getText();
            String password = new String(txtPassword.getPassword());
            String konfirmasi = new String(txtKonfirmasiPassword.getPassword());

            // Cek semua kolom, tampilkan semua pesan sekaligus
            String errUsername = Validator.username(username);
            String errEmail = Validator.email(email);
            String errPassword = Validator.password(password);
            String errKonfirmasi = Validator.konfirmasi(password, konfirmasi);

            lblErrorUsername.setText(errUsername);
            lblErrorEmail.setText(errEmail);
            lblErrorPassword.setText(errPassword);
            lblErrorKonfirmasi.setText(errKonfirmasi);

            if (!errUsername.isEmpty() || !errEmail.isEmpty()
                    || !errPassword.isEmpty() || !errKonfirmasi.isEmpty()) {
                return;
            }

            try {
                // Cek data yang sudah terdaftar di database
                boolean ada = false;

                if (DataAkun.cekUsername(username)) {
                    lblErrorUsername.setText("Username sudah digunakan!");
                    ada = true;
                }
                if (DataAkun.cekEmail(email)) {
                    lblErrorEmail.setText("Email sudah digunakan!");
                    ada = true;
                }
                if (ada) {
                    return;
                }

                DataAkun.tambahAkun(username, email, password);
            } catch (SQLException ex) {
                Database.tampilError(this, ex);
                return;
            }

            JOptionPane.showMessageDialog(this,
                    "Pendaftaran berhasil! Silakan login.");

            dispose();
        });

        add(btnDaftar);

        // Tulisan atau
        JLabel lblAtau = new JLabel("atau", SwingConstants.CENTER);
        lblAtau.setBounds(40, 495, 300, 25);
        add(lblAtau);

        // Tombol Tamu
        JButton btnTamu = new JButton("Lihat Menu sebagai Tamu");
        btnTamu.setBounds(40, 525, 300, 35);

        btnTamu.addActionListener(e -> {
            Main.bukaPembeli(null);
            if (induk != null) induk.dispose();
            dispose();
        });

        add(btnTamu);

        // Kembali ke Login
        JLabel lblLogin = new JLabel("Sudah memiliki akun?");
        lblLogin.setBounds(55, 570, 145, 25);
        add(lblLogin);

        JButton btnLogin = new JButton("Masuk di sini");
        btnLogin.setBounds(195, 570, 145, 25);

        btnLogin.addActionListener(e -> {
            dispose();
        });

        add(btnLogin);
    }

    // Membuat label merah untuk pesan error di bawah kolom
    private JLabel buatLabelError(int y) {
        JLabel label = new JLabel("");
        label.setBounds(40, y, 320, 18);
        label.setForeground(Color.RED);
        label.setFont(new Font("Arial", Font.PLAIN, 11));
        return label;
    }
}
