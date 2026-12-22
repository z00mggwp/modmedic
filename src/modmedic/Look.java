package modmedic;

import java.awt.*;
import javax.swing.*;
import javax.swing.border.EmptyBorder;
import javax.swing.plaf.basic.*;

/** The parts of Swing that would otherwise look like 1998. */
final class Look {
    static Graphics2D smooth(Graphics g) {
        Graphics2D g2 = (Graphics2D) g;
        g2.setRenderingHint(RenderingHints.KEY_TEXT_ANTIALIASING, RenderingHints.VALUE_TEXT_ANTIALIAS_ON);
        g2.setRenderingHint(RenderingHints.KEY_INTERPOLATION, RenderingHints.VALUE_INTERPOLATION_BILINEAR);
        return g2;
    }

    static void bar(JScrollBar bar) {
        bar.setPreferredSize(new Dimension(10, 0));
        bar.setUI(new BasicScrollBarUI() {
            private JButton none() { JButton b = new JButton(); b.setPreferredSize(new Dimension()); return b; }
            @Override protected JButton createDecreaseButton(int o) { return none(); }
            @Override protected JButton createIncreaseButton(int o) { return none(); }
            @Override protected void paintTrack(Graphics g, JComponent c, Rectangle r) { g.setColor(Window.WELL); g.fillRect(r.x, r.y, r.width, r.height); }
            @Override protected void paintThumb(Graphics g, JComponent c, Rectangle r) { g.setColor(isDragging ? Window.SOFT : Window.LIGHT); g.fillRect(r.x + 2, r.y + 2, r.width - 4, r.height - 4); }
        });
    }

    static void choice(JComboBox<String> box) {
        box.setUI(new BasicComboBoxUI() {
            @Override protected JButton createArrowButton() {
                JButton b = new JButton() {
                    @Override protected void paintComponent(Graphics g) {
                        g.setColor(Window.SLOT); g.fillRect(0, 0, getWidth(), getHeight());
                        g.setColor(Window.SOFT);
                        for (int i = 0; i < 4; i++) g.fillRect(getWidth() / 2 - 4 + i, getHeight() / 2 - 2 + i, 8 - 2 * i, 1);
                    }
                };
                b.setBorder(null);
                return b;
            }
            @Override public void paintCurrentValueBackground(Graphics g, Rectangle r, boolean focus) { g.setColor(Window.SLOT); g.fillRect(r.x, r.y, r.width, r.height); }
        });
        box.setFont(Window.body(Font.BOLD, 15));
        box.setBackground(Window.SLOT);
        box.setForeground(Window.INK);
        box.setBorder(BorderFactory.createLineBorder(Window.LIGHT));
        box.setAlignmentX(0);
        if (box.getPreferredSize().height < 34) box.setPreferredSize(new Dimension(Math.max(132, box.getPreferredSize().width), 34));
        box.setMaximumSize(box.getPreferredSize());
        box.setRenderer(new DefaultListCellRenderer() {
            @Override public Component getListCellRendererComponent(JList<?> l, Object v, int i, boolean on, boolean focus) {
                super.getListCellRendererComponent(l, v, i, on, focus);
                setFont(Window.body(Font.BOLD, 15));
                setBorder(new EmptyBorder(4, 8, 4, 8));
                setOpaque(i >= 0);
                setBackground(on ? Window.LIGHT : Window.SLOT);
                setForeground(Window.INK);
                return this;
            }
            @Override protected void paintComponent(Graphics g) { super.paintComponent(smooth(g)); }
        });
        if (box.getEditor().getEditorComponent() instanceof JTextField) {
            JTextField f = (JTextField) box.getEditor().getEditorComponent();
            f.setBackground(Window.SLOT); f.setForeground(Window.INK); f.setCaretColor(Window.INK); f.setFont(Window.body(Font.BOLD, 15)); f.setBorder(new EmptyBorder(0, 8, 0, 4));
        }
    }
}
