package PBLPBO;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.sql.SQLException;
import javax.swing.JOptionPane;

public class LoginAction implements ActionListener {

    private LoginFrame frame;

    public LoginAction(LoginFrame frame) {
        this.frame = frame;
    }

    @Override
    public void actionPerformed(ActionEvent e) {

        String cmd = e.getActionCommand();

        if (cmd.equals("LOGIN")) {

            String username = frame.getUsername();
            String password = frame.getPassword();
            String role = frame.getRole();

            // Hapus pesan error sebelumnya
            frame.clearError();

            // Validasi format username; password cukup tidak kosong
            // (aturan format password berlaku saat pendaftaran, bukan saat login,
            // supaya akun lama dari database tetap bisa masuk)
            String errUsername = Validator.username(username);
            String errPassword = password.isEmpty() ? "Password harus diisi!" : "";

            frame.setErrorUsername(errUsername);
            frame.setErrorPassword(errPassword);

            if (!errUsername.isEmpty() || !errPassword.isEmpty()) {
                return;
            }

            try {
                // Validasi username tidak ditemukan
                Akun akun = DataAkun.cariAkun(username);
                if (akun == null) {
                    frame.setErrorUsername("Username tidak ditemukan!");
                    return;
                }

                // Validasi password dan role
                if (!DataAkun.cekLogin(akun, password, role)) {
                    frame.setErrorPassword("Password atau Role yang dimasukkan salah!");
                    return;
                }

                bukaHalaman(akun);

            } catch (SQLException ex) {
                Database.tampilError(frame, ex);
            }

        } else if (cmd.equals("GUEST")) {

            Main.bukaPembeli(null);
            frame.dispose();

        } else if (cmd.equals("REGISTER")) {

            RegisterFrame daftar = new RegisterFrame(frame);
            daftar.setVisible(true);
        }
    }

    // Arahkan ke halaman sesuai peran akun
    private void bukaHalaman(Akun akun) throws SQLException {
        switch (akun.peran) {
            case "pelanggan":
                Main.bukaPembeli(akun);
                frame.dispose();
                break;
            case "admin":
                Main.bukaAdmin(akun);
                frame.dispose();
                break;
            default: { // pedagang -> hubungkan ke lapaknya
                DataAkun.LapakAkun lapak = DataAkun.cariLapak(akun.id);
                if (lapak == null) {
                    JOptionPane.showMessageDialog(frame,
                            "Akun penjual ini belum terhubung ke lapak mana pun.\n"
                            + "Hubungi admin untuk mendaftarkan lapaknya.");
                    break;
                }
                Sesi.masuk(lapak.id, lapak.nama);
                Main.bukaPenjual(akun);
                frame.dispose();
                break;
            }
        }
    }
}
