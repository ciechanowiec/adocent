package eu.ciechanowiec.adocent.rule.source;

import java.util.List;
import java.util.Optional;
import java.util.stream.Stream;

/**
 * One type of the closed catalog of source types, with the fields that type fixes.
 *
 * <p>The type names what kind of artifact a source is, and each kind has fields that are
 * constitutional for it: a contract has parties, an email has a sender and a moment it was sent, a
 * standard has an identifier. The catalog is closed, with a fallback for an artifact none of the
 * other nineteen describes, so that a source is never left described by a word the reader has to
 * guess the meaning of.
 *
 * @param name     the word the type is stated by
 * @param required the fields an entry of this type always carries
 * @param optional the fields an entry of this type carries when it has them
 */
record SourceTypes(String name, List<SchemaField> required, List<SchemaField> optional) {

    private static final String DATE = "Date";

    private static final List<SourceTypes> CATALOG = catalog();

    /**
     * Copies the fields so that the type stays the type the catalog declares.
     */
    SourceTypes {
        required = List.copyOf(required);
        optional = List.copyOf(optional);
    }

    @Override
    public List<SchemaField> required() {
        return List.copyOf(this.required);
    }

    @Override
    public List<SchemaField> optional() {
        return List.copyOf(this.optional);
    }

    /**
     * Finds the type a bibliography entry states.
     *
     * @param name the word the entry states its type by
     * @return the type, or nothing when the catalog carries no type of that name
     */
    static Optional<SourceTypes> named(String name) {
        return CATALOG.stream().filter(type -> type.name().equals(name)).findFirst();
    }

    /**
     * Names every type of the catalog.
     *
     * @return the names, in the order the catalog declares them
     */
    static List<String> names() {
        return CATALOG.stream().map(SourceTypes::name).toList();
    }

    /**
     * Gives the fields of the type, the required ones first.
     *
     * @return the fields, in the order an entry of this type writes them
     */
    List<SchemaField> fields() {
        return Stream.concat(this.required().stream(), this.optional().stream()).toList();
    }

    private static SchemaField text(String key) {
        return new SchemaField(key, FieldShape.TEXT);
    }

    private static SchemaField shaped(String key, FieldShape shape) {
        return new SchemaField(key, shape);
    }

    private static List<SourceTypes> catalog() {
        return Stream.of(instruments(), records(), writings(), works()).flatMap(List::stream).toList();
    }

    private static List<SourceTypes> instruments() {
        return List.of(
            new SourceTypes(
                "Contract",
                List.of(text("Parties")),
                List.of(shaped("Concluded on", FieldShape.PARTIAL_DATE), text("Governing law"))
            ),
            new SourceTypes(
                "Legal source",
                List.of(text("Issuing body"), text("Identifier")),
                List.of(shaped(DATE, FieldShape.PARTIAL_DATE))
            ),
            new SourceTypes("Official record", List.of(text("Register")), List.of(text("Entry number"))),
            new SourceTypes(
                "Financial record",
                List.of(text("Issuer")),
                List.of(text("Kind"), text("Number"), shaped(DATE, FieldShape.PARTIAL_DATE), text("Amount"))
            ),
            new SourceTypes(
                "Standard",
                List.of(text("Identifier")),
                List.of(text("Issuing body"), shaped("Year", FieldShape.YEAR), text("Version"))
            )
        );
    }

    private static List<SourceTypes> records() {
        return List.of(
            new SourceTypes(
                "Correspondence",
                List.of(text("Participants")),
                List.of(
                    text("Platform"), text("Sender"), text("Addressee"),
                    shaped("Sent on", FieldShape.PARTIAL_DATE), text("Time range"), text("Subject")
                )
            ),
            new SourceTypes(
                "Email",
                List.of(shaped("Sender", FieldShape.MAILBOX), shaped("Sent on", FieldShape.MOMENT)),
                List.of(text("Recipients"), text("Subject"), text("Time range"))
            ),
            new SourceTypes(
                "Minutes",
                List.of(shaped("Held on", FieldShape.PARTIAL_DATE)),
                List.of(text("Participants"), text("Recorder"))
            ),
            new SourceTypes(
                "Ticket",
                List.of(text("Tracker"), text("Ticket number")),
                List.of(text("Ticket state"))
            ),
            new SourceTypes(
                "Repository",
                List.of(text("Host and path")),
                List.of(text("Commit"), text("Branch"))
            )
        );
    }

    private static List<SourceTypes> writings() {
        return List.of(
            new SourceTypes(
                "Report",
                List.of(),
                List.of(text("Author"), shaped(DATE, FieldShape.PARTIAL_DATE), text("Period covered"))
            ),
            new SourceTypes(
                "Specification",
                List.of(text("System")),
                List.of(text("Author"), shaped(DATE, FieldShape.PARTIAL_DATE), text("Version"))
            ),
            new SourceTypes(
                "Publication",
                List.of(text("Authors")),
                List.of(
                    shaped("Year", FieldShape.YEAR), text("Publisher"),
                    text("Edition"), text("ISBN"), text("DOI")
                )
            ),
            new SourceTypes(
                "Web page",
                List.of(),
                List.of(text("Site"), shaped("Published on", FieldShape.PARTIAL_DATE))
            ),
            new SourceTypes(
                "Other",
                List.of(text("Description")),
                List.of(shaped(DATE, FieldShape.PARTIAL_DATE), text("Version"))
            )
        );
    }

    private static List<SourceTypes> works() {
        return List.of(
            new SourceTypes(
                "Presentation",
                List.of(),
                List.of(text("Author"), shaped(DATE, FieldShape.PARTIAL_DATE), text("Slides"))
            ),
            new SourceTypes(
                "Workbook",
                List.of(),
                List.of(text("Owner"), shaped(DATE, FieldShape.PARTIAL_DATE), text("Sheets"))
            ),
            new SourceTypes(
                "System output",
                List.of(text("System")),
                List.of(text("Query"), shaped("Captured on", FieldShape.PARTIAL_DATE))
            ),
            new SourceTypes(
                "Image",
                List.of(text("Depicts")),
                List.of(text("Captured as"), shaped("Captured on", FieldShape.PARTIAL_DATE), text("Place"))
            ),
            new SourceTypes(
                "Recording",
                List.of(text("Medium")),
                List.of(
                    shaped(DATE, FieldShape.PARTIAL_DATE), text("Participants"), shaped("Duration", FieldShape.DURATION)
                )
            )
        );
    }
}
