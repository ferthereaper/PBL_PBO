package PBLPBO;

/** Satu baris di keranjang: produk, jumlah, dan catatan pembeli. */
class ItemKeranjang {
    Produk produk;
    int jumlah = 1;
    String catatan = "";

    ItemKeranjang(Produk produk) {
        this.produk = produk;
    }
}
