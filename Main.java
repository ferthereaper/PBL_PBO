package PBLPBO;

import javax.swing.SwingUtilities;
import javax.swing.UIManager;

/** Pintu masuk aplikasi + navigasi antar jendela. */
public class Main {

    public static void main(String[] args) {
        try {
            UIManager.setLookAndFeel(UIManager.getCrossPlatformLookAndFeelClassName());
        } catch (Exception ignored) {}
        SwingUtilities.invokeLater(Main::bukaLogin);
    }

    public static void bukaLogin() {
        new LoginFrame().setVisible(true);
    }

    /** akun == null berarti masuk sebagai tamu (guest). */
    public static void bukaPembeli(Akun akun) {
        new BrawijayaPembeli(akun).setVisible(true);
    }

    /** Dipanggil setelah Sesi.masuk(idLapak, namaLapak). */
    public static void bukaPenjual(Akun akun) {
        new PenjualFrame(akun).setVisible(true);
    }

    public static void bukaAdmin(Akun akun) {
        TambahLapak.tampil(akun);
    }
}
