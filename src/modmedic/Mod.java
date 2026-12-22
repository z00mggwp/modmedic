package modmedic;

import java.util.ArrayList;
import java.util.List;

/** What one mod says about itself in one of the formats. */
final class Mod {
    enum Loader {
        FABRIC("Fabric"), QUILT("Quilt"), FORGE("Forge"), NEOFORGE("NeoForge");

        final String title;

        Loader(String title) {
            this.title = title;
        }
    }

    enum Kind { NEEDS, BREAKS }

    static final class Relation {
        final Kind kind;
        final String id;
        /** The range as written, for people. */
        final String range;
        final List<String> fabric;
        /** "client", "server" or "". */
        final String side;

        Relation(Kind kind, String id, String range, List<String> fabric, String side) {
            this.kind = kind;
            this.id = id;
            this.range = range;
            this.fabric = fabric;
            this.side = side;
        }

        Boolean accepts(String version) {
            return fabric != null ? Version.fabric(version, fabric) : Version.maven(version, range);
        }
    }

    final Loader loader;
    String id = "";
    String version = "";
    String name = "";
    /** "client", "server" or "". */
    String side = "";
    final List<String> provides = new ArrayList<>();
    final List<Relation> relations = new ArrayList<>();

    Mod(Loader loader) {
        this.loader = loader;
    }
}
