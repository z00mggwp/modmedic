# Contributing

`sh build.sh` compiles everything and runs the tests. It has to pass on Java 8 syntax, without libraries.

- `Jar.java` reads the formats of the loaders.
- `Version.java` compares versions. If the order is not certain, the answer is null and nobody is blamed. Please keep it so: a false alarm costs people more time than a missed problem.
- `Check.java` holds the checks and their words.

For a wrong answer, open an issue with the names and versions of the mods.
