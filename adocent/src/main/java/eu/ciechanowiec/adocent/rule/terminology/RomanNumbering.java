package eu.ciechanowiec.adocent.rule.terminology;

import eu.ciechanowiec.adocent.document.line.SourceFragment;
import eu.ciechanowiec.adocent.document.wording.AuthorWording;
import eu.ciechanowiec.adocent.facts.DocumentSource;
import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.parse.BodyParagraph;
import eu.ciechanowiec.adocent.facts.parse.ParsedDocument;
import eu.ciechanowiec.adocent.rule.wording.AcronymOccurrences;
import java.util.List;
import java.util.Set;
import java.util.regex.MatchResult;
import java.util.regex.Pattern;
import java.util.stream.Collectors;
import java.util.stream.Stream;

/**
 * Canonical Roman numerals used as numbering within one native prose owner.
 *
 * <p>A numeral's letters can also spell an acronym, so canonical form alone grants no exemption.
 * A numbering label or a complete series of numerals establishes the context. Paragraphs, cells
 * and headings are read separately, retaining their expanded source offsets even across includes.
 * Slash-joined and hyphenated tokens cannot supply a numeral component.
 *
 * @param parsed the document whose numbering is read
 */
record RomanNumbering(ParsedDocument parsed) {

    private static final Pattern CANONICAL = Pattern.compile(
        "M{0,3}(?:CM|CD|D?C{0,3})(?:XC|XL|L?X{0,3})(?:IX|IV|V?I{0,3})"
    );

    private static final String TOKEN = "(?<![\\p{L}\\p{N}_/-])\\p{Lu}[\\p{Lu}\\p{N}]*(?![\\p{L}\\p{N}_/-])";

    private static final Pattern TOKENS = Pattern.compile(TOKEN);

    private static final Pattern ENGLISH_LABEL = Pattern.compile(
        "(?iu)(?<![\\p{L}\\p{N}_-])(?:phases?|stages?|annex(?:es)?|chapters?|parts?|sections?|volumes?|points?)\\s+$"
    );

    private static final Pattern POLISH_LABEL = Pattern.compile(
        "(?iu)(?<![\\p{L}\\p{N}_-])(?:faz(?:a|y|ie|ę|ą|om|ami|ach)?"
            + "|etap(?:u|owi|em|ie|y|ów|om|ami|ach)?|załącznik(?:a|owi|iem|u|i|ów|om|ami|ach)?"
            + "|rozdział(?:u|owi|em|y|ów|om|ami|ach)?|rozdziale|sekcj(?:a|i|ę|ą|e|om|ami|ach)"
            + "|częś(?:ć|ci|cią|ciom|ciami|ciach)"
            + "|tom(?:u|owi|em|ie|y|ów|om|ami|ach)?|punkt(?:u|owi|em|y|ów|om|ami|ach)?|punkcie)\\s+$"
    );

    /**
     * Gives the expanded offsets that are numbering rather than acronym uses.
     *
     * @return the opening positions of contextually established numerals
     */
    Set<Integer> offsets() {
        DocumentSource wording = new AuthorWording(this.parsed()).masked();
        Stream<SourceFragment> paragraphs = this.parsed().facts().structure().references().paragraphs().stream()
            .map(paragraph -> fragment(wording, paragraph));
        Stream<SourceFragment> headings = this.parsed().facts().headings().stream().map(
            heading -> new SourceFragment(
                wording, heading.position(), 1, 1, wording.at(heading.position()).text().length()
            )
        );
        return Stream.concat(paragraphs, headings).flatMap(this::numbered).collect(Collectors.toUnmodifiableSet());
    }

    private Stream<Integer> numbered(SourceFragment fragment) {
        String text = fragment.raw();
        Pattern label = this.parsed().document().language() == Language.POLISH ? POLISH_LABEL : ENGLISH_LABEL;
        String conjunction = this.parsed().document().language() == Language.POLISH ? "i" : "and";
        Pattern series = Pattern.compile(
            TOKEN + "(?:(?:\\s*,\\s*(?:" + conjunction + "\\s+)?|\\s+" + conjunction + "\\s+)" + TOKEN + ")+"
        );
        Stream<Integer> labelled = TOKENS.matcher(text).results().filter(RomanNumbering::canonical)
            .map(MatchResult::start).filter(start -> label.matcher(text.substring(0, start)).find());
        Stream<Integer> listed = series.matcher(text).results().flatMap(RomanNumbering::series);
        int opening = new AcronymOccurrences(this.parsed()).offset(fragment.firstLine(), fragment.firstColumn());
        return Stream.concat(labelled, listed).map(offset -> opening + offset);
    }

    private static Stream<Integer> series(MatchResult series) {
        List<MatchResult> tokens = TOKENS.matcher(series.group()).results().toList();
        return tokens.stream().allMatch(RomanNumbering::canonical)
            ? tokens.stream().map(token -> series.start() + token.start()) : Stream.of();
    }

    private static boolean canonical(MatchResult token) {
        return CANONICAL.matcher(token.group()).matches();
    }

    private static SourceFragment fragment(DocumentSource source, BodyParagraph paragraph) {
        return new SourceFragment(
            source, paragraph.position(), paragraph.paragraph().span().startColumn(),
            paragraph.lineCount(), paragraph.lastColumn()
        );
    }
}
