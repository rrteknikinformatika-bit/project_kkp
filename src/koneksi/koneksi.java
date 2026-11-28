package koneksi;

import java.io.File;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Properties;
import javax.swing.JOptionPane;
import org.sqlite.Function;
import org.sqlite.SQLiteConfig;

/**
 * Koneksi database SQLite (embedded).
 * File database: <folder aplikasi>/data/kkp.db
 *  - dijalankan dari .jar/.exe : folder tempat .jar berada
 *  - dijalankan dari NetBeans  : folder project
 */
public class koneksi {
    public Connection koneksi;
    public static Statement stm;

    private static File lokasiDatabase() {
        File base;
        try {
            File sumber = new File(koneksi.class.getProtectionDomain()
                    .getCodeSource().getLocation().toURI());
            base = sumber.isFile() ? sumber.getParentFile()
                                   : new File(System.getProperty("user.dir"));
        } catch (Exception e) {
            base = new File(System.getProperty("user.dir"));
        }
        return new File(new File(base, "data"), "kkp.db");
    }

    public Connection connect(){
        File db = lokasiDatabase();
        if (!db.exists()) {
            JOptionPane.showMessageDialog(null,
                    "File database tidak ditemukan:\n" + db.getAbsolutePath()
                    + "\n\nPastikan folder 'data' (berisi kkp.db) berada di samping file .jar/.exe.",
                    "Database Tidak Ditemukan", JOptionPane.ERROR_MESSAGE);
            System.exit(1);
        }
        try{
            Class.forName("org.sqlite.JDBC");

            SQLiteConfig cfg = new SQLiteConfig();
            cfg.enforceForeignKeys(true);                              // seperti MySQL InnoDB
            cfg.setBusyTimeout(5000);                                  // tunggu 5 detik jika DB sibuk
            cfg.setJournalMode(SQLiteConfig.JournalMode.WAL);          // aman untuk banyak koneksi
            cfg.setSynchronous(SQLiteConfig.SynchronousMode.NORMAL);
            Properties p = cfg.toProperties();
            p.setProperty("date_class", "TEXT");                       // tanggal disimpan sebagai teks
            p.setProperty("date_string_format", "yyyy-MM-dd");         // contoh: 2026-11-28

            koneksi = DriverManager.getConnection("jdbc:sqlite:" + db.getAbsolutePath(), p);

            // Agar query report Hasil (STR_TO_DATE ala MySQL) tetap jalan di SQLite
            Function.create(koneksi, "STR_TO_DATE", new Function() {
                @Override
                protected void xFunc() throws SQLException {
                    String teks = value_text(0);
                    if (teks == null) result(); else result(teks);
                }
            });
            System.out.println("berhasil koneksi database SQLite: " + db.getAbsolutePath());
        }
        catch (ClassNotFoundException ex){
            System.out.println("gagal koneksi, driver SQLite tidak ditemukan: " + ex);
        }
        catch (SQLException ex){
            System.out.println("gagal koneksi database: " + ex);
        }
        return koneksi;
    }
}
