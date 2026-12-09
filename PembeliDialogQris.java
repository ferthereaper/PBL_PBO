package PBLPBO;

import static PBLPBO.PembeliUtil.bold;
import static PBLPBO.PembeliUtil.formatWaktu;
import static PBLPBO.PembeliUtil.rp;
import static PBLPBO.PembeliUtil.tengahX;

import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.GridBagLayout;
import java.util.List;
import javax.swing.BorderFactory;
import javax.swing.Box;
import javax.swing.BoxLayout;
import javax.swing.JButton;
import javax.swing.JDialog;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextArea;
import javax.swing.Timer;

/**
 * Dialog pembayaran QRIS (mode demo) dengan hitung mundur 5 menit.
 * Pemakaian: int hasil = new PembeliDialogQris(...).tampilkan();
 */
class PembeliDialogQris extends JDialog {

    static final int BATAL = 0, DIBAYAR = 1, WAKTU_HABIS = 2;

    private int hasil = BATAL;
    private Timer timer;

    PembeliDialogQris(JFrame parent, String no, String waktu, String pemesan, PembeliLapak lapak, int total,
               List<PembeliItemKeranjang> keranjang) {
        super(parent, "Pembayaran QRIS", true);
        setDefaultCloseOperation(JDialog.DISPOSE_ON_CLOSE);

        JPanel p = new JPanel();
        p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS));
        p.setBorder(BorderFactory.createEmptyBorder(15, 20, 15, 20));

        JLabel judul = bold("Selesaikan Pembayaran", 18f);
        JLabel petunjuk = new JLabel("Scan QRIS dan bayar sebelum waktu habis.");
        JLabel lblWaktu = bold(formatWaktu(300), 28f);

        JPanel qr = new JPanel(new GridBagLayout());
        qr.setBorder(BorderFactory.createEtchedBorder());
        qr.add(new JLabel("<html><center>QRIS CONTOH<br>(bukan QR asli)</center></html>"));
        qr.setPreferredSize(new Dimension(200, 200));
        qr.setMaximumSize(new Dimension(200, 200));

        JLabel lblTotalBayar = bold("Total Transaksi: " + rp(total), 14f);

        JLabel langkah = new JLabel("<html><body style='width:320px'>"
                + "1. Buka aplikasi pembayaran (LinkAja, Dana, GoPay, atau e-wallet lainnya).<br>"
                + "2. Scan QRIS, kemudian bayar.</body></html>");
        JLabel demo = new JLabel("<html><body style='width:320px'>"
                + "<b>Mode demo:</b> belum terhubung ke layanan pembayaran. "
                + "Gunakan tombol di bawah untuk mensimulasikan pembayaran.</body></html>");

        StringBuilder sb = new StringBuilder();
        sb.append("No Pesanan : ").append(no).append("\n");
        sb.append("Lapak      : ").append(lapak.nama).append("\n");
        sb.append("Pemesan    : ").append(pemesan).append("\n");
        sb.append("Tanggal    : ").append(waktu).append("\n");
        sb.append("Status     : Menunggu Pembayaran\n\n");
        for (PembeliItemKeranjang it : keranjang) {
            sb.append(it.produk.nama).append(" x").append(it.jumlah)
                    .append("  ").append(rp(it.jumlah * it.produk.harga)).append("\n");
        }
        JTextArea area = new JTextArea(sb.toString());
        area.setEditable(false);
        area.setFont(new Font(Font.MONOSPACED, Font.PLAIN, 12));
        JScrollPane spArea = new JScrollPane(area);
        spArea.setPreferredSize(new Dimension(340, 120));
        spArea.setMaximumSize(new Dimension(340, 120));

        JButton btnBayar = new JButton("Simulasi: Saya Sudah Bayar");
        JButton btnBatal = new JButton("Batalkan Pembayaran");
        JPanel tombol = new JPanel(new FlowLayout(FlowLayout.CENTER, 8, 0));
        tombol.add(btnBayar);
        tombol.add(btnBatal);

        p.add(tengahX(judul));
        p.add(tengahX(petunjuk));
        p.add(Box.createVerticalStrut(5));
        p.add(tengahX(lblWaktu));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(qr));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(lblTotalBayar));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(langkah));
        p.add(Box.createVerticalStrut(6));
        p.add(tengahX(demo));
        p.add(Box.createVerticalStrut(8));
        p.add(tengahX(spArea));
        p.add(Box.createVerticalStrut(10));
        p.add(tengahX(tombol));

                final int[] sisa = {300}; // 5 menit
                timer = new Timer(1000, e -> {
            sisa[0]--;
            lblWaktu.setText(formatWaktu(sisa[0]));
            if (sisa[0] <= 0) {
                hasil = WAKTU_HABIS;
                dispose();
            }
        });
        timer.start();

        btnBayar.addActionListener(e -> {
            hasil = DIBAYAR;
            dispose();
        });
        btnBatal.addActionListener(e -> {
            hasil = BATAL;
            dispose();
        });

        add(new JScrollPane(p));
        setSize(440, 700);
        setLocationRelativeTo(parent);
    }

    /** Tampilkan dialog (menunggu sampai ditutup), lalu kembalikan BATAL / DIBAYAR / WAKTU_HABIS. */
    int tampilkan() {
        setVisible(true);
        timer.stop();
        return hasil;
    }
}
