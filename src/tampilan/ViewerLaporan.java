package tampilan;

import java.awt.BorderLayout;
import java.awt.event.ActionEvent;
import java.awt.event.ActionListener;
import java.io.File;
import java.lang.reflect.Field;
import javax.swing.JButton;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JOptionPane;
import javax.swing.filechooser.FileNameExtensionFilter;
import net.sf.jasperreports.engine.JasperExportManager;
import net.sf.jasperreports.engine.JasperPrint;
import net.sf.jasperreports.swing.JRViewer;
import net.sf.jasperreports.swing.JRViewerToolbar;

/**
 * Penampil laporan kustom.
 * - Tombol Save (disket) di toolbar menyimpan ke PDF.
 * - Setelah berhasil: muncul pesan "Report berhasil disimpan!",
 *   lalu saat OK ditekan, jendela laporan otomatis tertutup.
 */
public class ViewerLaporan {

    public static void tampilkan(JasperPrint print) {
        tampilkan(print, "Preview Laporan");
    }

    public static void tampilkan(JasperPrint print, String judul) {
        JFrame frame = new JFrame(judul);
        JRViewer viewer = new JRViewer(print);
        gantiAksiSimpan(viewer, frame, print);
        frame.getContentPane().add(viewer, BorderLayout.CENTER);
        frame.setDefaultCloseOperation(JFrame.DISPOSE_ON_CLOSE);
        frame.setSize(1000, 750);
        frame.setLocationRelativeTo(null);
        frame.setVisible(true);
    }

    /** Mengganti aksi tombol Save bawaan JasperViewer dengan aksi simpan PDF kita. */
    private static void gantiAksiSimpan(JRViewer viewer, final JFrame frame, final JasperPrint print) {
        try {
            Field fToolbar = JRViewer.class.getDeclaredField("tlbToolBar");
            fToolbar.setAccessible(true);
            Object toolbar = fToolbar.get(viewer);

            Field fSave = JRViewerToolbar.class.getDeclaredField("btnSave");
            fSave.setAccessible(true);
            JButton btnSave = (JButton) fSave.get(toolbar);

            for (ActionListener l : btnSave.getActionListeners()) {
                btnSave.removeActionListener(l);
            }
            btnSave.addActionListener(new ActionListener() {
                @Override
                public void actionPerformed(ActionEvent e) {
                    simpanPdf(frame, print);
                }
            });
        } catch (Exception ex) {
            // Jika gagal, tombol Save bawaan tetap dipakai (tanpa pesan otomatis)
            ex.printStackTrace();
        }
    }

    private static void simpanPdf(JFrame frame, JasperPrint print) {
        JFileChooser fc = new JFileChooser();
        fc.setDialogTitle("Simpan Laporan sebagai PDF");
        fc.setAcceptAllFileFilterUsed(false);
        fc.setFileFilter(new FileNameExtensionFilter("PDF (*.pdf)", "pdf"));
        fc.setSelectedFile(new File("laporan.pdf"));
        if (fc.showSaveDialog(frame) != JFileChooser.APPROVE_OPTION) {
            return;
        }

        File file = fc.getSelectedFile();
        if (!file.getName().toLowerCase().endsWith(".pdf")) {
            file = new File(file.getAbsolutePath() + ".pdf");
        }
        if (file.exists()) {
            int jawab = JOptionPane.showConfirmDialog(frame,
                    "File sudah ada:\n" + file.getName() + "\nTimpa file tersebut?",
                    "Konfirmasi", JOptionPane.YES_NO_OPTION, JOptionPane.WARNING_MESSAGE);
            if (jawab != JOptionPane.YES_OPTION) {
                return;
            }
        }

        try {
            JasperExportManager.exportReportToPdfFile(print, file.getAbsolutePath());
            JOptionPane.showMessageDialog(frame,
                    "Report berhasil disimpan!\n" + file.getAbsolutePath(),
                    "Berhasil", JOptionPane.INFORMATION_MESSAGE);
            frame.dispose();   // report otomatis tertutup setelah OK
        } catch (Throwable e) {
            JOptionPane.showMessageDialog(frame,
                    "Report gagal disimpan: " + e.getMessage(),
                    "Error", JOptionPane.ERROR_MESSAGE);
        }
    }
}