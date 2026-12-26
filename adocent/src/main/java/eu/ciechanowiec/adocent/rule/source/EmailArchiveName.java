package eu.ciechanowiec.adocent.rule.source;

import eu.ciechanowiec.adocent.facts.BibliographyEntry;
import eu.ciechanowiec.adocent.facts.Finding;
import eu.ciechanowiec.adocent.facts.RuleId;
import eu.ciechanowiec.adocent.facts.message.SourceMessage;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.host.ProjectRepository;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import eu.ciechanowiec.adocent.rule.source.entry.SourceReading;
import eu.ciechanowiec.adocent.rule.source.extraction.ExtractedText;
import eu.ciechanowiec.adocent.rule.source.extraction.RecognitionCache;
import eu.ciechanowiec.adocent.rule.source.mail.SentMoment;
import eu.ciechanowiec.adocent.rule.source.search.ArchiveKind;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.nio.file.Path;
import java.text.Normalizer;
import java.util.List;
import java.util.Locale;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Asks that an archived stored message be named after the time it was sent.
 *
 * <p>A mail client saves a message under its subject, so two messages of one thread are told apart
 * only by a counter the client appends. The sending time names each message once, so the file name
 * starts with the day and the minute the {@code Date} header of the message the file holds writes, in
 * the offset the header writes them: {@code 2026-09-22-1405}. A short description in lowercase letters
 * and digits joined by hyphens may follow, and its wording is the author's.
 *
 * <p>The finding suggests a name: the time, followed by the subject without its reply and forward
 * prefixes, written in the same letters. A message whose file cannot be read, or whose {@code Date}
 * header names no readable time, is not named, because no time can be read from it without a guess.
 *
 * @param repository the project that owns the archive
 */
record EmailArchiveName(ProjectRepository repository) implements BuiltInCheck {

    private static final String SUFFIX = ".eml";

    private static final Pattern NAME = Pattern.compile(
        "(?<stamp>[0-9]{4}-[0-9]{2}-[0-9]{2}-[0-9]{4})(?:-[a-z0-9]+)*" + Pattern.quote(SUFFIX)
    );

    /*
     * The prefixes English, Polish and German mail clients put before a subject they reply to or
     * forward, repeated as often as the message was passed on.
     */
    private static final Pattern PREFIXES = Pattern.compile(
        "^(?:\\s*(?:re|fwd?|odp|pd|aw|wg)\\s*:)+", Pattern.CASE_INSENSITIVE
    );

    private static final Pattern MARKS = Pattern.compile("\\p{M}+");

    private static final Pattern SEPARATORS = Pattern.compile("[^a-z0-9]+");

    private static final String HYPHEN = "-";

    private static final int WORDS = 6;

    @Override
    public RuleId id() {
        return SourceReading.rule("EmailArchiveName");
    }

    @Override
    public List<Finding> findings(ParsedDocument parsed) {
        SourceReading reading = new SourceReading(parsed, this.repository());
        return reading.archived().stream().flatMap(entry -> this.named(reading, entry).stream()).toList();
    }

    private Optional<Finding> named(SourceReading reading, BibliographyEntry entry) {
        return reading.file(entry)
            .filter(file -> ArchiveKind.of(file) == ArchiveKind.MAIL)
            .flatMap(file -> this.misnamed(file).map(suggested -> found(reading, entry, file, suggested)));
    }

    /*
     * The name the file should carry, present only when the file carries another.
     */
    private Optional<String> misnamed(Path file) {
        String name = file.getFileName().toString();
        return new ExtractedText(file, new RecognitionCache(this.repository())).read()
            .messages()
            .flatMap(messages -> messages.messages().stream().findFirst())
            .flatMap(
                message -> message.sent()
                    .map(SentMoment::stamp)
                    .filter(stamp -> !carries(name, stamp))
                    .map(stamp -> suggested(stamp, message.subject()))
            );
    }

    private static boolean carries(String name, String stamp) {
        return Stream.of(NAME.matcher(name)).filter(Matcher::matches).anyMatch(
            match -> stamp.equals(match.group("stamp"))
        );
    }

    private static Finding found(SourceReading reading, BibliographyEntry entry, Path file, String suggested) {
        return reading.found(
            entry, SourceReading.ARCHIVE, WordingCatalog.carried().formatted(
                SourceMessage.EMAIL_NAME, reading.document().language(), file.getFileName().toString(), suggested
            )
        );
    }

    /**
     * Suggests the name of a message sent at a time and under a subject.
     *
     * @param stamp   the time, as {@link SentMoment#stamp()} writes it
     * @param subject the decoded subject, when the message writes one
     * @return the time, the described subject when anything of it remains, and the suffix
     */
    static String suggested(String stamp, Optional<String> subject) {
        return subject.map(EmailArchiveName::described)
            .filter(described -> !described.isEmpty())
            .map(described -> stamp + HYPHEN + described)
            .orElse(stamp) + SUFFIX;
    }

    /*
     * The subject without its prefixes, in lowercase letters without diacritics and digits, its first
     * words joined by hyphens. The Polish barred l is no letter with a mark, so it is replaced on its
     * own.
     */
    private static String described(String subject) {
        String bare = PREFIXES.matcher(subject).replaceFirst("").toLowerCase(Locale.ROOT).replace('ł', 'l');
        String plain = MARKS.matcher(Normalizer.normalize(bare, Normalizer.Form.NFD)).replaceAll("");
        return SEPARATORS.splitAsStream(plain)
            .filter(word -> !word.isEmpty())
            .limit(WORDS)
            .collect(Collectors.joining(HYPHEN));
    }
}
