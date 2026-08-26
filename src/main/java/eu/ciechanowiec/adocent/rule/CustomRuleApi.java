package eu.ciechanowiec.adocent.rule;

import eu.ciechanowiec.adocent.api.Rule;
import eu.ciechanowiec.adocent.host.CarriedResource;

/**
 * The custom rule API written out as Java declarations, followed by one complete example.
 *
 * <p>The declarations are a document the JAR carries rather than a listing read off the loaded
 * classes. A class file keeps no parameter name and no declaration order, so a listing derived from
 * one names every parameter {@code arg0} and orders the members by accident, and both of those are
 * what a rule author opens this to read. A test holds the document to the API of the JAR that
 * carries it, so a type or a member the two disagree about fails the build rather than reaching an
 * author as a false signature.
 */
public record CustomRuleApi() {

    private static final String DECLARATIONS = "/rule/custom-rule-api.txt";

    private static final String EXAMPLE = "/rule/custom-rule-example.txt";

    private static final String BETWEEN = "\n\n";

    /**
     * Writes the whole of the API, and one rule written against it.
     *
     * @return the declarations of every exposed type, followed by a complete example
     */
    public String text() {
        return String.join(
            BETWEEN,
            "The adocent custom rule API, package %s.".formatted(Rule.class.getPackageName()),
            new CarriedResource(DECLARATIONS).text().strip(),
            new CarriedResource(EXAMPLE).text().strip()
        );
    }
}
