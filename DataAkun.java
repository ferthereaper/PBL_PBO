
package id.ac.polinema.pbl;

public class DataAkun {

    private static String[] username = new String[100];
    private static String[] email = new String[100];
    private static String[] password = new String[100];
    private static String[] role = new String[100];

    private static int jumlahAkun = 0;

    public static boolean tambahAkun(String user, String mail, String pass) {

        if (jumlahAkun >= 100) {
            return false;
        }

        if (cekUsername(user) || cekEmail(mail)) {
            return false;
        }

        username[jumlahAkun] = user;
        email[jumlahAkun] = mail;
        password[jumlahAkun] = pass;
        role[jumlahAkun] = "Pembeli";

        jumlahAkun++;

        return true;
    }

    public static boolean cekUsername(String user) {
        for (int i = 0; i < jumlahAkun; i++) {
            if (username[i].equals(user)) {
                return true;
            }
        }

        return false;
    }

    public static boolean cekEmail(String mail) {
        for (int i = 0; i < jumlahAkun; i++) {
            if (email[i].equalsIgnoreCase(mail)) {
                return true;
            }
        }

        return false;
    }

    public static boolean cekLogin(String user, String pass, String selectedRole) {
        for (int i = 0; i < jumlahAkun; i++) {
            if (username[i].equals(user)
                    && password[i].equals(pass)
                    && role[i].equals(selectedRole)) {
                return true;
            }
        }

        return false;
    }
}
