package modmedic;

import java.awt.BorderLayout;
import java.awt.Color;
import java.awt.Dimension;
import java.awt.FlowLayout;
import java.awt.Font;
import java.awt.datatransfer.DataFlavor;
import java.io.File;
import java.util.List;
import java.util.concurrent.ExecutionException;
import javax.swing.BorderFactory;
import javax.swing.JButton;
import javax.swing.JCheckBox;
import javax.swing.JEditorPane;
import javax.swing.JFileChooser;
import javax.swing.JFrame;
import javax.swing.JLabel;
import javax.swing.JPanel;
import javax.swing.JScrollPane;
import javax.swing.JTextField;
import javax.swing.SwingUtilities;
import javax.swing.SwingWorker;
import javax.swing.TransferHandler;
import javax.swing.UIManager;

/** The window: pick or drop a mods folder, read the answer. */
final class Window {
    private final JFrame frame = new JFrame("modmedic");
    private final JTextField version = new JTextField(7);
    private final JCheckBox server = new JCheckBox("This is a server");
    private final JButton again = new JButton("Check again");
    private final JEditorPane page = new JEditorPane("text/html", "");
    private File folder;

    static void open() {
        SwingUtilities.invokeLater(() -> {
            try {
                UIManager.setLookAndFeel(UIManager.getSystemLookAndFeelClassName());
            } catch (ReflectiveOperationException | javax.swing.UnsupportedLookAndFeelException e) {
                // the look of Java is fine too
            }
            Window window = new Window();
            window.frame.setDefaultCloseOperation(JFrame.EXIT_ON_CLOSE);
            window.frame.setLocationRelativeTo(null);
            window.frame.setVisible(true);
        });
    }

    Window() {
        JButton choose = new JButton("Choose mods folder...");
        choose.addActionListener(event -> choose());
        again.addActionListener(event -> check(folder));
        again.setEnabled(false);
        version.setToolTipText("Leave it empty to work it out from the mods");
        version.addActionListener(event -> check(folder));
        server.addActionListener(event -> check(folder));

        JPanel top = new JPanel(new FlowLayout(FlowLayout.LEFT, 8, 8));
        top.add(choose);
        top.add(again);
        top.add(new JLabel("Minecraft"));
        top.add(version);
        top.add(server);

        page.setEditable(false);
        page.setBackground(Color.WHITE);
        page.putClientProperty(JEditorPane.HONOR_DISPLAY_PROPERTIES, true);
        page.setFont(new Font(Font.SANS_SERIF, Font.PLAIN, 14));
        page.setBorder(BorderFactory.createEmptyBorder(8, 14, 14, 14));
        show("<p>Choose your mods folder, or drop it here.</p><p>It is only read. Nothing is changed or sent.</p>");

        TransferHandler drop = new TransferHandler() {
            private static final long serialVersionUID = 1;

            @Override
            public boolean canImport(TransferSupport support) {
                return support.isDataFlavorSupported(DataFlavor.javaFileListFlavor);
            }

            @Override
            public boolean importData(TransferSupport support) {
                try {
                    File file = (File) ((List<?>) support.getTransferable().getTransferData(DataFlavor.javaFileListFlavor)).get(0);
                    check(file.isDirectory() ? file : file.getParentFile());
                    return true;
                } catch (java.io.IOException | java.awt.datatransfer.UnsupportedFlavorException | RuntimeException e) {
                    return false;
                }
            }
        };
        page.setTransferHandler(drop);
        frame.setTransferHandler(drop);
        frame.add(top, BorderLayout.NORTH);
        frame.add(new JScrollPane(page), BorderLayout.CENTER);
        frame.setPreferredSize(new Dimension(780, 620));
        frame.pack();
    }

    JFrame frame() {
        return frame;
    }

    private void choose() {
        JFileChooser chooser = new JFileChooser(usual());
        chooser.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (chooser.showOpenDialog(frame) == JFileChooser.APPROVE_OPTION) check(chooser.getSelectedFile());
    }

    private File usual() {
        if (folder != null) return folder;
        String home = System.getProperty("user.home");
        String data = System.getenv("APPDATA");
        File[] places = {new File(data == null ? home : data, ".minecraft"), new File(home, "Library/Application Support/minecraft"), new File(home, ".minecraft")};
        for (File place : places) {
            if (new File(place, "mods").isDirectory()) return new File(place, "mods");
            if (place.isDirectory()) return place;
        }
        return new File(home);
    }

    void check(File chosen) {
        if (chosen == null) return;
        // whoever picks .minecraft means the mods in it
        folder = new File(chosen, "mods").isDirectory() ? new File(chosen, "mods") : chosen;
        String wanted = version.getText().trim();
        if (!wanted.isEmpty() && !wanted.matches("\\d+(\\.\\d+)+")) {
            show("<p>Write the version of Minecraft like 1.21.1, or leave the field empty.</p>");
            return;
        }
        File current = folder;
        boolean forServer = server.isSelected();
        again.setEnabled(false);
        show("<p>Reading " + escape(current.getPath()) + " ...</p>");
        new SwingWorker<String, Void>() {
            @Override
            protected String doInBackground() {
                return html(current, new Check(current, null, wanted.isEmpty() ? null : wanted, forServer));
            }

            @Override
            protected void done() {
                again.setEnabled(true);
                try {
                    show(get());
                } catch (InterruptedException | ExecutionException e) {
                    show("<p>This went wrong: " + escape(String.valueOf(e.getCause())) + "</p>");
                }
            }
        }.execute();
    }

    void show(String html) {
        page.setText("<html><body>" + html + "</body></html>");
        page.setCaretPosition(0);
    }

    static String html(File folder, Check check) {
        StringBuilder out = new StringBuilder("<p><font color='#666666'>").append(escape(folder.getPath())).append("<br>").append(escape(check.summary())).append("</font></p>");
        if (check.files > 0) {
            int n = check.problems.size();
            out.append("<h2>").append(n == 0 ? "No problem found" : n == 1 ? "1 problem" : n + " problems").append("</h2>");
            if (n == 0) out.append("<p>If the game still does not start, the reason is not in what the mods say about themselves. Look at the crash report.</p>");
        }
        for (Check.Problem problem : check.problems) {
            out.append("<p><b><font color='#b3261e'>").append(escape(problem.title)).append("</font></b><br>").append(escape(problem.why)).append("<br><font color='#146c2e'>")
                    .append(escape(problem.fix)).append("</font></p>");
        }
        return out.toString();
    }

    private static String escape(String text) {
        return text.replace("&", "&amp;").replace("<", "&lt;").replace(">", "&gt;");
    }
}
