package id.ac.polinema.pbl;

import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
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

            // Validasi format username dan password
            String errUsername = Validator.username(username);
            String errPassword = Validator.password(password);

            frame.setErrorUsername(errUsername);
            frame.setErrorPassword(errPassword);

            if (!errUsername.isEmpty() || !errPassword.isEmpty()) {
                return;
            }

            // Validasi username tidak ditemukan
            if (!DataAkun.cekUsername(username)) {
                frame.setErrorUsername("Username tidak ditemukan!");
                return;
            }

            // Validasi password dan role
            if (DataAkun.cekLogin(username, password, role)) {

                JOptionPane.showMessageDialog(frame,
                        "Login berhasil sebagai " + role
                                + " (" + username + ")");

            } else {

                frame.setErrorPassword(
                        "Password atau Role yang dimasukkan salah!");
            }

        } else if (cmd.equals("GUEST")) {

            JOptionPane.showMessageDialog(frame, "Masuk sebagai Tamu");

        } else if (cmd.equals("REGISTER")) {

            RegisterFrame daftar = new RegisterFrame();
            daftar.setVisible(true);
        }
    }
}
