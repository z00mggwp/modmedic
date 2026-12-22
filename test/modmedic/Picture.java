package modmedic;

import java.awt.Color;
import java.awt.Container;
import java.awt.Graphics2D;
import java.awt.image.BufferedImage;
import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.OutputStream;
import java.nio.file.Files;
import java.util.Random;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;
import javax.imageio.ImageIO;
import javax.swing.SwingUtilities;

/** Draws the window. java -cp build modmedic.Picture OUT.png [FOLDER], or "--example FOLDER" to make up some mods first. */
public final class Picture {
    public static void main(String[] args) throws Exception {
        if (args[0].equals("--example")) {
            example(new File(args[1]));
            return;
        }
        SwingUtilities.invokeAndWait(() -> {
            Window window = new Window();
            if (args.length == 1) window.start();
            else window.show(new File(args[1]), new Check(new File(args[1]), null, null, false));
            window.pack();
            window.setSize(1000, 680);
            window.validate();
            Container all = window.getContentPane();
            BufferedImage image = new BufferedImage(all.getWidth() * 2, all.getHeight() * 2, BufferedImage.TYPE_INT_RGB);
            Graphics2D g = image.createGraphics();
            g.scale(2, 2);
            all.printAll(g);
            try {
                ImageIO.write(image, "png", new File(args[0]));
            } catch (IOException e) {
                throw new IllegalStateException(e);
            }
        });
        System.exit(0);
    }

    private static final String[] NAMES = {"Amber Lamps", "Better Boats", "Cave Echo", "Deep Lakes", "Easy Signs", "Fern Garden", "Glass Doors", "Honey Farm", "Iron Paths", "Jungle Birds", "Kite",
        "Lantern Bugs", "Moss Walls", "Night Owl", "Old Mills", "Paper Maps", "Quick Stairs", "River Stones", "Snow Boots", "Tiny Trains", "Umber Clay", "Village Bells", "Wool Beds"};

    /** All names and pictures are made up. */
    private static void example(File folder) throws IOException {
        folder.mkdirs();
        for (int i = 0; i < NAMES.length; i++) {
            String id = NAMES[i].toLowerCase().replace(' ', '-');
            String game = i == 13 ? ">=1.21" : "~1.20.1", api = i % 6 == 0 ? ",\"fabric-api\":\">=0.92.0\"" : "";
            for (int v = i == 7 ? 6 : i; v <= i; v++) {
                String text = "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"version\":\"1." + v + "\",\"name\":\"" + NAMES[i] + "\",\"icon\":\"icon.png\",\"depends\":{\"minecraft\":\"" + game + "\"" + api + "}}";
                jar(new File(folder, id + "-1." + v + ".jar"), "fabric.mod.json", text.getBytes("UTF-8"), "icon.png", icon(i));
            }
        }
        jar(new File(folder, "copper-pipes-forge.jar"), "META-INF/mods.toml", "[[mods]]\nmodId=\"copperpipes\"\nversion=\"2.0\"\ndisplayName=\"Copper Pipes\"\n".getBytes("UTF-8"), "logo.txt", new byte[1]);
        Files.write(new File(folder, "zinc-tools-3.1.jar").toPath(), "PK and then the download stopped".getBytes("UTF-8"));
    }

    private static void jar(File file, String name, byte[] text, String second, byte[] picture) throws IOException {
        try (OutputStream out = Files.newOutputStream(file.toPath()); ZipOutputStream zip = new ZipOutputStream(out)) {
            zip.putNextEntry(new ZipEntry(name));
            zip.write(text);
            zip.putNextEntry(new ZipEntry(second));
            zip.write(picture);
        }
    }

    /** A symmetrical pattern, different for each number. */
    private static byte[] icon(int seed) throws IOException {
        Random random = new Random(seed * 7919L + 5);
        BufferedImage image = new BufferedImage(64, 64, BufferedImage.TYPE_INT_ARGB);
        Graphics2D g = image.createGraphics();
        for (int y = 0; y < 8; y++) for (int x = 0; x < 4; x++) {
            int k = random.nextInt(4);
            if (k == 0) continue;
            g.setColor(Color.getHSBColor(seed * 0.381966f % 1, 0.55f, 0.45f + k * 0.16f));
            g.fillRect(x * 8, y * 8, 8, 8);
            g.fillRect((7 - x) * 8, y * 8, 8, 8);
        }
        ByteArrayOutputStream out = new ByteArrayOutputStream();
        ImageIO.write(image, "png", out);
        return out.toByteArray();
    }
}
