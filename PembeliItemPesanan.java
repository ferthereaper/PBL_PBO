package PBLPBO;

/** Satu baris item pada pesanan yang sudah tersimpan. */
class PembeliItemPesanan {
    String nama, catatan;
    int jumlah, harga;

    PembeliItemPesanan(String nama, int jumlah, int harga, String catatan) {
        this.nama = nama;
        this.jumlah = jumlah;
        this.harga = harga;
        this.catatan = catatan;
    }

    int subtotal() {
        return jumlah * harga;
    }
}

