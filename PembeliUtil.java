package PBLPBO;

import java.awt.Component;
import java.awt.Font;
import java.awt.GridBagConstraints;
import java.awt.GridBagLayout;
import java.text.NumberFormat;
import java.time.format.DateTimeFormatter;
import java.util.Locale;
import javax.swing.JComponent;
import javax.swing.JLabel;
import javax.swing.JPanel;

/** Fungsi pembantu untuk tampilan dan format yang dipakai halaman pembeli. */
final class PembeliUtil {

    static final DateTimeFormatter FMT_WAKTU =
            DateTimeFormatter.ofPattern("dd MMM yyyy HH:mm", Locale.forLanguageTag("id-ID"));

    private PembeliUtil() { }

    /** 300 detik -> "05:00" */
    static String formatWaktu(int detik) {
        return String.format("%02d:%02d", detik / 60, detik % 60);
    }

    /** 15000 -> "Rp 15.000" */
    static String rp(int n) {
        return "Rp " + NumberFormat.getNumberInstance(Locale.forLanguageTag("id-ID")).format(n);
    }

    static JLabel bold(String teks, float ukuran) {
        JLabel l = new JLabel(teks);
        l.setFont(l.getFont().deriveFont(Font.BOLD, ukuran));
        return l;
    }

    // taruh komponen di tengah secara vertikal, rata kiri
    static JPanel tengah(JComponent c) {
        JPanel p = new JPanel(new GridBagLayout());
        GridBagConstraints g = new GridBagConstraints();
        g.anchor = GridBagConstraints.WEST;
        g.weightx = 1;
        p.add(c, g);
        return p;
    }

    // rata tengah untuk BoxLayout vertikal
    static JComponent tengahX(JComponent c) {
        c.setAlignmentX(Component.CENTER_ALIGNMENT);
        return c;
    }
}
