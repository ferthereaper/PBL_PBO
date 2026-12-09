package PBLPBO;

import java.util.ArrayList;
import java.util.List;

/** Pesanan yang sudah dibuat (dipakai untuk halaman Riwayat). */
class PembeliPesanan {
    String noPesanan, lapak, pemesan, waktu, status;
    int total;
    List<PembeliItemPesanan> item = new ArrayList<>();
}

