package modmedic;

import java.io.ByteArrayOutputStream;
import java.io.File;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.StandardCopyOption;
import java.util.ArrayList;
import java.util.Collections;
import java.util.Enumeration;
import java.util.List;
import java.util.Map;
import java.util.jar.Manifest;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;

/** One file of the mods folder, with everything that is packed inside. */
final class Jar {
    private static final int LIMIT = 8 << 20;

    final String file;
    final List<Mod> mods = new ArrayList<>();
    final List<Jar> inside = new ArrayList<>();
    /** Why the file cannot be read, or null. */
    String broken;
    /** The picture of the mod, or null. */
    byte[] icon;
    private String iconPath;

    /** The name for people. */
    String name() {
        return mods.isEmpty() ? file : mods.get(0).name;
    }

    private Jar(String file) {
        this.file = file;
    }

    static Jar read(File file) {
        return read(file, file.getName(), 0);
    }

    private static Jar read(File file, String name, int depth) {
        Jar jar = new Jar(name);
        if (file.length() == 0) {
            jar.broken = "the file is empty";
            return jar;
        }
        try (ZipFile zip = new ZipFile(file)) {
            jar.metadata(zip);
            if (depth == 0 && jar.iconPath != null) jar.icon = picture(zip, jar.iconPath);
            if (depth < 4) jar.packed(zip, depth);
        } catch (IOException | IllegalArgumentException e) {
            jar.broken = "it is not a complete jar file (" + e.getMessage() + ")";
        }
        return jar;
    }

    private void metadata(ZipFile zip) throws IOException {
        String text = text(zip, "fabric.mod.json");
        if (text != null) guarded("fabric.mod.json", text, this::fabric);
        text = text(zip, "quilt.mod.json");
        if (text != null) guarded("quilt.mod.json", text, this::quilt);
        String version = null;
        ZipEntry manifest = zip.getEntry("META-INF/MANIFEST.MF");
        if (manifest != null) {
            try (InputStream in = zip.getInputStream(manifest)) {
                version = new Manifest(in).getMainAttributes().getValue("Implementation-Version");
            } catch (IOException e) {
                version = null;
            }
        }
        String jarVersion = version;
        text = text(zip, "META-INF/mods.toml");
        if (text != null) guarded("mods.toml", text, t -> forge(t, jarVersion, false));
        text = text(zip, "META-INF/neoforge.mods.toml");
        if (text != null) guarded("neoforge.mods.toml", text, t -> forge(t, jarVersion, true));
    }

    private interface Reader {
        void read(String text);
    }

    private void guarded(String name, String text, Reader reader) {
        try {
            reader.read(text);
        } catch (IllegalArgumentException | ClassCastException e) {
            broken = name + " inside cannot be read (" + e.getMessage() + ")";
        }
    }

    private static byte[] picture(ZipFile zip, String path) {
        try {
            return bytes(zip, path);
        } catch (IOException | IllegalArgumentException e) {
            return null; // letters do as well
        }
    }

    private void icon(Object path) {
        Object one = map(path).isEmpty() ? path : map(path).values().iterator().next();
        if (iconPath == null && !string(one).isEmpty()) iconPath = string(one).replaceFirst("^(\\./|/)", "");
    }

    private static String text(ZipFile zip, String name) throws IOException {
        byte[] bytes = bytes(zip, name);
        return bytes == null ? null : new String(bytes, StandardCharsets.UTF_8);
    }

    private static byte[] bytes(ZipFile zip, String name) throws IOException {
        ZipEntry entry = zip.getEntry(name);
        if (entry == null) return null;
        try (InputStream in = zip.getInputStream(entry)) {
            ByteArrayOutputStream out = new ByteArrayOutputStream();
            byte[] buffer = new byte[8192];
            for (int n; (n = in.read(buffer)) > 0;) {
                out.write(buffer, 0, n);
                if (out.size() > LIMIT) throw new IOException(name + " is too large");
            }
            return out.toByteArray();
        }
    }

    private void packed(ZipFile zip, int depth) throws IOException {
        for (Enumeration<? extends ZipEntry> all = zip.entries(); all.hasMoreElements();) {
            ZipEntry entry = all.nextElement();
            String name = entry.getName();
            if (!name.endsWith(".jar") || !name.startsWith("META-INF/")) continue;
            File copy = File.createTempFile("modmedic", ".jar");
            try {
                try (InputStream in = zip.getInputStream(entry)) {
                    Files.copy(in, copy.toPath(), StandardCopyOption.REPLACE_EXISTING);
                }
                inside.add(read(copy, name.substring(name.lastIndexOf('/') + 1), depth + 1));
            } finally {
                Files.deleteIfExists(copy.toPath());
            }
        }
    }

    // ---- the formats

    private static String string(Object value) {
        return value instanceof String ? ((String) value).trim() : "";
    }

    @SuppressWarnings("unchecked")
    private static Map<String, Object> map(Object value) {
        return value instanceof Map ? (Map<String, Object>) value : Collections.<String, Object>emptyMap();
    }

    private static List<?> list(Object value) {
        return value instanceof List ? (List<?>) value : value == null ? Collections.emptyList() : Collections.singletonList(value);
    }

    private static List<String> strings(Object value) {
        List<String> out = new ArrayList<>();
        for (Object one : list(value)) if (one instanceof String) out.add((String) one);
        return out;
    }

    private void fabric(String text) {
        Object root = Json.parse(text);
        // very old files hold a list of mods
        for (Object one : list(root)) {
            Map<String, Object> json = map(one);
            Mod mod = new Mod(Mod.Loader.FABRIC);
            mod.id = string(json.get("id"));
            mod.version = string(json.get("version"));
            mod.name = string(json.get("name"));
            icon(json.get("icon"));
            String side = string(json.get("environment"));
            mod.side = side.equals("client") || side.equals("server") ? side : "";
            mod.provides.addAll(strings(json.get("provides")));
            for (Map.Entry<String, Object> entry : map(json.get("depends")).entrySet()) fabricRelation(mod, Mod.Kind.NEEDS, entry);
            for (Map.Entry<String, Object> entry : map(json.get("breaks")).entrySet()) fabricRelation(mod, Mod.Kind.BREAKS, entry);
            add(mod);
        }
    }

    private static void fabricRelation(Mod mod, Mod.Kind kind, Map.Entry<String, Object> entry) {
        List<String> ranges = strings(entry.getValue());
        mod.relations.add(new Mod.Relation(kind, entry.getKey(), String.join(" or ", ranges), ranges, ""));
    }

    private void quilt(String text) {
        Map<String, Object> json = map(map(Json.parse(text)).get("quilt_loader"));
        Mod mod = new Mod(Mod.Loader.QUILT);
        mod.id = string(json.get("id"));
        mod.version = string(json.get("version"));
        mod.name = string(map(json.get("metadata")).get("name"));
        icon(map(json.get("metadata")).get("icon"));
        for (Object one : list(json.get("provides"))) mod.provides.add(one instanceof String ? (String) one : string(map(one).get("id")));
        quiltRelations(mod, Mod.Kind.NEEDS, json.get("depends"));
        quiltRelations(mod, Mod.Kind.BREAKS, json.get("breaks"));
        add(mod);
    }

    private static void quiltRelations(Mod mod, Mod.Kind kind, Object all) {
        for (Object one : list(all)) {
            // a list inside the list means "any of these", too rare to judge
            if (one instanceof List) continue;
            Map<String, Object> json = map(one);
            if (Boolean.TRUE.equals(json.get("optional")) || json.containsKey("unless")) continue;
            String id = one instanceof String ? (String) one : string(json.get("id"));
            id = id.substring(id.indexOf(':') + 1);
            Object versions = json.get("versions");
            List<String> ranges = versions instanceof Map ? null : strings(versions == null ? "*" : versions);
            if (ranges == null) mod.relations.add(new Mod.Relation(kind, id, "$", null, ""));
            else mod.relations.add(new Mod.Relation(kind, id, String.join(" or ", ranges), ranges, ""));
        }
    }

    private void forge(String text, String jarVersion, boolean neo) {
        Map<String, Object> toml = Toml.parse(text);
        Map<String, Object> dependencies = map(toml.get("dependencies"));
        boolean isNeo = neo;
        for (Object some : dependencies.values()) {
            for (Object one : list(some)) if (string(map(one).get("modId")).equals("neoforge")) isNeo = true;
        }
        for (Object one : list(toml.get("mods"))) {
            Map<String, Object> json = map(one);
            Mod mod = new Mod(isNeo ? Mod.Loader.NEOFORGE : Mod.Loader.FORGE);
            mod.id = string(json.get("modId"));
            mod.name = string(json.get("displayName"));
            mod.version = string(json.get("version"));
            icon(json.get("logoFile") == null ? toml.get("logoFile") : json.get("logoFile"));
            if (mod.version.equals("${file.jarVersion}")) mod.version = jarVersion == null ? "" : jarVersion;
            if (Boolean.TRUE.equals(toml.get("clientSideOnly"))) mod.side = "client";
            for (Object relation : list(dependencies.get(mod.id))) {
                Map<String, Object> r = map(relation);
                String type = string(r.get("type")).toLowerCase();
                boolean needed = type.isEmpty() ? !Boolean.FALSE.equals(r.get("mandatory")) : type.equals("required");
                if (!needed && !type.equals("incompatible")) continue;
                String side = string(r.get("side")).toLowerCase();
                mod.relations.add(new Mod.Relation(needed ? Mod.Kind.NEEDS : Mod.Kind.BREAKS, string(r.get("modId")), string(r.get("versionRange")), null,
                        side.equals("client") || side.equals("server") ? side : ""));
            }
            add(mod);
        }
    }

    private void add(Mod mod) {
        if (mod.id.isEmpty()) return;
        if (mod.name.isEmpty()) mod.name = mod.id;
        mods.add(mod);
    }
}
