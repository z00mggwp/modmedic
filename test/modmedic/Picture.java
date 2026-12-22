package modmedic;

import java.awt.image.BufferedImage;
import java.io.File;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Makes the picture of the README: java -cp build modmedic.Picture FOLDER picture.png */
public final class Picture {
    public static void main(String[] args) throws Exception {
        Window[] window = new Window[1];
        SwingUtilities.invokeAndWait(() -> {
            window[0] = new Window();
            window[0].frame().setVisible(true);
            window[0].check(new File(args[0]));
        });
        Thread.sleep(4000);
        SwingUtilities.invokeAndWait(() -> {
            java.awt.Component content = window[0].frame().getContentPane();
            BufferedImage image = new BufferedImage(content.getWidth() * 2, content.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
            java.awt.Graphics2D g = image.createGraphics();
            g.scale(2, 2);
            content.printAll(g);
            try {
                ImageIO.write(image, "png", new File(args[1]));
            } catch (java.io.IOException e) {
                throw new IllegalStateException(e);
            }
        });
        System.exit(0);
    }
}
