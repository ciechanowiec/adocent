package eu.ciechanowiec.adocent.host.guarded.ignore;

import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * The paths every adocent project has Git ignore, as the JAR carries them.
 *
 * <p>The resource names each pattern beside a probe: one path the pattern ignores, standing for every
 * path it does. What is guaranteed is that Git ignores each probe, rather than that the project's
 * {@code .gitignore} holds each line, so a project writing the same effect in its own words keeps its
 * own words. A probe narrower than its pattern would let a narrower line pass, so every probe is a
 * path no project lists by name.
 *
 * @param lines the lines of the resource that say anything, group headings included
 */
public record IgnoreGuarantee(List<String> lines) {

    private static final String HEADING = "#";

    private static final String SEPARATOR = "\t";

    private static final String BREAK = "\n";

    public IgnoreGuarantee {
        lines = List.copyOf(lines);
    }

    @Override
    public List<String> lines() {
        return List.copyOf(this.lines);
    }

    /**
     * Reads the guarantee from the project-file catalog the JAR carries.
     *
     * @return the guarantee, group by group
     */
    public static IgnoreGuarantee carried() {
        return new IgnoreGuarantee(
            new CarriedJson("project-files").parsed().get("ignoredPaths").valueStream().flatMap(
                group -> Stream.concat(
                    Stream.of("# " + group.get("group").asString()),
                    group.get("paths").valueStream().map(
                        entry -> entry.get("pattern").asString() + SEPARATOR + entry.get("example").asString()
                    )
                )
            ).toList()
        );
    }

    /**
     * Gives the patterns of the guarantee without the group headings.
     *
     * @return each pattern with the path it ignores
     */
    public List<IgnoredPattern> patterns() {
        return this.lines().stream()
            .filter(line -> !line.startsWith(HEADING))
            .map(line -> line.split(SEPARATOR, -1))
            .map(fields -> new IgnoredPattern(fields[0], fields[1]))
            .toList();
    }

    /**
     * The whole guarantee written out as a .gitignore of its own, for a project that has none. Every
     * group opens with its heading, and a blank line separates one group from the next.
     *
     * @return the content of the file
     */
    public String written() {
        return this.lines().stream()
            .flatMap(
                line -> line.startsWith(HEADING) && !line.equals(this.lines().getFirst())
                    ? Stream.of("", line)
                    : Stream.of(line.split(SEPARATOR, -1)[0])
            ).collect(Collectors.joining(BREAK, "", BREAK));
    }
}
