package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.facts.term.CorrespondenceField;
import eu.ciechanowiec.adocent.facts.term.RecordType;
import eu.ciechanowiec.adocent.facts.term.SourceFieldName;
import eu.ciechanowiec.adocent.facts.term.SourceType;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.BasicFieldShape;
import eu.ciechanowiec.adocent.rule.source.entry.EntrySchema;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.entry.SourceTypes;
import eu.ciechanowiec.adocent.rule.source.extraction.ExtractedText;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import eu.ciechanowiec.adocent.rule.source.mail.MailMessage;
import eu.ciechanowiec.adocent.rule.source.mail.Mailbox;
import eu.ciechanowiec.adocent.rule.source.mail.WrittenTime;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Compares the sender and the sending time an email entry records with the message it archives.
 *
 * <p>An email entry names who sent the message and when, and a stored message carries both in its
 * own {@code From} and {@code Date} headers, so the entry is held to the message the file holds. The
 * address is compared with its domain in any letter case and the part before the at sign exactly, and
 * a display name only when the entry records one and the message shows one. The sending time is read
 * as the instant the entry's own date-and-time notation names and compared to the coarser of the two
 * precisions, so an entry that leaves out the seconds is held to the minute.
 *
 * <p>Nothing is guessed. A value the field's shape does not accept is the concern of the rule about
 * field shapes, a zone written as an abbreviation or unknown to the runtime names no instant, and a
 * message whose headers name no one sender or no readable time, or that cannot be read at all, is not
 * compared.
 *
 * @param repository the project that owns the archive
 */
record EmailFields(ProjectRepository repository) implements BuiltInCheck {

    private static final SourceType EMAIL = RecordType.EMAIL;

    private static final SourceFieldName SENDER = CorrespondenceField.SENDER;

    private static final SourceFieldName SENT = CorrespondenceField.SENT_ON;

    /*
     * The entry notation allows more spacing than a locator, a Polish year followed by its
     * abbreviation and a zone right after the clock. The field's shape has already accepted the
     * value, so the parts only need to be found. The zone is only one a written time reads, so an
     * abbreviation that happens to be a region of the runtime's rules is never read as one.
     */
    private static final Pattern NOTATION = Pattern.compile(
        "(?<day>[0-9]{1,2})\\s+(?<month>\\S+)\\s+(?<year>[0-9]{4})(?:\\s+(?:r\\.|roku))?\\s+"
            + "(?<hour>[0-9]{2}):(?<minute>[0-9]{2})(?::(?<second>[0-9]{2}))?+ ?(?<zone>" + WrittenTime.ZONE + ")"
    );

    @Override
    public RuleId id() {
        return SourceReading.rule("EmailFields");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SourceReading reading = new SourceReading(parsed, this.repository());
        return reading.archived()
            .stream()
            .filter(EmailFields::email)
            .flatMap(entry -> this.compared(reading, entry))
            .toList();
    }

    private static boolean email(BibliographyEntry entry) {
        return new EntrySchema(entry).kind().map(SourceTypes::name).filter(EMAIL::equals).isPresent();
    }

    private Stream<Finding> compared(SourceReading reading, BibliographyEntry entry) {
        String path = reading.named(entry).orElse("");
        return reading.file(entry)
            .filter(file -> ArchiveKind.of(file) == ArchiveKind.MAIL)
            .flatMap(file -> new ExtractedText(file, new RecognitionCache(this.repository())).read().messages())
            .flatMap(messages -> messages.messages().stream().findFirst())
            .stream()
            .flatMap(
                message -> Stream.of(sender(reading, entry, message, path), sent(reading, entry, message, path))
            ).flatMap(Optional::stream);
    }

    private static Optional<Finding> sender(
        SourceReading reading, BibliographyEntry entry, MailMessage message, String path
    ) {
        Language language = reading.document().language();
        return Optional.ofNullable(entry.fields().get(SENDER))
            .map(String::strip)
            .filter(value -> BasicFieldShape.MAILBOX.fits(value, language))
            .flatMap(
                value -> Mailbox.written(value)
                    .flatMap(recorded -> message.sender().filter(from -> !recorded.agrees(from)))
                    .map(
                        from -> reading.found(
                            entry, SENDER, WordingCatalog.carried().formatted(
                                SourceMessage.SENDER_DIFFERS, language, reading.label(SENDER), value, path,
                                from.described()
                            )
                        )
                    )
            );
    }

    private static Optional<Finding> sent(
        SourceReading reading, BibliographyEntry entry, MailMessage message, String path
    ) {
        Language language = reading.document().language();
        return Optional.ofNullable(entry.fields().get(SENT))
            .map(String::strip)
            .filter(value -> BasicFieldShape.MOMENT.fits(value, language))
            .flatMap(
                value -> timed(value)
                    .filter(recorded -> !recorded.instants().isEmpty())
                    .flatMap(recorded -> message.sent().filter(moment -> !recorded.names(moment)))
                    .map(
                        moment -> reading.found(
                            entry, SENT, WordingCatalog.carried().formatted(
                                SourceMessage.SENT_DIFFERS, language, reading.label(SENT), value, path,
                                moment.described(language)
                            )
                        )
                    )
            );
    }

    private static Optional<WrittenTime> timed(String value) {
        return Stream.of(NOTATION.matcher(value))
            .filter(Matcher::matches)
            .flatMap(match -> WrittenTime.of(match).stream())
            .findFirst();
    }
}
