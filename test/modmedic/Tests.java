package modmedic;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.PrintStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Arrays;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import java.util.zip.ZipEntry;
import java.util.zip.ZipOutputStream;

/** Runs without any library: java -cp build modmedic.Tests */
public final class Tests {
    private static int count;
    private static int failed;

    private static void same(Object wanted, Object got, String what) {
        count++;
        if (wanted == null ? got == null : wanted.equals(got)) return;
        failed++;
        System.out.println("FAILED " + what + "\n  wanted " + wanted + "\n  got    " + got);
    }

    public static void main(String[] args) throws Exception {
        versions();
        formats();
        folders();
        command();
        System.out.println(count + " checks, " + failed + " failed");
        System.exit(failed == 0 ? 0 : 1);
    }

    private static void versions() {
        Object[][] fabric = {
            {"1.20.1", ">=1.20", true}, {"1.20.1", ">=1.20 <1.21", true}, {"1.21", ">=1.20 <1.21", false}, {"1.20.1", ">= 1.20 < 1.21", true},
            {"1.20.4", "~1.20.1", true}, {"1.21", "~1.20.1", false}, {"1.20", "~1.20.1", false}, {"1.9", "^1.2", true}, {"2.0", "^1.2", false},
            {"1.20.6", "1.20.x", true}, {"1.21", "1.20.x", false}, {"1.20.1", "1.20.1", true}, {"1.20.1", "=1.20.2", false}, {"1.20", "1.20.0", true},
            {"5", "*", true}, {"0.5.8+mc1.20.1", ">=0.5.0", true}, {"1.0-beta.2", ">=1.0", false}, {"1.0-beta.2", ">=1.0-", true}, {"1.0-beta.2", ">1.0-beta.1", true},
            {"mc1.20-0.4", ">=0.5", null}, {"${version}", ">=0.5", null}, {"1.10", ">1.9", true},
        };
        for (Object[] row : fabric) same(row[2], Version.fabric((String) row[0], Collections.singletonList((String) row[1])), row[0] + " in " + row[1]);
        same(true, Version.fabric("1.21", Arrays.asList("1.20.x", "1.21")), "one of two");
        same(false, Version.fabric("1.19", Arrays.asList("1.20.x", "1.21")), "none of two");
        Object[][] maven = {
            {"1.20.1", "[1.20,1.21)", true}, {"1.21", "[1.20,1.21)", false}, {"1.20", "(1.20,)", false}, {"1.20.1", "[1.20.1]", true}, {"1.20.2", "[1.20.1]", false},
            {"3", "", true}, {"3", "4", true}, {"1.5", "[1.0,1.2],[1.4,)", true}, {"1.3", "[1.0,1.2],[1.4,)", false}, {"6.0.4", "[6.0.0,)", true},
            {"1.0", "${range}", null}, {"1.0", "[1.0", null}, {"abc", "[1.0,2)", null}, {"1.0", "(,1.0]", true},
        };
        for (Object[] row : maven) same(row[2], Version.maven((String) row[0], (String) row[1]), row[0] + " in " + row[1]);
    }

    private static void formats() {
        same("{a=[1.0, true, null], b=line\nbreak \u00fc}", String.valueOf(Json.parse("\uFEFF// note\n{\"a\": [1, true, null,], /* x */ \"b\": \"line\nbreak \\u00fc\",}")), "forgiving JSON");
        for (String bad : new String[] {"", "{", "{\"a\"}", "[1 2]", "{\"a\": \"b", "nonsense", "\"\\u12", "[1] 2"}) {
            try {
                same("an error", Json.parse(bad), "broken JSON " + bad);
            } catch (IllegalArgumentException e) {
                same(true, e.getMessage().contains("line"), "place of the error in " + bad);
            }
        }
        Map<String, Object> toml = Toml.parse("modLoader=\"javafml\" # note\n[[mods]]\nmodId = 'a'\ndescription='''\nlong [x]\n'''\nauthors=[\"b\",\n \"c\"]\n"
                + "[[dependencies.a]]\r\n modId=\"minecraft\"\r\n mandatory=true\r\n[[dependencies.\"a\"]]\nmodId=\"forge\"\nx={y=1, z=\"2\"}\n");
        same("{modLoader=javafml, mods=[{modId=a, description=\nlong [x]\n, authors=[b, c]}], dependencies={a=[{modId=minecraft, mandatory=true}, {modId=forge, x={y=1, z=2}}]}}",
                toml.toString(), "TOML");
        for (String bad : new String[] {"a", "a=", "[a", "[[a]", "a=\"b\n", "a='''b", "a=[1", "a={b=1", "a=1 b=2", "=1"}) {
            try {
                same("an error", Toml.parse(bad), "broken TOML " + bad);
            } catch (IllegalArgumentException e) {
                same(true, e.getMessage().contains("line"), "place of the error in " + bad);
            }
        }
    }

    // ---- made-up mods

    static void jar(Path file, String... entries) throws IOException {
        Files.write(file, zip(entries));
    }

    private static byte[] zip(String... entries) throws IOException {
        ByteArrayOutputStream bytes = new ByteArrayOutputStream();
        try (ZipOutputStream zip = new ZipOutputStream(bytes)) {
            for (int i = 0; i < entries.length; i += 2) {
                zip.putNextEntry(new ZipEntry(entries[i]));
                zip.write(entries[i + 1].getBytes(entries[i].endsWith(".jar") ? StandardCharsets.ISO_8859_1 : StandardCharsets.UTF_8));
                zip.closeEntry();
            }
        }
        return bytes.toByteArray();
    }

    static String fabric(String id, String version, String more) {
        return "{\"schemaVersion\":1,\"id\":\"" + id + "\",\"version\":\"" + version + "\",\"name\":\"" + Character.toUpperCase(id.charAt(0)) + id.substring(1) + "\"" + more + "}";
    }

    private static String forge(String id, String version, String minecraft, String more) {
        return "modLoader=\"javafml\"\nloaderVersion=\"[47,)\"\nlicense=\"MIT\"\n[[mods]]\nmodId=\"" + id + "\"\nversion=\"" + version + "\"\ndisplayName=\"" + id + "\"\n[[dependencies." + id
                + "]]\nmodId=\"minecraft\"\nmandatory=true\nversionRange=\"" + minecraft + "\"\nordering=\"NONE\"\nside=\"BOTH\"\n" + more;
    }

    private static String needs(String of, String id, String kind, String range, String side) {
        return "[[dependencies." + of + "]]\nmodId=\"" + id + "\"\n" + kind + "\nversionRange=\"" + range + "\"\nside=\"" + side + "\"\n";
    }

    private static List<String> titles(Path folder, Mod.Loader loader, String minecraft, boolean server) {
        return new Check(folder.toFile(), loader, minecraft, server).problems.stream().map(p -> p.title).collect(Collectors.toList());
    }

    private static void folders() throws IOException {
        Path root = Files.createTempDirectory("modmedic-test");
        try {
            Path good = Files.createDirectory(root.resolve("good"));
            String inner = new String(zip("fabric.mod.json", fabric("lib-part", "2.1.0", "")), StandardCharsets.ISO_8859_1);
            jar(good.resolve("lib.jar"), "fabric.mod.json", fabric("lib", "2.0.0", ",\"provides\":[\"oldlib\"],\"depends\":{\"minecraft\":\"1.21.x\"}"), "META-INF/jars/part.jar", inner);
            jar(good.resolve("lamp.jar"), "fabric.mod.json", fabric("lamp", "1.0", ",\"depends\":{\"minecraft\":\">=1.21 <1.21.2\",\"fabricloader\":\">=0.15\",\"lib-part\":\">=2\",\"oldlib\":\"*\"}"));
            jar(good.resolve("both.jar"), "fabric.mod.json", fabric("both", "1.0", ""), "META-INF/mods.toml", forge("both", "1.0", "[1.21]", needs("both", "forgeonly", "mandatory=true", "", "BOTH")));
            jar(good.resolve("library.jar"), "some/Class.class", "x");
            Files.write(good.resolve("off.jar.disabled"), new byte[0]);
            Check check = new Check(good.toFile(), null, null, false);
            same("[]", check.problems.stream().map(p -> p.title).collect(Collectors.toList()).toString(), "a good folder");
            same("4 files, Fabric, Minecraft 1.21 (worked out from the mods)", check.summary(), "summary");

            jar(good.resolve("lamp.jar"), "fabric.mod.json", fabric("lamp", "1.0", ",\"icon\":{\"16\":\"./a.png\"}"), "a.png", "PNG");
            check = new Check(good.toFile(), null, null, false);
            same("PNG", new String(check.jars.stream().filter(j -> j.file.equals("lamp.jar")).findFirst().get().icon, StandardCharsets.UTF_8), "the picture of a mod");
            same("Lamp SM SM Ly []", check.jars.stream().filter(j -> j.file.equals("lamp.jar")).findFirst().get().name() + " " + Window.initials("Some Mod") + " " + Window.initials("SomeMod.jar") + " "
                    + Window.initials("Lynx") + " [" + Window.initials("--") + "]", "names for the window");

            Path bad = Files.createDirectory(root.resolve("bad"));
            jar(bad.resolve("a-lamp-1.0.jar"), "fabric.mod.json", fabric("lamp", "1.0", ",\"depends\":{\"minecraft\":\"1.21.1\",\"fabric-api\":\">=0.100\",\"lib\":\">=3.0\"}"));
            jar(bad.resolve("b-lamp-1.1.jar"), "fabric.mod.json", fabric("lamp", "1.1", ",\"depends\":{\"minecraft\":\"1.21.1\",\"fabric-rendering-fluids-v1\":\"*\",\"fabric-api-base\":\"*\"}"));
            jar(bad.resolve("c-lib.jar"), "fabric.mod.json", fabric("lib", "2.0.0", ",\"depends\":{\"minecraft\":\"1.21.1\"},\"breaks\":{\"shiny\":\"<2\",\"dull\":\"<2\"}"));
            jar(bad.resolve("d-shiny.jar"), "fabric.mod.json", fabric("shiny", "1.5", ",\"environment\":\"client\",\"depends\":{\"minecraft\":\"1.20.1\"}"));
            jar(bad.resolve("e-dull.jar"), "fabric.mod.json", fabric("dull", "2.0", ""));
            jar(bad.resolve("f-forge.jar"), "META-INF/mods.toml", forge("drill", "1.0", "[1.21.1]", ""));
            byte[] half = zip("fabric.mod.json", fabric("half", "1.0", ""));
            Files.write(bad.resolve("g-half.jar"), Arrays.copyOf(half, half.length / 2));
            Files.write(bad.resolve("h-empty.jar"), new byte[0]);
            jar(bad.resolve("i-json.jar"), "fabric.mod.json", "{\"id\": ");
            List<String> wanted = Arrays.asList("g-half.jar is damaged", "h-empty.jar is damaged", "i-json.jar is damaged", "f-forge.jar is for Forge", "Lamp is there twice",
                    "Lamp wants another version of Lib", "Lib does not work with Shiny", "d-shiny.jar is for another Minecraft", "Fabric API is missing");
            same(wanted, titles(bad, null, null, false), "a bad folder");
            same(true, titles(bad, null, null, true).contains("d-shiny.jar is only for players"), "client mod on a server");
            same(true, titles(bad, null, "1.20.1", false).contains("c-lib.jar is for another Minecraft"), "a given version");

            Path forge = Files.createDirectory(root.resolve("forge"));
            jar(forge.resolve("a.jar"), "META-INF/mods.toml", forge("a", "${file.jarVersion}", "[1.20.1,1.21)", needs("a", "forge", "mandatory=true", "[47,)", "BOTH") + needs("a", "jei", "mandatory=false", "", "BOTH")
                    + needs("a", "screen", "mandatory=true", "", "CLIENT")), "META-INF/MANIFEST.MF", "Manifest-Version: 1.0\nImplementation-Version: 3.2.1\n");
            jar(forge.resolve("b.jar"), "META-INF/mods.toml", forge("b", "1.0", "[1.20.1]", needs("b", "a", "mandatory=true", "[3.2,)", "BOTH")));
            same("[screen is missing]", titles(forge, null, null, false).toString(), "Forge, a mod for the client is missing");
            same("[]", titles(forge, null, null, true).toString(), "Forge, not needed on the server");
            same("[]", titles(forge, Mod.Loader.NEOFORGE, "1.20.1", true).toString(), "the first NeoForge loads Forge mods");

            Path neo = Files.createDirectory(root.resolve("neo"));
            jar(neo.resolve("a.jar"), "META-INF/neoforge.mods.toml", forge("a", "1.0", "[1.21.1]", needs("a", "b", "type=\"incompatible\"", "[1,2)", "BOTH") + needs("a", "c", "type=\"optional\"", "", "BOTH")
                    + needs("a", "d", "type=\"required\"", "[4,)", "BOTH")));
            jar(neo.resolve("b.jar"), "META-INF/neoforge.mods.toml", forge("b", "1.4", "[1.21.1]", ""));
            same("[a does not work with b, d is missing]", titles(neo, null, null, false).toString(), "NeoForge");

            Path pair = Files.createDirectory(root.resolve("pair"));
            jar(pair.resolve("a.jar"), "META-INF/neoforge.mods.toml", forge("a", "1.0", "[1.21, 1.21.1)", ""));
            jar(pair.resolve("b.jar"), "META-INF/neoforge.mods.toml", forge("b", "1.0", "[1.21.1]", ""));
            same("[]", titles(pair, null, null, false).toString(), "1.21.1 loads mods for 1.21");
            same("[b.jar is for another Minecraft]", titles(pair, null, "1.21", false).toString(), "1.21 does not load mods for 1.21.1");

            Path quilt = Files.createDirectory(root.resolve("quilt"));
            jar(quilt.resolve("q.jar"), "quilt.mod.json", "{\"quilt_loader\":{\"id\":\"q\",\"version\":\"1.0\",\"depends\":[\"quilt_loader\",{\"id\":\"minecraft\",\"versions\":\">=1.20\"},{\"id\":\"quilted_fabric_api\"},{\"id\":\"x\",\"optional\":true}]}}");
            jar(quilt.resolve("f.jar"), "fabric.mod.json", fabric("f", "1.0", ""));
            same("[quilted_fabric_api is missing]", titles(quilt, Mod.Loader.QUILT, null, false).toString(), "Quilt also loads Fabric mods");

            Path empty = Files.createDirectory(root.resolve("empty"));
            same("There is no jar file in this folder.", new Check(empty.toFile(), null, null, false).summary(), "an empty folder");
        } finally {
            try (Stream<Path> all = Files.walk(root)) {
                all.sorted(Collections.reverseOrder()).map(Path::toFile).forEach(File::delete);
            }
        }
    }

    private static void command() throws IOException {
        Object[][] rows = {{2, new String[] {}}, {2, new String[] {"no-such-folder"}}, {2, new String[] {"--loader", "x"}}, {2, new String[] {"--minecraft"}}, {2, new String[] {"--minecraft", "new"}},
            {2, new String[] {"--what"}}, {2, new String[] {".", "."}}, {0, new String[] {"--version"}}, {0, new String[] {"--help"}}};
        for (Object[] row : rows) {
            ByteArrayOutputStream bytes = new ByteArrayOutputStream();
            same(row[0], Main.run((String[]) row[1], new PrintStream(bytes, true, "UTF-8")), "result of " + Arrays.toString((String[]) row[1]));
            same(true, bytes.size() > 0, "answer to " + Arrays.toString((String[]) row[1]));
        }
    }
}
