package modmedic;

import java.awt.*;
import java.awt.datatransfer.*;
import java.awt.event.*;
import java.awt.image.BufferedImage;
import java.io.*;
import java.net.URI;
import java.net.URLEncoder;
import java.util.*;
import java.util.List;
import javax.imageio.ImageIO;
import javax.swing.*;
import javax.swing.border.EmptyBorder;

/** The mods folder as an inventory: one slot for each file, and next to it what is wrong. */
final class Window extends JFrame {
    static final Color GROUND = new Color(0x1D211C), WELL = new Color(0x151814), SLOT = new Color(0x2B302A), LIGHT = new Color(0x434A41), DARK = new Color(0x0E100D),
        INK = new Color(0xF1F4EC), SOFT = new Color(0xAAB3A3), LINE = new Color(0x343A32), GOOD = new Color(0x8FDB4F), BAD = new Color(0xFF6B55);
    private static final Set<String> FONTS = new HashSet<>(Arrays.asList(GraphicsEnvironment.getLocalGraphicsEnvironment().getAvailableFontFamilyNames()));

    static Font head(float size) { return new Font(FONTS.contains("Bahnschrift") ? "Bahnschrift" : Font.SANS_SERIF, Font.BOLD, 1).deriveFont(size); }
    static Font body(int style, float size) { return new Font(FONTS.contains("Segoe UI") ? "Segoe UI" : Font.SANS_SERIF, style, 1).deriveFont(size); }

    private File folder;
    private Check result;
    private boolean server;
    private Set<String> lit = Collections.<String>emptySet();
    private Inventory inventory;

    static void open() {
        SwingUtilities.invokeLater(() -> {
            Window window = new Window();
            window.start();
            window.setVisible(true);
        });
    }

    Window() {
        super("modmedic");
        setDefaultCloseOperation(EXIT_ON_CLOSE);
        setMinimumSize(new Dimension(780, 520));
        setSize(1000, 680);
        setLocationRelativeTo(null);
        List<Image> icons = new ArrayList<>();
        for (int size : new int[] {16, 32, 48, 256}) icons.add(logo(size));
        setIconImages(icons);
        setTransferHandler(new TransferHandler() {
            @Override public boolean canImport(TransferSupport s) { return s.isDataFlavorSupported(DataFlavor.javaFileListFlavor); }
            @Override public boolean importData(TransferSupport s) {
                try {
                    File f = (File) ((List<?>) s.getTransferable().getTransferData(DataFlavor.javaFileListFlavor)).get(0);
                    read(f.isDirectory() ? f : f.getParentFile(), null, null);
                    return true;
                } catch (UnsupportedFlavorException | IOException | RuntimeException e) { return false; }
            }
        });
    }

    /** A slot with a cross in it. */
    static BufferedImage logo(int size) {
        BufferedImage image = new BufferedImage(size, size, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        g.scale(size / 16.0, size / 16.0);
        g.setColor(DARK); g.fillRect(0, 0, 16, 16);
        g.setColor(SLOT); g.fillRect(1, 1, 14, 14);
        g.setColor(GOOD);
        g.fillRect(6, 3, 4, 10); g.fillRect(3, 6, 10, 4);
        return image;
    }

    // ---- first page

    void start() {
        Inventory slots = new Inventory(Collections.<Jar>emptyList(), 0);
        slots.setLayout(new GridBagLayout());
        JPanel box = column();
        box.setBackground(GROUND);
        box.setOpaque(true);
        box.setBorder(new EmptyBorder(32, 40, 36, 40));
        box.add(label("Which mod is it?", head(44), INK));
        box.add(Box.createVerticalStrut(10));
        box.add(wrap("Drop your mods folder here. modmedic only reads it and says which file stops Minecraft, and what to do.", body(Font.PLAIN, 17), SOFT, 440));
        box.add(Box.createVerticalStrut(26));
        JPanel buttons = row();
        File usual = usual();
        if (usual != null) {
            buttons.add(new Push("Check my Minecraft", true, () -> read(usual, null, null)));
            buttons.add(Box.createHorizontalStrut(12));
        }
        buttons.add(new Push("Choose a folder", usual == null, this::choose));
        box.add(buttons);
        slots.add(box);
        setContentPane(slots);
        revalidate();
    }

    private static File usual() {
        String home = System.getProperty("user.home"), data = System.getenv("APPDATA");
        File[] places = {new File(data == null ? home : data, ".minecraft/mods"), new File(home, ".minecraft/mods"), new File(home, "Library/Application Support/minecraft/mods")};
        for (File place : places) if (place.isDirectory()) return place;
        return null;
    }

    private void choose() {
        JFileChooser c = new JFileChooser(folder == null ? usual() : folder);
        c.setDialogTitle("Your mods folder");
        c.setFileSelectionMode(JFileChooser.DIRECTORIES_ONLY);
        if (c.showOpenDialog(this) == JFileChooser.APPROVE_OPTION) read(c.getSelectedFile(), null, null);
    }

    /** Without loader and version both are worked out from the mods. */
    private void read(File from, Mod.Loader loader, String minecraft) {
        // whoever drops .minecraft means the mods in it
        File in = new File(from, "mods").isDirectory() ? new File(from, "mods") : from;
        boolean forServer = server;
        setCursor(Cursor.getPredefinedCursor(Cursor.WAIT_CURSOR));
        new SwingWorker<Check, Void>() {
            @Override protected Check doInBackground() { return new Check(in, loader, minecraft, forServer); }
            @Override protected void done() {
                setCursor(Cursor.getDefaultCursor());
                try {
                    show(in, get());
                } catch (InterruptedException | java.util.concurrent.ExecutionException e) {
                    JOptionPane.showMessageDialog(Window.this, "This went wrong: " + e.getCause(), "modmedic", JOptionPane.ERROR_MESSAGE);
                }
            }
        }.execute();
    }

    // ---- result

    void show(File from, Check check) {
        folder = from;
        result = check;
        lit = Collections.<String>emptySet();
        List<Jar> mods = check.jars;
        boolean good = check.problems.isEmpty();
        JPanel page = new JPanel(new BorderLayout());
        page.setBackground(GROUND);

        JPanel top = new JPanel(new BorderLayout(24, 0));
        top.setOpaque(false);
        top.setBorder(new EmptyBorder(26, 28, 22, 28));
        JPanel words = column();
        words.add(label(headline(check), head(36), mods.isEmpty() ? INK : good ? GOOD : BAD));
        words.add(Box.createVerticalStrut(4));
        words.add(label(check.files + (check.files == 1 ? " file in " : " files in ") + shorten(folder.getPath()), body(Font.PLAIN, 14), SOFT));
        top.add(words, BorderLayout.CENTER);
        if (check.loader != null) top.add(choices(), BorderLayout.EAST);
        page.add(top, BorderLayout.NORTH);

        Set<String> bad = new HashSet<>();
        check.problems.forEach(p -> bad.addAll(p.files));
        inventory = new Inventory(mods, 5);
        inventory.bad = bad;
        JScrollPane left = scroll(inventory);
        left.setPreferredSize(new Dimension(5 * Inventory.STEP + 30, 0));
        page.add(left, BorderLayout.WEST);
        page.add(scroll(good ? fine() : problems()), BorderLayout.CENTER);

        JPanel bottom = row();
        bottom.setBorder(new EmptyBorder(16, 28, 18, 28));
        bottom.add(new Push("Check again", true, () -> read(folder, chosenLoader, chosenMinecraft)));
        bottom.add(Box.createHorizontalStrut(12));
        bottom.add(new Push("Another folder", false, this::choose));
        bottom.add(Box.createHorizontalGlue());
        if (!good) {
            Push copy = new Push("Copy as text", false, null);
            copy.addActionListener(e -> {
                Toolkit.getDefaultToolkit().getSystemClipboard().setContents(new StringSelection(check.text()), null);
                copy.setText("Copied");
            });
            bottom.add(copy);
        }
        page.add(bottom, BorderLayout.SOUTH);
        setContentPane(page);
        revalidate();
        repaint();
    }

    private static String headline(Check check) {
        int n = check.problems.size();
        if (check.files == 0) return "There are no mods in this folder";
        return n == 0 ? "No problem found" : n == 1 ? "One thing is wrong" : n + " things are wrong";
    }

    /** What the player set by hand, or null. */
    private Mod.Loader chosenLoader;
    private String chosenMinecraft;

    private JPanel choices() {
        JPanel both = row();
        JComboBox<String> loaders = new JComboBox<>();
        for (Mod.Loader l : Mod.Loader.values()) loaders.addItem(l.title);
        loaders.setSelectedItem(result.loader.title);
        JComboBox<String> versions = new JComboBox<>(new String[] {"26.1", "1.21.11", "1.21.8", "1.21.5", "1.21.4", "1.21.1", "1.20.6", "1.20.4", "1.20.1", "1.19.4", "1.19.2", "1.18.2", "1.17.1", "1.16.5"});
        versions.setEditable(true);
        String now = result.minecraft == null ? "" : result.minecraft;
        versions.setSelectedItem(now);
        versions.setPreferredSize(new Dimension(100, 34));
        JComboBox<String> places = new JComboBox<>(new String[] {"My game", "A server"});
        places.setSelectedIndex(server ? 1 : 0);
        ActionListener again = e -> {
            String v = String.valueOf(versions.getSelectedItem()).trim();
            Mod.Loader l = Mod.Loader.values()[loaders.getSelectedIndex()];
            boolean forServer = places.getSelectedIndex() == 1;
            if (l == result.loader && v.equals(now) && forServer == server) return;
            if (l != result.loader) chosenLoader = l;
            if (!v.equals(now)) chosenMinecraft = v.matches("\\d+(\\.\\d+)+") ? v : null;
            server = forServer;
            read(folder, chosenLoader, chosenMinecraft);
        };
        for (JComboBox<String> c : Arrays.asList(loaders, versions, places)) { Look.choice(c); c.addActionListener(again); }
        JPanel a = column(), b = column(), d = column();
        a.add(label("Loader", body(Font.PLAIN, 13), SOFT)); a.add(Box.createVerticalStrut(5)); a.add(loaders);
        b.add(label("Minecraft", body(Font.PLAIN, 13), SOFT)); b.add(Box.createVerticalStrut(5)); b.add(versions);
        d.add(label("Folder of", body(Font.PLAIN, 13), SOFT)); d.add(Box.createVerticalStrut(5)); d.add(places);
        both.add(a); both.add(Box.createHorizontalStrut(14)); both.add(b); both.add(Box.createHorizontalStrut(14)); both.add(d);
        JPanel hold = new JPanel(new GridBagLayout());
        hold.setOpaque(false);
        hold.add(both);
        return hold;
    }

    private JComponent fine() {
        JPanel list = new Tall();
        list.setBorder(new EmptyBorder(22, 26, 22, 28));
        String words = result.files == 0
            ? "Is this the right folder? Mods are files that end with .jar."
            : "Nothing is missing, doubled or made for another version. If the game still crashes, two mods get in each other's way while running. Then its crash report says more.";
        list.add(wrap(words, body(Font.PLAIN, 17), INK, 0));
        return list;
    }

    private JComponent problems() {
        JPanel list = new Tall();
        list.setBorder(new EmptyBorder(4, 26, 22, 28));
        boolean first = true;
        for (Check.Problem p : result.problems) {
            JPanel one = column();
            if (!first) one.setBorder(BorderFactory.createCompoundBorder(BorderFactory.createMatteBorder(1, 0, 0, 0, LINE), new EmptyBorder(16, 0, 18, 0)));
            else one.setBorder(new EmptyBorder(14, 0, 18, 0));
            first = false;
            JTextArea title = wrap(p.title, body(Font.BOLD, 18), INK, 0), advice = wrap(p.why, body(Font.PLAIN, 15), SOFT, 0), fix = wrap(p.fix, body(Font.PLAIN, 15), INK, 0);
            one.add(title); one.add(Box.createVerticalStrut(4)); one.add(advice); one.add(Box.createVerticalStrut(2)); one.add(fix);
            if (p.search != null) { one.add(Box.createVerticalStrut(8)); one.add(new Link("Look for it on Modrinth", address(p.search))); }
            MouseAdapter show = new MouseAdapter() {
                @Override public void mouseEntered(MouseEvent e) { light(p.files); }
                @Override public void mouseExited(MouseEvent e) { light(Collections.<String>emptySet()); }
            };
            for (Component c : new Component[] {one, title, advice, fix}) c.addMouseListener(show);
            list.add(one);
        }
        return list;
    }

    private void light(Set<String> mods) {
        if (lit.equals(mods)) return;
        lit = mods;
        inventory.repaint();
        for (int i = 0; i < result.jars.size(); i++) if (mods.contains(result.jars.get(i).file)) { inventory.scrollRectToVisible(inventory.slot(i)); break; }
    }

    private static String address(String mod) {
        try {
            return "https://modrinth.com/mods?q=" + URLEncoder.encode(mod, "UTF-8");
        } catch (UnsupportedEncodingException e) {
            throw new IllegalStateException(e); // every Java knows UTF-8
        }
    }

    private static String shorten(String path) { return path.length() < 62 ? path : "\u2026" + path.substring(path.length() - 60); }

    // ---- parts

    /** Slots with a light and a dark edge. Without columns it fills the page as a background. */
    private final class Inventory extends JPanel implements Scrollable {
        static final int SIZE = 54, STEP = 60, EDGE = 14;
        private final List<Jar> mods;
        private final int columns;
        private final Map<Jar, Image> icons = new HashMap<>();
        Set<String> bad = Collections.<String>emptySet();

        Inventory(List<Jar> mods, int columns) {
            this.mods = mods;
            this.columns = columns;
            setBackground(WELL);
            for (Jar m : mods) if (m.icon != null) try {
                BufferedImage i = ImageIO.read(new ByteArrayInputStream(m.icon));
                if (i != null) icons.put(m, i);
            } catch (IOException | RuntimeException e) { /* then with letters */ }
            if (columns > 0) setToolTipText("");
        }

        Rectangle slot(int i) { return new Rectangle(EDGE + i % columns * STEP, EDGE + i / columns * STEP, SIZE, SIZE); }

        @Override public Dimension getPreferredSize() {
            return columns == 0 ? super.getPreferredSize() : new Dimension(columns * STEP + 2 * EDGE - 6, (mods.size() + columns - 1) / columns * STEP + 2 * EDGE);
        }

        @Override public String getToolTipText(MouseEvent e) {
            for (int i = 0; i < mods.size(); i++) if (slot(i).contains(e.getPoint())) return mods.get(i).name() + (mods.get(i).mods.isEmpty() ? "" : "  (" + mods.get(i).file + ")");
            return null;
        }

        @Override protected void paintComponent(Graphics graphics) {
            super.paintComponent(graphics);
            Graphics2D g = Look.smooth(graphics);
            if (columns == 0) {
                int left = (getWidth() % STEP - (STEP - SIZE)) / 2 - STEP, above = (getHeight() % STEP - (STEP - SIZE)) / 2 - STEP;
                for (int y = above; y < getHeight(); y += STEP) for (int x = left; x < getWidth(); x += STEP) box(g, x, y, SLOT.darker());
                return;
            }
            int count = Math.max(mods.size(), columns * ((getHeight() - EDGE + STEP - SIZE) / STEP));
            count = (count + columns - 1) / columns * columns;
            for (int i = 0; i < count; i++) {
                Rectangle r = slot(i);
                Jar m = i < mods.size() ? mods.get(i) : null;
                box(g, r.x, r.y, m == null ? SLOT.darker() : SLOT);
                if (m == null) continue;
                boolean dim = !lit.isEmpty() && !lit.contains(m.file);
                if (dim) g.setComposite(AlphaComposite.SrcOver.derive(0.35f));
                Image icon = icons.get(m);
                if (icon != null) g.drawImage(icon, r.x + 7, r.y + 7, SIZE - 14, SIZE - 14, null);
                else {
                    String two = initials(m.name());
                    g.setFont(head(20));
                    g.setColor(INK);
                    FontMetrics f = g.getFontMetrics();
                    g.drawString(two, r.x + (SIZE - f.stringWidth(two)) / 2, r.y + (SIZE + f.getAscent() - f.getDescent()) / 2);
                }
                if (bad.contains(m.file)) {
                    g.setColor(BAD);
                    for (int k = 0; k < 3; k++) g.drawRect(r.x + k, r.y + k, SIZE - 1 - 2 * k, SIZE - 1 - 2 * k);
                    g.fillRect(r.x + SIZE - 17, r.y, 17, 17);
                    g.setColor(DARK);
                    g.fillRect(r.x + SIZE - 10, r.y + 3, 3, 7);
                    g.fillRect(r.x + SIZE - 10, r.y + 12, 3, 3);
                }
                g.setComposite(AlphaComposite.SrcOver);
            }
        }

        private void box(Graphics2D g, int x, int y, Color fill) {
            g.setColor(DARK); g.fillRect(x, y, SIZE, SIZE);
            g.setColor(LIGHT); g.fillRect(x + 2, y + 2, SIZE - 2, SIZE - 2);
            g.setColor(fill); g.fillRect(x + 2, y + 2, SIZE - 4, SIZE - 4);
        }

        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return STEP / 2; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - STEP; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return getParent().getHeight() > getPreferredSize().height; }
    }

    static String initials(String name) {
        String[] w = name.replaceAll("\\.(jar|zip)$", "").replaceAll("([a-z])([A-Z])", "$1 $2").split("[^\\p{L}\\p{N}]+");
        StringBuilder b = new StringBuilder();
        for (String s : w) if (!s.isEmpty() && b.length() < 2) b.append(s, 0, s.offsetByCodePoints(0, 1));
        if (b.length() == 1 && name.length() > 1) for (String s : w) if (s.length() > 1) { b.append(Character.toLowerCase(s.charAt(1))); return b.toString(); }
        return b.toString().toUpperCase(Locale.ROOT);
    }

    /** As wide as the page, as high as it needs to be. */
    private static final class Tall extends JPanel implements Scrollable {
        Tall() { setLayout(new BoxLayout(this, BoxLayout.Y_AXIS)); setBackground(GROUND); }
        @Override public Dimension getPreferredScrollableViewportSize() { return getPreferredSize(); }
        @Override public int getScrollableUnitIncrement(Rectangle r, int o, int d) { return 24; }
        @Override public int getScrollableBlockIncrement(Rectangle r, int o, int d) { return r.height - 40; }
        @Override public boolean getScrollableTracksViewportWidth() { return true; }
        @Override public boolean getScrollableTracksViewportHeight() { return false; }
    }

    private static final class Push extends JButton {
        private final boolean main;
        Push(String words, boolean main, Runnable action) {
            super(words);
            this.main = main;
            setFont(body(Font.BOLD, 15));
            setForeground(main ? DARK : INK);
            setBorder(new EmptyBorder(11, 20, 12, 20));
            setContentAreaFilled(false); setFocusPainted(false); setRolloverEnabled(true); setOpaque(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            if (action != null) addActionListener(e -> action.run());
        }
        @Override protected void paintComponent(Graphics g) {
            Color c = main ? GOOD : SLOT;
            boolean down = getModel().isArmed() && getModel().isPressed(), over = getModel().isRollover();
            int w = getWidth(), h = getHeight();
            g.setColor(down ? DARK : main ? new Color(0xC2F09A) : LIGHT); g.fillRect(0, 0, w, h);
            g.setColor(down ? (main ? new Color(0xC2F09A) : LIGHT) : main ? new Color(0x4F8A22) : DARK); g.fillRect(2, 2, w - 2, h - 2);
            g.setColor(over && !down ? (main ? new Color(0xA3E968) : LIGHT) : c); g.fillRect(2, 2, w - 4, h - 4);
            if (isFocusOwner()) { g.setColor(main ? DARK : GOOD); g.drawRect(5, 5, w - 11, h - 11); }
            super.paintComponent(Look.smooth(g));
        }
    }

    private static final class Link extends JButton {
        Link(String words, String url) {
            super(words);
            setFont(body(Font.BOLD, 14));
            setForeground(GOOD);
            setBorder(new EmptyBorder(2, 0, 3, 4));
            setContentAreaFilled(false); setFocusPainted(false);
            setCursor(Cursor.getPredefinedCursor(Cursor.HAND_CURSOR));
            setAlignmentX(0);
            addActionListener(e -> { try { Desktop.getDesktop().browse(URI.create(url)); } catch (IOException | UnsupportedOperationException x) { setText(url); } });
        }
        @Override protected void paintComponent(Graphics g) {
            super.paintComponent(Look.smooth(g));
            if (getModel().isRollover() || isFocusOwner()) { g.setColor(GOOD); g.fillRect(0, getHeight() - 2, getWidth(), 1); }
        }
    }

    private static JPanel column() { JPanel p = new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p, BoxLayout.Y_AXIS)); p.setAlignmentX(0); return p; }
    private static JPanel row() { JPanel p = new JPanel(); p.setOpaque(false); p.setLayout(new BoxLayout(p, BoxLayout.X_AXIS)); p.setAlignmentX(0); return p; }

    private static JLabel label(String words, Font font, Color color) {
        JLabel l = new JLabel(words) { @Override protected void paintComponent(Graphics g) { super.paintComponent(Look.smooth(g)); } };
        l.putClientProperty("html.disable", true); // names of mods are not markup
        l.setFont(font); l.setForeground(color); l.setAlignmentX(0);
        l.setBorder(new EmptyBorder(0, 0, 0, 4)); // smooth letters are a little wider than measured
        return l;
    }

    private static JTextArea wrap(String words, Font font, Color color, int width) {
        JTextArea a = new JTextArea(words) {
            @Override protected void paintComponent(Graphics g) { super.paintComponent(Look.smooth(g)); }
            @Override public Dimension getMaximumSize() { return new Dimension(Integer.MAX_VALUE, getPreferredSize().height); }
        };
        a.setLineWrap(true); a.setWrapStyleWord(true); a.setEditable(false); a.setFocusable(false); a.setOpaque(false);
        a.setFont(font); a.setForeground(color); a.setAlignmentX(0); a.setBorder(null);
        a.setTransferHandler(null); // so that a folder can be dropped on the text too
        a.setSize(width > 0 ? width : 560, 1000);
        return a;
    }

    private static JScrollPane scroll(JComponent inside) {
        JScrollPane s = new JScrollPane(inside, ScrollPaneConstants.VERTICAL_SCROLLBAR_AS_NEEDED, ScrollPaneConstants.HORIZONTAL_SCROLLBAR_NEVER);
        s.setBorder(null);
        s.getViewport().setBackground(inside.getBackground());
        Look.bar(s.getVerticalScrollBar());
        return s;
    }
}
