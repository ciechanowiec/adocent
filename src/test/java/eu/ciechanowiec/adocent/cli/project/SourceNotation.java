package eu.ciechanowiec.adocent.cli.project;

import eu.ciechanowiec.adocent.facts.Language;
import eu.ciechanowiec.adocent.facts.message.FindingWording;
import eu.ciechanowiec.adocent.facts.term.CommonField;
import eu.ciechanowiec.adocent.facts.term.LocatorWord;
import eu.ciechanowiec.adocent.facts.term.MarkerWording;
import eu.ciechanowiec.adocent.wording.LocatorForm;
import eu.ciechanowiec.adocent.wording.LocatorToken;
import eu.ciechanowiec.adocent.wording.WordingCatalog;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.Stream;

/**
 * Localized metadata for command fixtures that exercise other rules under the complete default policy.
 *
 * @param language the fixture's document language
 */
public record SourceNotation(String language) {

    private static final Pattern FIELD = Pattern.compile("(?m)^([^:\\n]{1,64})::([^\\n]*)$");

    public String fields(String source) {
        return FIELD.matcher(source).replaceAll(
            match -> Matcher.quoteReplacement(
                this.field(match.group(1)) + "::" + this.value(match.group(1), match.group(2))
            )
        );
    }

    public String field(String written) {
        WordingCatalog catalog = WordingCatalog.carried();
        return catalog.field(written).map(term -> catalog.text(term, this.selected())).orElse(written);
    }

    public String line() {
        return WordingCatalog.carried().text(LocatorWord.LINE, this.selected());
    }

    public String citation(String written) {
        return written.replace(">>, line ", ">>, " + this.line() + " ")
            .replace(">>, wiersz ", ">>, " + this.line() + " ");
    }

    public String said(FindingWording message, Object... arguments) {
        return WordingCatalog.carried().formatted(message, this.selected(), arguments);
    }

    public String section(String at) {
        return WordingCatalog.carried().text(LocatorWord.SECTION, this.selected()) + " " + at;
    }

    public String finalStatus() {
        return WordingCatalog.carried().text(MarkerWording.STATUS_FINAL, this.selected());
    }

    public String locator(String written) {
        StringBuilder result = new StringBuilder(written);
        LocatorForm.read(written).stream().sorted(Comparator.comparingInt(LocatorToken::offset).reversed()).forEach(
            located -> result.replace(
                located.offset(), located.offset() + located.term().written().length(),
                WordingCatalog.carried().text(located.term().term(), this.selected())
            )
        );
        return result.toString();
    }

    public String item(String item, String locator) {
        return item.replace("line 1", this.locator(locator));
    }

    private String value(String key, String written) {
        WordingCatalog catalog = WordingCatalog.carried();
        String stripped = written.strip();
        Optional<String> unknown = catalog.find(List.of(MarkerWording.UNKNOWN), stripped)
            .map(term -> catalog.text(term, this.selected()));
        Optional<String> typed = catalog.field(key).filter(CommonField.TYPE::equals)
            .flatMap(_ -> catalog.type(stripped)).map(term -> catalog.text(term, this.selected()));
        Optional<String> status = catalog.field(key).filter(CommonField.STATUS::equals).flatMap(
            _ -> Stream.of(MarkerWording.STATUS_DRAFT, MarkerWording.STATUS_FINAL).flatMap(
                term -> catalog.prefix(term, stripped).map(
                    prefix -> catalog.text(term, this.selected())
                        + stripped.substring(prefix.length())
                ).stream()
            ).findFirst()
        );
        Optional<String> translated = unknown.or(() -> typed).or(() -> status);
        return translated.map(value -> written.replace(stripped, value)).orElse(written);
    }

    private Language selected() {
        return "pl".equals(this.language()) ? Language.POLISH : Language.ENGLISH;
    }
}
