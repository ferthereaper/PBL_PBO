package PBLPBO;

import java.util.ArrayList;
import java.util.List;

/** Satu lapak (pedagang) beserta daftar menunya. */
class Lapak {
    int id;
    String nama, kategori;
    boolean buka = true;
    List<Produk> menu = new ArrayList<>();

    Lapak(int id, String nama, String kategori) {
        this.id = id;
        this.nama = nama;
        this.kategori = kategori;
    }
}
