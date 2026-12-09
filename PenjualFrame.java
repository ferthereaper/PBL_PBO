package PBLPBO;

import javax.swing.JButton;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JOptionPane;
import javax.swing.SwingConstants;

/** Menu utama penjual: pintu ke Kelola Menu, Daftar Pesanan, Kasir, dan Pendapatan milik lapaknya. */
public class PenjualFrame extends JFrame {

    private MenuForm menuForm;
    private PesananForm pesananForm;
    private KasirForm kasirForm;
    private PendapatanForm pendapatanForm;
    private RiwayatForm riwayatForm;

    public PenjualFrame(Akun akun) {
        setSize(400, 470);
        setTitle("Brawijaya Street Food - Penjual");
        setLocationRelativeTo(null);
        setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
        setLayout(null);

        JLabel lblJudul = new JLabel("Halaman Penjual", SwingConstants.CENTER);
        lblJudul.setBounds(40, 20, 300, 30);
        add(lblJudul);

        JLabel lblLapak = new JLabel("Lapak : " + Sesi.namaLapak());
        lblLapak.setBounds(40, 65, 300, 25);
        add(lblLapak);

        JLabel lblUser = new JLabel("Login : " + akun.username);
        lblUser.setBounds(40, 90, 300, 25);
        add(lblUser);

        JButton btnMenu = new JButton("Kelola Menu");
        btnMenu.setBounds(40, 135, 300, 35);
        btnMenu.addActionListener(e -> bukaMenu());
        add(btnMenu);

        JButton btnPesanan = new JButton("Daftar Pesanan");
        btnPesanan.setBounds(40, 180, 300, 35);
        btnPesanan.addActionListener(e -> bukaPesanan());
        add(btnPesanan);

        JButton btnKasir = new JButton("Kasir (Tunai)");
        btnKasir.setBounds(40, 225, 300, 35);
        btnKasir.addActionListener(e -> bukaKasir());
        add(btnKasir);

        JButton btnPendapatan = new JButton("Pendapatan");
        btnPendapatan.setBounds(40, 270, 300, 35);
        btnPendapatan.addActionListener(e -> bukaPendapatan());
        add(btnPendapatan);

        JButton btnRiwayat = new JButton("Riwayat");
        btnRiwayat.setBounds(40, 315, 300, 35);
        btnRiwayat.addActionListener(e -> bukaRiwayat());
        add(btnRiwayat);

        JButton btnKeluar = new JButton("Keluar");
        btnKeluar.setBounds(40, 370, 300, 30);
        btnKeluar.addActionListener(e -> keluar());
        add(btnKeluar);

        getRootPane().setDefaultButton(btnPesanan);
    }

    private void bukaMenu() {
        if (menuForm != null && menuForm.frame() != null && menuForm.frame().isDisplayable()) {
            menuForm.frame().toFront();
            return;
        }
        menuForm = new MenuForm();
        menuForm.tampil();
    }

    private void bukaPesanan() {
        if (pesananForm != null && pesananForm.frame() != null && pesananForm.frame().isDisplayable()) {
            pesananForm.frame().toFront();
            return;
        }
        pesananForm = new PesananForm();
        pesananForm.tampil();
    }

    private void bukaKasir() {
        if (kasirForm != null && kasirForm.frame() != null && kasirForm.frame().isDisplayable()) {
            kasirForm.frame().toFront();
            return;
        }
        kasirForm = new KasirForm();
        kasirForm.tampil();
    }

    private void bukaPendapatan() {
        if (pendapatanForm != null && pendapatanForm.frame() != null && pendapatanForm.frame().isDisplayable()) {
            pendapatanForm.frame().toFront();
            return;
        }
        pendapatanForm = new PendapatanForm();
        pendapatanForm.tampil();
    }

    private void bukaRiwayat() {
        if (riwayatForm != null && riwayatForm.frame() != null && riwayatForm.frame().isDisplayable()) {
            riwayatForm.frame().toFront();
            return;
        }
        riwayatForm = new RiwayatForm();
        riwayatForm.tampil();
    }

    private void keluar() {
        int ok = JOptionPane.showConfirmDialog(this, "Keluar dari akun penjual?",
                "Keluar", JOptionPane.YES_NO_OPTION);
        if (ok != JOptionPane.YES_OPTION) return;
        if (menuForm != null && menuForm.frame() != null) menuForm.frame().dispose();
        if (pesananForm != null && pesananForm.frame() != null) pesananForm.frame().dispose();
        if (kasirForm != null && kasirForm.frame() != null) kasirForm.frame().dispose();
        if (pendapatanForm != null && pendapatanForm.frame() != null) pendapatanForm.frame().dispose();
        Sesi.keluar();
        Main.bukaLogin();
        dispose();
    }
}
