package modmedic;

import java.awt.GraphicsEnvironment;
import java.io.File;
import java.io.PrintStream;
import java.util.Locale;

public final class Main {
    static final String VERSION = "0.2.0";

    private static final String HELP = "modmedic: tells why Minecraft does not start with your mods\n\n"
            + "  java -jar modmedic.jar                 opens a window\n"
            + "  java -jar modmedic.jar FOLDER          checks a mods folder\n\n"
            + "  --minecraft 1.21.1   the version you play, otherwise worked out from the mods\n"
            + "  --loader NAME        fabric, quilt, forge or neoforge, otherwise what most mods are for\n"
            + "  --server             the folder of a server\n"
            + "  --version\n\n"
            + "Ends with 0 when nothing was found, 1 with problems, 2 after a mistake in the command.\n"
            + "It only reads. No file is changed, nothing is sent.\n";

    private Main() {
    }

    public static void main(String[] args) throws Exception {
        if (args.length == 0 && !GraphicsEnvironment.isHeadless()) {
            Window.open();
            return;
        }
        System.exit(run(args, new PrintStream(System.out, true, "UTF-8")));
    }

    static int run(String[] args, PrintStream out) {
        File folder = null;
        String minecraft = null;
        Mod.Loader loader = null;
        boolean server = false;
        for (int i = 0; i < args.length; i++) {
            String arg = args[i];
            if (arg.equals("--minecraft") || arg.equals("--loader")) {
                if (++i == args.length) return mistake(out, arg + " needs a value");
                if (arg.equals("--minecraft")) {
                    if (!args[i].matches("\\d+(\\.\\d+)+")) return mistake(out, "--minecraft: '" + args[i] + "' is not a version such as 1.21.1");
                    minecraft = args[i];
                } else {
                    try {
                        loader = Mod.Loader.valueOf(args[i].toUpperCase(Locale.ROOT));
                    } catch (IllegalArgumentException e) {
                        return mistake(out, "--loader: '" + args[i] + "' is not fabric, quilt, forge or neoforge");
                    }
                }
            } else if (arg.equals("--server")) {
                server = true;
            } else if (arg.equals("--version")) {
                out.println("modmedic " + VERSION);
                return 0;
            } else if (arg.equals("--help") || arg.equals("-h")) {
                out.print(HELP);
                return 0;
            } else if (arg.startsWith("--") || folder != null) {
                return mistake(out, "unexpected '" + arg + "'");
            } else {
                folder = new File(arg);
            }
        }
        if (folder == null) {
            out.print(HELP);
            return 2;
        }
        if (!folder.isDirectory()) return mistake(out, folder + " is not a folder");
        Check check = new Check(folder, loader, minecraft, server);
        out.print(check.text());
        return check.problems.isEmpty() ? 0 : 1;
    }

    private static int mistake(PrintStream out, String what) {
        out.println("modmedic: " + what + ", see --help");
        return 2;
    }
}
