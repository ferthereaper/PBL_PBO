package PBLPBO;

import java.util.ArrayList;
import java.util.List;

/** Satu lapak (pedagang) beserta daftar menunya. */
class PembeliLapak {
    int id;
    String nama, kategori;
    boolean buka = true;
    List<PembeliProduk> menu = new ArrayList<>();

    PembeliLapak(int id, String nama, String kategori) {
        this.id = id;
        this.nama = nama;
        this.kategori = kategori;
    }
}
