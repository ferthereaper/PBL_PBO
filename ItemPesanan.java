package PBLPBO;

/** Satu baris item pada pesanan yang sudah tersimpan. */
class ItemPesanan {
    String nama, catatan;
    int jumlah, harga;

    ItemPesanan(String nama, int jumlah, int harga, String catatan) {
        this.nama = nama;
        this.jumlah = jumlah;
        this.harga = harga;
        this.catatan = catatan;
    }

    int subtotal() {
        return jumlah * harga;
    }
}

