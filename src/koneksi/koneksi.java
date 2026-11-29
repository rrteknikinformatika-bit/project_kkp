package koneksi;

import java.io.File;
import java.nio.file.Files;
import java.sql.Connection;
import java.sql.DriverManager;
import java.sql.ResultSet;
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
            migrasiRevisi(koneksi, db);   // otomatis menyesuaikan database lama (hanya jika perlu)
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

    // ------------------------------------------------------------------
    //  MIGRASI OTOMATIS (revisi dosen pembimbing)
    //  - hapus tabel absen_admin & jadwal
    //  - tabel penugasan: kolom idjdwl dihapus (tggl = tanggal penugasan)
    //  Hanya berjalan jika database masih memakai struktur lama, dan
    //  otomatis membuat cadangan: data/kkp_cadangan_sebelum_revisi.db
    // ------------------------------------------------------------------
    private static boolean sudahDiperiksa = false;

    private static boolean perluMigrasi(Connection c) throws SQLException {
        try (Statement s = c.createStatement()) {
            try (ResultSet rs = s.executeQuery("SELECT COUNT(*) FROM sqlite_master WHERE type='table' AND name IN ('jadwal','absen_admin')")) {
                if (rs.next() && rs.getInt(1) > 0) return true;
            }
            try (ResultSet rs = s.executeQuery("PRAGMA table_info(penugasan)")) {
                while (rs.next()) {
                    if ("idjdwl".equalsIgnoreCase(rs.getString("name"))) return true;
                }
            }
        }
        return false;
    }

    private static synchronized void migrasiRevisi(Connection c, File db) {
        if (sudahDiperiksa) return;
        try {
            if (!perluMigrasi(c)) { sudahDiperiksa = true; return; }

            // 1. cadangan
            try (Statement s = c.createStatement()) { s.execute("PRAGMA wal_checkpoint(TRUNCATE)"); }
            File cadangan = new File(db.getParentFile(), "kkp_cadangan_sebelum_revisi.db");
            if (!cadangan.exists()) Files.copy(db.toPath(), cadangan.toPath());

            // 2. migrasi (relasi dimatikan sementara, lalu dinyalakan lagi)
            try (Statement s = c.createStatement()) { s.execute("PRAGMA foreign_keys = OFF"); }
            c.setAutoCommit(false);
            try (Statement s = c.createStatement()) {
                s.executeUpdate("DROP TABLE IF EXISTS absen_admin");
                s.executeUpdate("CREATE TABLE penugasan_baru ("
                        + "idpngsn TEXT COLLATE NOCASE NOT NULL PRIMARY KEY, "
                        + "idprmhnn TEXT COLLATE NOCASE NOT NULL REFERENCES permohonan(idprmhnn), "
                        + "nmpmhn TEXT COLLATE NOCASE NOT NULL, notelp TEXT COLLATE NOCASE NOT NULL, "
                        + "alm TEXT COLLATE NOCASE NOT NULL, jns TEXT COLLATE NOCASE DEFAULT NULL, "
                        + "kec TEXT COLLATE NOCASE NOT NULL, kel TEXT COLLATE NOCASE NOT NULL, "
                        + "vlm TEXT COLLATE NOCASE NOT NULL, haktanah TEXT COLLATE NOCASE NOT NULL, "
                        + "tggl TEXT COLLATE NOCASE NOT NULL, "
                        + "idptgs TEXT COLLATE NOCASE NOT NULL REFERENCES tugas(idptgs), "
                        + "nmptgs TEXT COLLATE NOCASE NOT NULL, nip TEXT COLLATE NOCASE NOT NULL, "
                        + "notlp TEXT COLLATE NOCASE NOT NULL)");
                s.executeUpdate("INSERT INTO penugasan_baru (idpngsn, idprmhnn, nmpmhn, notelp, alm, jns, kec, kel, vlm, haktanah, tggl, idptgs, nmptgs, nip, notlp) "
                        + "SELECT idpngsn, idprmhnn, nmpmhn, notelp, alm, jns, kec, kel, vlm, haktanah, tggl, idptgs, nmptgs, nip, notlp FROM penugasan");
                s.executeUpdate("DROP TABLE penugasan");
                s.executeUpdate("ALTER TABLE penugasan_baru RENAME TO penugasan");
                s.executeUpdate("CREATE INDEX idx_pngsn_ptgs ON penugasan(idptgs)");
                s.executeUpdate("CREATE INDEX idx_pngsn_prmhnn ON penugasan(idprmhnn)");
                s.executeUpdate("DROP TABLE IF EXISTS jadwal");
                c.commit();
            } catch (SQLException ex) {
                c.rollback();
                throw ex;
            } finally {
                c.setAutoCommit(true);
                try (Statement s = c.createStatement()) { s.execute("PRAGMA foreign_keys = ON"); }
            }
            sudahDiperiksa = true;
            System.out.println("migrasi database revisi selesai. Cadangan: " + cadangan.getAbsolutePath());
        } catch (Exception ex) {
            JOptionPane.showMessageDialog(null,
                    "Penyesuaian database gagal: " + ex.getMessage()
                    + "\n\nDatabase lama tidak diubah. Cadangan ada di folder data.",
                    "Migrasi Database", JOptionPane.ERROR_MESSAGE);
        }
    }
}
