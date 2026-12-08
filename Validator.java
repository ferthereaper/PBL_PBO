package id.ac.polinema.pbl;

import java.util.function.Function;
import java.util.function.Supplier;
import javax.swing.JLabel;
import javax.swing.event.DocumentEvent;
import javax.swing.event.DocumentListener;
import javax.swing.text.JTextComponent;

public class Validator {

    // Setiap method mengembalikan pesan kesalahan.
    // Jika data sudah benar, hasilnya "" (kosong).

    public static String username(String user) {
        if (user.isEmpty()) {
            return "Username harus diisi!";
        }
        if (user.contains(" ")) {
            return "Username tidak boleh mengandung spasi!";
        }
        if (!user.matches("[a-zA-Z0-9._]+")) {
            return "Hanya boleh huruf, angka, titik, dan garis bawah!";
        }
        if (user.length() < 3) {
            return "Username minimal 3 karakter!";
        }
        if (user.length() > 30) {
            return "Username maksimal 30 karakter!";
        }
        if (!Character.isLetter(user.charAt(0))) {
            return "Username harus diawali huruf!";
        }
        return "";
    }

    public static String email(String mail) {
        if (mail.isEmpty()) {
            return "Email harus diisi!";
        }
        if (mail.contains(" ")) {
            return "Email tidak boleh mengandung spasi!";
        }
        if (!mail.contains("@")) {
            return "Email harus mengandung tanda @!";
        }
        if (mail.indexOf('@') != mail.lastIndexOf('@')) {
            return "Email hanya boleh memiliki satu tanda @!";
        }
        if (mail.startsWith("@")) {
            return "Email harus diawali nama sebelum tanda @!";
        }

        String domain = mail.substring(mail.indexOf('@') + 1);

        if (domain.isEmpty()) {
            return "Email harus memiliki domain setelah tanda @!";
        }
        if (!domain.contains(".")) {
            return "Domain harus mengandung titik, contoh: gmail.com";
        }
        if (!mail.matches("[A-Za-z0-9._%+-]+@[A-Za-z0-9-]+(\\.[A-Za-z0-9-]+)*\\.[A-Za-z]{2,}")) {
            return "Format email tidak valid! Contoh: nama@gmail.com";
        }
        return "";
    }

    public static String password(String pass) {
        if (pass.isEmpty()) {
            return "Password harus diisi!";
        }
        if (pass.contains(" ")) {
            return "Password tidak boleh mengandung spasi!";
        }
        if (pass.length() < 8) {
            return "Password minimal 8 karakter!";
        }
        if (pass.length() > 30) {
            return "Password maksimal 30 karakter!";
        }
        if (!pass.matches(".*[A-Za-z].*")) {
            return "Password harus mengandung huruf!";
        }
        if (!pass.matches(".*[0-9].*")) {
            return "Password harus mengandung angka!";
        }
        return "";
    }

    public static String konfirmasi(String pass, String konfirmasi) {
        if (konfirmasi.isEmpty()) {
            return "Konfirmasi password harus diisi!";
        }
        if (!pass.equals(konfirmasi)) {
            return "Konfirmasi password tidak sesuai!";
        }
        return "";
    }

    // Memasang validasi langsung (saat pengguna mengetik).
    // label   : tempat pesan kesalahan ditampilkan
    // nilai   : cara mengambil isi kolom
    // aturan  : method validasi yang dipakai
    // pemicu  : kolom yang jika berubah, validasi dijalankan ulang
    public static void pasangLive(JLabel label, Supplier<String> nilai,
            Function<String, String> aturan, JTextComponent... pemicu) {

        DocumentListener listener = new DocumentListener() {
            @Override
            public void insertUpdate(DocumentEvent e) {
                cek();
            }

            @Override
            public void removeUpdate(DocumentEvent e) {
                cek();
            }

            @Override
            public void changedUpdate(DocumentEvent e) {
                cek();
            }

            private void cek() {
                String teks = nilai.get();

                // kolom kosong tidak diberi peringatan saat mengetik,
                // peringatan "harus diisi" muncul ketika tombol diklik
                if (teks.isEmpty()) {
                    label.setText("");
                } else {
                    label.setText(aturan.apply(teks));
                }
            }
        };

        for (JTextComponent k : pemicu) {
            k.getDocument().addDocumentListener(listener);
        }
    }
}