package eu.ciechanowiec.adocent.config;

import eu.ciechanowiec.adocent.host.FailedRunException;
import eu.ciechanowiec.adocent.host.resource.CarriedJson;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;
import tools.jackson.databind.JsonNode;

/**
 * The attributes every document header declares, as the bundled document header catalog requires.
 *
 * <p>A project chooses its own {@code document.header} fragment, but not below this minimum: the
 * fragment declares each attribute of the catalog once, with a value the catalog allows. The one
 * exception is the language attribute. Its value differs between the documents of one project, so
 * the shared fragment never declares it, and each document declares it on the line after the
 * fragment instead.
 */
public final class RequiredHeader {

    private static final JsonNode CATALOG = new CarriedJson("document-header").parsed();

    private static final String PREFIX = "The document.header required document fragment ";

    private static final String REQUIREMENT = "requirement";

    private static final String LANGUAGE = "documentLanguage";

    /*
     * An address a browser can fetch from any document and from a page sent outside the repository: the https
     * scheme, a host, and an optional path, query or fragment, with no whitespace anywhere.
     */
    private static final Pattern ADDRESS = Pattern.compile("^https://[^\\s/?#]+(?:[/?#]\\S*)?$");

    private final List<Requirement> requirements;

    private final String language;

    /**
     * Reads the requirements of the catalog the JAR carries.
     */
    public RequiredHeader() {
        this(CATALOG);
    }

    RequiredHeader(JsonNode catalog) {
        List<JsonNode> entries = catalog.valueStream().toList();
        List<String> languages = entries.stream()
            .filter(RequiredHeader::declaresLanguage)
            .map(entry -> entry.get("attribute").asString())
            .toList();
        if (languages.size() != 1) {
            throw new FailedRunException("The document header catalog has to name exactly one language attribute");
        }
        this.language = languages.getFirst();
        this.requirements = entries.stream()
            .filter(entry -> !declaresLanguage(entry))
            .map(Requirement::of)
            .toList();
    }

    private static boolean declaresLanguage(JsonNode entry) {
        return LANGUAGE.equals(entry.get(REQUIREMENT).asString());
    }

    /**
     * Names the attribute each document declares on the line after the header fragment.
     *
     * @return the name of the attribute whose value is the document language
     */
    public String languageAttribute() {
        return this.language;
    }

    /**
     * Refuses a header fragment that falls below the required minimum.
     *
     * @param fragment the normalized fragment text
     * @throws FailedRunException when the fragment declares the language attribute, or misses,
     *                            repeats or changes a required attribute
     */
    void validated(String fragment) {
        List<Declared> declared = fragment.lines()
            .flatMap(line -> AttributeEntry.read(line).map(entry -> new Declared(line.strip(), entry)).stream())
            .toList();
        named(declared, this.language).findFirst().ifPresent(
            found -> {
                throw new FailedRunException(
                    PREFIX + "can't declare `%s`, because each document declares its own language ".formatted(
                        found.line()
                    )
                        + "on the line after the fragment"
                );
            }
        );
        this.requirements.forEach(requirement -> checked(requirement, declared));
    }

    private static void checked(Requirement requirement, List<Declared> declared) {
        List<Declared> found = named(declared, requirement.attribute()).toList();
        if (found.isEmpty()) {
            throw new FailedRunException(PREFIX + "has to declare " + requirement.described());
        }
        if (found.size() > 1) {
            throw new FailedRunException(
                PREFIX + "declares the %s attribute more than once".formatted(requirement.attribute())
            );
        }
        Declared only = found.getFirst();
        if (!requirement.met(only.entry())) {
            throw new FailedRunException(
                PREFIX + "has to declare %s in place of `%s`".formatted(requirement.described(), only.line())
            );
        }
    }

    private static Stream<Declared> named(List<Declared> declared, String attribute) {
        return declared.stream().filter(candidate -> candidate.entry().name().equals(attribute));
    }

    private record Declared(String line, AttributeEntry entry) {
    }

    private enum Kind {

        FIXED("fixed"),
        UNSET("unset"),
        ANY_VALUE("anyValue"),
        HTTPS_URL("httpsUrl");

        private final String written;

        Kind(String written) {
            this.written = written;
        }

        static Kind of(String written) {
            return Stream.of(values())
                .filter(kind -> kind.written.equals(written))
                .findFirst()
                .orElseThrow(
                    () -> new FailedRunException("The document header catalog names the unknown requirement " + written)
                );
        }
    }

    private record Requirement(String attribute, Kind kind, List<String> values) {

        static Requirement of(JsonNode entry) {
            return new Requirement(
                entry.get("attribute").asString(),
                Kind.of(entry.get(REQUIREMENT).asString()),
                Optional.ofNullable(entry.get("values"))
                    .map(values -> values.valueStream().map(JsonNode::asString).toList())
                    .orElseGet(List::of)
            );
        }

        boolean met(AttributeEntry entry) {
            return entry.unset() ? this.kind() == Kind.UNSET : this.accepts(entry.value());
        }

        private boolean accepts(String value) {
            return switch (this.kind()) {
                case FIXED -> this.values().contains(value);
                case UNSET -> false;
                case ANY_VALUE -> !value.isBlank();
                case HTTPS_URL -> ADDRESS.matcher(value).matches();
            };
        }

        String described() {
            return switch (this.kind()) {
                case FIXED -> this.values().stream()
                    .map(value -> "`" + declaration(this.attribute(), value) + "`")
                    .collect(Collectors.joining(" or "));
                case UNSET -> "`:!%s:`".formatted(this.attribute());
                case ANY_VALUE -> "`:%s:` with a nonblank value".formatted(this.attribute());
                case HTTPS_URL -> "`:%s:` with an https:// address".formatted(this.attribute());
            };
        }

        private static String declaration(String attribute, String value) {
            return value.isEmpty() ? ":%s:".formatted(attribute) : ":%s: %s".formatted(attribute, value);
        }
    }
}
