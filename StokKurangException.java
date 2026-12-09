package PBLPBO;

/** Dilempar saat stok di database tidak cukup ketika menyimpan pesanan. */
class StokKurangException extends Exception {
    StokKurangException(String pesan) {
        super(pesan);
    }
}
