package modmedic;

import java.io.File;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Collections;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeMap;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** Looks at a whole folder and says what will keep the game from starting. */
final class Check {
    static final class Problem {
        final String title;
        final String why;
        final String fix;
        /** Name of a mod to look for in the internet, or null. */
        final String search;
        /** The files of the folder it is about. */
        final Set<String> files;

        Problem(String title, String why, String fix, String search, String... files) {
            this.title = title;
            this.why = why;
            this.fix = fix;
            this.search = search;
            this.files = new HashSet<>(Arrays.asList(files));
        }
    }

    private static final class Found {
        final Mod mod;
        final Jar jar;
        final boolean top;

        Found(Mod mod, Jar jar, boolean top) {
            this.mod = mod;
            this.jar = jar;
            this.top = top;
        }
    }

    /** Parts of the game and the loader. They are never files in the folder. */
    private static final Set<String> BUILT_IN = new HashSet<>(Arrays.asList(
            "minecraft", "java", "fabricloader", "fabric-loader", "quilt_loader", "forge", "neoforge", "fml", "mixinextras"));

    final List<Problem> problems = new ArrayList<>();
    final int files;
    Mod.Loader loader;
    String minecraft;
    /** The version was worked out from the mods, not given. */
    boolean guessed;

    private final boolean server;
    final List<Jar> jars;
    private final Map<String, List<Found>> byId = new TreeMap<>();
    private final List<Found> found = new ArrayList<>();

    Check(File folder, Mod.Loader loader, String minecraft, boolean server) {
        this.server = server;
        File[] all = folder.listFiles((dir, name) -> name.toLowerCase(Locale.ROOT).endsWith(".jar"));
        List<File> sorted = new ArrayList<>(Arrays.asList(all == null ? new File[0] : all));
        sorted.removeIf(file -> !file.isFile());
        Collections.sort(sorted);
        jars = new ArrayList<>();
        for (File file : sorted) jars.add(Jar.read(file));
        files = jars.size();
        this.loader = loader != null ? loader : usualLoader();
        for (Jar jar : jars) collect(jar, jar, true);
        guessed = minecraft == null;
        this.minecraft = minecraft != null ? minecraft : usualMinecraft();
        broken();
        wrongLoader();
        twice();
        relations();
        if (server) clientOnly();
    }

    // ---- what kind of folder is this

    private boolean loads(Mod mod, Mod.Loader with) {
        if (mod.loader == with) return true;
        if (with == Mod.Loader.QUILT && mod.loader == Mod.Loader.FABRIC) return true;
        // the first NeoForge was still able to load Forge mods
        return with == Mod.Loader.NEOFORGE && mod.loader == Mod.Loader.FORGE && "1.20.1".equals(minecraft);
    }

    private Mod.Loader usualLoader() {
        Mod.Loader best = null;
        int most = 0;
        for (Mod.Loader one : Mod.Loader.values()) {
            int count = 0;
            for (Jar jar : jars) if (jar.mods.stream().anyMatch(mod -> mod.loader == one)) count++;
            if (count > most) {
                most = count;
                best = one;
            }
        }
        return best;
    }

    private void collect(Jar jar, Jar outer, boolean top) {
        Set<String> seen = new HashSet<>();
        for (Mod mod : jar.mods) {
            // a jar with a Fabric and a Quilt file is still one mod
            if (!loads(mod, loader) || !seen.add(mod.id)) continue;
            Found one = new Found(mod, outer, top);
            found.add(one);
            byId.computeIfAbsent(mod.id, id -> new ArrayList<>()).add(one);
            for (String id : mod.provides) byId.computeIfAbsent(id, i -> new ArrayList<>()).add(one);
        }
        for (Jar inner : jar.inside) collect(inner, outer, false);
    }

    private static final Pattern NUMBER = Pattern.compile("\\d+\\.\\d+(\\.\\d+)?");

    /** The version of Minecraft that suits the most mods, the newest one if there are several. */
    private String usualMinecraft() {
        Set<String> candidates = new LinkedHashSet<>();
        List<Mod.Relation> wishes = new ArrayList<>();
        for (Found one : found) {
            if (!one.top) continue;
            for (Mod.Relation relation : one.mod.relations) {
                if (relation.kind != Mod.Kind.NEEDS || !relation.id.equals("minecraft")) continue;
                wishes.add(relation);
                Matcher matcher = NUMBER.matcher(relation.range);
                while (matcher.find()) candidates.add(matcher.group());
            }
        }
        String best = null;
        int most = 0;
        for (String candidate : candidates) {
            int count = 0;
            for (Mod.Relation wish : wishes) if (suits(wish, candidate) == Boolean.TRUE) count++;
            if (count > most || count == most && best != null && Version.compare(candidate, best) != null && Version.compare(candidate, best) > 0) {
                most = count;
                best = candidate;
            }
        }
        return most > 0 ? best : null;
    }

    /** Like VersionSupportMatrix in Forge and NeoForge: these versions also load the mods of the one before. */
    private Boolean suits(Mod.Relation relation, String version) {
        Boolean fits = relation.accepts(version);
        if (fits != Boolean.FALSE || relation.fabric != null) return fits;
        if (version.equals("1.21.1")) return relation.accepts("1.21");
        if (version.equals("1.19.2")) return relation.accepts("1.19.1");
        if (version.equals("1.21.8") && loader == Mod.Loader.NEOFORGE) return relation.accepts("1.21.7");
        return fits;
    }

    // ---- the checks

    private void broken() {
        for (Jar jar : jars) {
            if (jar.broken != null) problems.add(new Problem(jar.file + " is damaged", "Reason: " + jar.broken + ".", "Delete it and download it again.", null, jar.file));
        }
    }

    private void wrongLoader() {
        if (loader == null) return;
        boolean connector = byId.containsKey("connectormod") || byId.containsKey("connector");
        for (Jar jar : jars) {
            if (jar.mods.isEmpty() || jar.mods.stream().anyMatch(mod -> loads(mod, loader))) continue;
            Mod.Loader own = jar.mods.get(0).loader;
            if (connector && own == Mod.Loader.FABRIC) continue;
            problems.add(new Problem(jar.file + " is for " + own.title, "The other mods are for " + loader.title + ". " + jar.mods.get(0).name + " will not load with them.",
                    "Download the " + loader.title + " file of this mod, or remove it.", jar.mods.get(0).name, jar.file));
        }
    }

    private void twice() {
        for (Map.Entry<String, List<Found>> entry : byId.entrySet()) {
            Set<String> names = new LinkedHashSet<>();
            String name = null;
            for (Found one : entry.getValue()) {
                if (!one.top || !one.mod.id.equals(entry.getKey())) continue;
                names.add(one.jar.file);
                name = one.mod.name;
            }
            if (names.size() > 1) problems.add(new Problem(name + " is there " + (names.size() == 2 ? "twice" : names.size() + " times"),
                    "Files: " + String.join(", ", names) + ".", "Keep only the newest one that suits your Minecraft.", null, names.toArray(new String[0])));
        }
    }

    private void relations() {
        // one missing mod is one problem, however many mods want it
        Map<String, Set<String>> missing = new LinkedHashMap<>();
        for (Found one : found) {
            if (one.mod.side.equals(server ? "client" : "server")) continue;
            for (Mod.Relation relation : one.mod.relations) {
                if (relation.side.equals(server ? "client" : "server") || relation.id.equals(one.mod.id)) continue;
                boolean game = relation.id.equals("minecraft");
                if (relation.kind == Mod.Kind.BREAKS) {
                    if (!BUILT_IN.contains(relation.id)) breaks(one, relation);
                } else if (game) {
                    // the outer file already says it for everything inside
                    if (one.top && minecraft != null && suits(relation, minecraft) == Boolean.FALSE) {
                        problems.add(new Problem(one.jar.file + " is for another Minecraft", one.mod.name + " wants Minecraft " + relation.range + ", "
                                + (guessed ? "most of the other mods suit " : "you have ") + minecraft + ".", "Download the file of this mod for " + minecraft + ".", one.mod.name, one.jar.file));
                    }
                } else if (!BUILT_IN.contains(relation.id)) {
                    needs(one, relation, missing);
                }
            }
        }
        for (Map.Entry<String, Set<String>> entry : missing.entrySet()) {
            problems.add(new Problem(entry.getKey() + " is missing", "Needed by " + String.join(", ", entry.getValue()) + ".",
                    "Download it for " + loader.title + (minecraft == null ? "" : " and Minecraft " + minecraft) + ".", entry.getKey()));
        }
    }

    private void needs(Found one, Mod.Relation relation, Map<String, Set<String>> missing) {
        List<Found> there = byId.get(relation.id);
        if (there == null) {
            boolean any = relation.range.isEmpty() || relation.range.equals("*") || relation.range.contains("$");
            missing.computeIfAbsent(known(relation.id), id -> new LinkedHashSet<>()).add(one.mod.name + (any ? "" : " (" + relation.range + ")"));
            return;
        }
        for (Found other : there) {
            // for a name that is only provided, the version of the provider says nothing certain
            if (!other.mod.id.equals(relation.id) || relation.accepts(other.mod.version) != Boolean.FALSE) return;
        }
        Found other = there.get(0);
        problems.add(new Problem(one.mod.name + " wants another version of " + other.mod.name, "It needs " + relation.range + ", there is " + other.mod.version + " in " + other.jar.file + ".",
                "Update " + other.mod.name + ", or take a file of " + one.mod.name + " that suits it.", other.mod.name, one.jar.file, other.jar.file));
    }

    /** Players download "Fabric API", they never see the names of its parts. */
    private static String known(String id) {
        return id.equals("fabric") || id.equals("fabric-api") || id.matches("fabric-[a-z-]+-(v\\d+|base)") ? "Fabric API" : id;
    }

    private void breaks(Found one, Mod.Relation relation) {
        for (Found other : byId.getOrDefault(relation.id, Collections.<Found>emptyList())) {
            if (!other.mod.id.equals(relation.id) || relation.accepts(other.mod.version) != Boolean.TRUE) continue;
            boolean any = relation.range.isEmpty() || relation.range.equals("*");
            problems.add(new Problem(one.mod.name + " does not work with " + other.mod.name, one.jar.file + " refuses to run together with " + other.jar.file
                    + (any ? "" : " (versions " + relation.range + ")") + ".", any ? "Remove one of the two." : "Update both. If that does not help, remove one of them.", null, one.jar.file, other.jar.file));
            return;
        }
    }

    private void clientOnly() {
        for (Found one : found) {
            if (one.top && one.mod.side.equals("client")) {
                problems.add(new Problem(one.jar.file + " is only for players", one.mod.name + " does nothing on a server, and some mods of this kind stop it.", "Remove it from the server.", null, one.jar.file));
            }
        }
    }

    // ---- words

    String summary() {
        if (files == 0) return "There is no jar file in this folder.";
        String kind = loader == null ? "no known mod format" : loader.title + (minecraft == null ? "" : ", Minecraft " + minecraft + (guessed ? " (worked out from the mods)" : ""));
        return files + (files == 1 ? " file, " : " files, ") + kind;
    }

    String text() {
        StringBuilder out = new StringBuilder(summary()).append("\n\n");
        if (files > 0 && problems.isEmpty()) out.append("No problem found.\n");
        for (Problem problem : problems) out.append("x ").append(problem.title).append("\n  ").append(problem.why).append("\n  ").append(problem.fix).append("\n\n");
        return out.toString();
    }
}
