package PBLPBO;

/** Data akun yang sedang login (diambil dari tabel pengguna). */
public class Akun {

    public final int id;
    public final String username;
    public final String email;
    public final String peran;      // nilai enum database: pelanggan | pedagang | admin

    final String kataSandi;         // hash bcrypt, hanya untuk verifikasi login

    Akun(int id, String username, String email, String peran, String kataSandi) {
        this.id = id;
        this.username = username;
        this.email = email;
        this.peran = peran;
        this.kataSandi = kataSandi;
    }

    /** Pilihan "Masuk sebagai" di LoginFrame -> nilai enum peran di database. */
    public static String peranDb(String pilihan) {
        if ("Admin".equals(pilihan)) return "admin";
        if ("Penjual".equals(pilihan)) return "pedagang";
        return "pelanggan"; // Pembeli
    }
}
