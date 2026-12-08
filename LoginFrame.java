package id.ac.polinema.pbl;

import java.awt.Color;
import java.awt.Font;

import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JComboBox;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPasswordField;
import javax.swing.JTextField;
import javax.swing.SwingConstants;

public class LoginFrame extends JFrame {

    private JTextField txtUsername;
    private JPasswordField txtPassword;
    private JComboBox<String> cmbRole;

    private JLabel lblErrorUsername;
    private JLabel lblErrorPassword;

    public LoginFrame() {
        setSize(400, 540);
        setTitle("Brawijaya Street Food");
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(null);

        // Judul
        JLabel lblJudul = new JLabel("Selamat Datang!", SwingConstants.CENTER);
        lblJudul.setBounds(40, 20, 300, 30);
        add(lblJudul);

        // Deskripsi
        JLabel lblDeskripsi = new JLabel(
                "<html><center>Masuk ke akunmu untuk mengakses layanan Brawijaya Street Food.</center></html>",
                SwingConstants.CENTER);
        lblDeskripsi.setBounds(40, 55, 300, 40);
        add(lblDeskripsi);

        // Username
        JLabel lblUsername = new JLabel("Username");
        lblUsername.setBounds(40, 110, 300, 25);
        add(lblUsername);

        txtUsername = new JTextField();
        txtUsername.setBounds(40, 135, 300, 25);
        add(txtUsername);

        // Pesan error username
        lblErrorUsername = new JLabel("");
        lblErrorUsername.setBounds(40, 160, 320, 18);
        lblErrorUsername.setForeground(Color.RED);
        lblErrorUsername.setFont(new Font("Arial", Font.PLAIN, 11));
        add(lblErrorUsername);

        // Password
        JLabel lblPassword = new JLabel("Password");
        lblPassword.setBounds(40, 185, 300, 25);
        add(lblPassword);

        txtPassword = new JPasswordField();
        txtPassword.setBounds(40, 210, 300, 25);
        add(txtPassword);

        // Pesan error password
        lblErrorPassword = new JLabel("");
        lblErrorPassword.setBounds(40, 235, 320, 18);
        lblErrorPassword.setForeground(Color.RED);
        lblErrorPassword.setFont(new Font("Arial", Font.PLAIN, 11));
        add(lblErrorPassword);

        // Validasi langsung saat mengetik
        Validator.pasangLive(lblErrorUsername,
                () -> txtUsername.getText(),
                teks -> Validator.username(teks),
                txtUsername);

        Validator.pasangLive(lblErrorPassword,
                () -> new String(txtPassword.getPassword()),
                teks -> Validator.password(teks),
                txtPassword);

        // Checkbox untuk menampilkan password
        JCheckBox chkLihat = new JCheckBox("Tampilkan password");
        chkLihat.setBounds(40, 260, 300, 20);

        char defaultEcho = txtPassword.getEchoChar();

        chkLihat.addActionListener(e -> {
            if (chkLihat.isSelected()) {
                txtPassword.setEchoChar((char) 0);
            } else {
                txtPassword.setEchoChar(defaultEcho);
            }
        });

        add(chkLihat);

        // Masuk sebagai
        JLabel lblRole = new JLabel("Masuk sebagai");
        lblRole.setBounds(40, 290, 300, 25);
        add(lblRole);

        cmbRole = new JComboBox<>(new String[]{"Pembeli", "Penjual", "Admin"});
        cmbRole.setBounds(40, 315, 300, 25);
        add(cmbRole);

        // Tombol
        LoginAction action = new LoginAction(this);

        JButton btnMasuk = new JButton("Masuk");
        btnMasuk.setBounds(40, 350, 300, 30);
        btnMasuk.setActionCommand("LOGIN");
        btnMasuk.addActionListener(action);
        add(btnMasuk);

        JLabel lblAtau = new JLabel("atau", SwingConstants.CENTER);
        lblAtau.setBounds(40, 390, 300, 20);
        add(lblAtau);

        JButton btnTamu = new JButton("Jelajahi Menu sebagai Tamu");
        btnTamu.setBounds(40, 415, 300, 30);
        btnTamu.setActionCommand("GUEST");
        btnTamu.addActionListener(action);
        add(btnTamu);

        // Daftar
        JLabel lblDaftar = new JLabel("Belum memiliki akun?");
        lblDaftar.setBounds(60, 455, 150, 25);
        add(lblDaftar);

        JButton btnDaftar = new JButton("Daftar sekarang");
        btnDaftar.setBounds(200, 455, 140, 25);
        btnDaftar.setActionCommand("REGISTER");
        btnDaftar.addActionListener(action);
        add(btnDaftar);
    }

    // Getter (tanpa trim, agar spasi ikut terdeteksi oleh validasi)
    public String getUsername() {
        return txtUsername.getText();
    }

    public String getPassword() {
        return new String(txtPassword.getPassword());
    }

    public String getRole() {
        return (String) cmbRole.getSelectedItem();
    }

    // Menampilkan pesan error username
    public void setErrorUsername(String pesan) {
        lblErrorUsername.setText(pesan);
    }

    // Menampilkan pesan error password
    public void setErrorPassword(String pesan) {
        lblErrorPassword.setText(pesan);
    }

    // Menghapus semua pesan error
    public void clearError() {
        lblErrorUsername.setText("");
        lblErrorPassword.setText("");
    }
}
