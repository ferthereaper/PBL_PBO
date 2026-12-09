package PBLPBO;

/** Satu baris di keranjang: produk, jumlah, dan catatan pembeli. */
class PembeliItemKeranjang {
    PembeliProduk produk;
    int jumlah = 1;
    String catatan = "";

    PembeliItemKeranjang(PembeliProduk produk) {
        this.produk = produk;
    }
}
