package PBLPBO;

/** Dilempar saat stok di database tidak cukup ketika menyimpan pesanan. */
class PembeliStokKurangException extends Exception {
    PembeliStokKurangException(String pesan) {
        super(pesan);
    }
}
