package PBLPBO;

class Produk {
    int id;
    String nama, kategori;
    int harga, stok;

    Produk(int id, String nama, String kategori, int harga, int stok) {
        this.id = id;
        this.nama = nama;
        this.kategori = kategori;
        this.harga = harga;
        this.stok = stok;
    }
}
