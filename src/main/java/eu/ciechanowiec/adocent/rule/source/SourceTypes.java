package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.CommonField;
import eu.ciechanowiec.adocent.facts.CorrespondenceField;
import eu.ciechanowiec.adocent.facts.DocumentField;
import eu.ciechanowiec.adocent.facts.InstrumentType;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.MediaType;
import eu.ciechanowiec.adocent.facts.PublicationField;
import eu.ciechanowiec.adocent.facts.RecordType;
import eu.ciechanowiec.adocent.facts.SourceFieldName;
import eu.ciechanowiec.adocent.facts.SourceType;
import eu.ciechanowiec.adocent.facts.TechnicalField;
import eu.ciechanowiec.adocent.facts.WrittenType;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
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
record SourceTypes(SourceType name, List<SchemaField> required, List<SchemaField> optional) {

    private static final SourceFieldName DATE = CommonField.DATE;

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
    static Optional<SourceTypes> named(SourceType name) {
        return CATALOG.stream().filter(type -> type.name().equals(name)).findFirst();
    }

    /**
     * Names every type of the catalog.
     *
     * @return the names, in the order the catalog declares them
     */
    static List<String> names(Language language) {
        return CATALOG.stream().map(type -> WordingCatalog.carried().text(type.name(), language)).toList();
    }

    /**
     * Gives the fields of the type, the required ones first.
     *
     * @return the fields, in the order an entry of this type writes them
     */
    List<SchemaField> fields() {
        return Stream.concat(this.required().stream(), this.optional().stream()).toList();
    }

    private static SchemaField text(SourceFieldName key) {
        return new SchemaField(key, FieldShape.TEXT);
    }

    private static SchemaField shaped(SourceFieldName key, FieldShape shape) {
        return new SchemaField(key, shape);
    }

    private static List<SourceTypes> catalog() {
        return Stream.of(instruments(), records(), writings(), works()).flatMap(List::stream).toList();
    }

    private static List<SourceTypes> instruments() {
        return List.of(
            new SourceTypes(
                InstrumentType.CONTRACT,
                List.of(text(DocumentField.PARTIES)),
                List.of(
                    shaped(DocumentField.CONCLUDED_ON, FieldShape.PARTIAL_DATE), text(DocumentField.GOVERNING_LAW)
                )
            ),
            new SourceTypes(
                InstrumentType.LEGAL_SOURCE,
                List.of(text(DocumentField.ISSUING_BODY), text(CommonField.IDENTIFIER)),
                List.of(shaped(DATE, FieldShape.PARTIAL_DATE))
            ),
            new SourceTypes(
                InstrumentType.OFFICIAL_RECORD, List.of(text(DocumentField.REGISTER)), List.of(
                    text(DocumentField.ENTRY_NUMBER)
                )
            ),
            new SourceTypes(
                InstrumentType.FINANCIAL_RECORD,
                List.of(text(DocumentField.ISSUER)),
                List.of(
                    text(DocumentField.KIND), text(DocumentField.NUMBER), shaped(DATE, FieldShape.PARTIAL_DATE),
                    text(DocumentField.AMOUNT)
                )
            ),
            new SourceTypes(
                InstrumentType.STANDARD,
                List.of(text(CommonField.IDENTIFIER)),
                List.of(
                    text(DocumentField.ISSUING_BODY), shaped(CommonField.YEAR, FieldShape.YEAR), text(
                        CommonField.VERSION
                    )
                )
            )
        );
    }

    private static List<SourceTypes> records() {
        return List.of(
            new SourceTypes(
                RecordType.CORRESPONDENCE,
                List.of(text(CorrespondenceField.PARTICIPANTS)),
                List.of(
                    text(CorrespondenceField.PLATFORM), text(CorrespondenceField.SENDER), text(
                        CorrespondenceField.ADDRESSEE
                    ),
                    shaped(CorrespondenceField.SENT_ON, FieldShape.PARTIAL_DATE), text(CorrespondenceField.TIME_RANGE),
                    text(
                        CorrespondenceField.SUBJECT
                    )
                )
            ),
            new SourceTypes(
                RecordType.EMAIL,
                List.of(
                    shaped(CorrespondenceField.SENDER, FieldShape.MAILBOX), shaped(
                        CorrespondenceField.SENT_ON, FieldShape.MOMENT
                    )
                ),
                List.of(
                    text(CorrespondenceField.RECIPIENTS), text(CorrespondenceField.SUBJECT), text(
                        CorrespondenceField.TIME_RANGE
                    )
                )
            ),
            new SourceTypes(
                RecordType.MINUTES,
                List.of(shaped(CorrespondenceField.HELD_ON, FieldShape.PARTIAL_DATE)),
                List.of(text(CorrespondenceField.PARTICIPANTS), text(CorrespondenceField.RECORDER))
            ),
            new SourceTypes(
                RecordType.TICKET,
                List.of(text(TechnicalField.TRACKER), text(TechnicalField.TICKET_NUMBER)),
                List.of(text(TechnicalField.TICKET_STATE))
            ),
            new SourceTypes(
                RecordType.REPOSITORY,
                List.of(text(TechnicalField.HOST_AND_PATH)),
                List.of(text(TechnicalField.COMMIT), text(TechnicalField.BRANCH))
            )
        );
    }

    private static List<SourceTypes> writings() {
        return List.of(
            new SourceTypes(
                WrittenType.REPORT,
                List.of(),
                List.of(
                    text(CommonField.AUTHOR), shaped(DATE, FieldShape.PARTIAL_DATE), text(
                        DocumentField.PERIOD_COVERED
                    )
                )
            ),
            new SourceTypes(
                WrittenType.SPECIFICATION,
                List.of(text(TechnicalField.SYSTEM)),
                List.of(
                    text(CommonField.AUTHOR), shaped(DATE, FieldShape.PARTIAL_DATE), text(CommonField.VERSION)
                )
            ),
            new SourceTypes(
                WrittenType.PUBLICATION,
                List.of(text(CommonField.AUTHORS)),
                List.of(
                    shaped(CommonField.YEAR, FieldShape.YEAR), text(PublicationField.PUBLISHER),
                    text(PublicationField.EDITION), text(PublicationField.ISBN), text(PublicationField.DOI)
                )
            ),
            new SourceTypes(
                WrittenType.WEB_PAGE,
                List.of(),
                List.of(text(PublicationField.SITE), shaped(PublicationField.PUBLISHED_ON, FieldShape.PARTIAL_DATE))
            ),
            new SourceTypes(
                WrittenType.OTHER,
                List.of(text(CommonField.DESCRIPTION)),
                List.of(shaped(DATE, FieldShape.PARTIAL_DATE), text(CommonField.VERSION))
            )
        );
    }

    private static List<SourceTypes> works() {
        return List.of(
            new SourceTypes(
                MediaType.PRESENTATION,
                List.of(),
                List.of(
                    text(CommonField.AUTHOR), shaped(DATE, FieldShape.PARTIAL_DATE), text(PublicationField.SLIDES)
                )
            ),
            new SourceTypes(
                MediaType.WORKBOOK,
                List.of(),
                List.of(
                    text(PublicationField.OWNER), shaped(DATE, FieldShape.PARTIAL_DATE), text(PublicationField.SHEETS)
                )
            ),
            new SourceTypes(
                MediaType.SYSTEM_OUTPUT,
                List.of(text(TechnicalField.SYSTEM)),
                List.of(text(TechnicalField.QUERY), shaped(TechnicalField.CAPTURED_ON, FieldShape.PARTIAL_DATE))
            ),
            new SourceTypes(
                MediaType.IMAGE,
                List.of(text(TechnicalField.DEPICTS)),
                List.of(
                    text(TechnicalField.CAPTURED_AS), shaped(TechnicalField.CAPTURED_ON, FieldShape.PARTIAL_DATE),
                    text(TechnicalField.PLACE)
                )
            ),
            new SourceTypes(
                MediaType.RECORDING,
                List.of(text(TechnicalField.MEDIUM)),
                List.of(
                    shaped(DATE, FieldShape.PARTIAL_DATE), text(CorrespondenceField.PARTICIPANTS), shaped(
                        TechnicalField.DURATION, FieldShape.DURATION
                    )
                )
            )
        );
    }
}
