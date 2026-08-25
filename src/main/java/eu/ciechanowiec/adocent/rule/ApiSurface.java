package eu.ciechanowiec.adocent.rule;

import java.util.List;
import java.util.stream.Stream;

/**
 * Every type the custom rule API exposes, in the order it is worth reading them.
 *
 * <p>The list is written out rather than discovered, because the order a reader needs is not an
 * order a scan can produce: what a rule implements comes first, what it answers with comes next, and
 * the document model comes last, from the document itself down to the parts it holds. A conformance
 * test holds this list to the package, so a type added to the API and left out here fails the build
 * rather than quietly going unreported.
 *
 * <p>The groups are named one by one rather than in a single list, so each of them names a handful
 * of related types and the order of the whole is the order the groups are read in.
 */
record ApiSurface() {

    List<Class<?>> types() {
        return Stream.of(
            new RuleTypes().types(),
            new SourceTypes().types(),
            new ReadingTypes().types(),
            new BodyTypes().types(),
            new MarkupTypes().types()
        ).flatMap(List::stream).toList();
    }
}
