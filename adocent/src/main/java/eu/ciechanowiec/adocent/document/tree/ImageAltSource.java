package eu.ciechanowiec.adocent.document.tree;

import java.util.Collection;
import java.util.List;
import java.util.Optional;
import java.util.regex.MatchResult;
import java.util.regex.Matcher;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Authored-alt presence in a supported original image attribute list, without resolving its values.
 *
 * @param source the original macro line
 */
record ImageAltSource(String source) {

    private static final String QUOTED = "(?:\"(?:\\\\.|[^\"\\\\])*+\"|'(?:\\\\.|[^'\\\\])*+')";

    private static final Pattern MACRO = Pattern.compile("image::[^\\[\\]\\s]+\\[(.*)]\\s*");

    private static final Pattern FIELD = Pattern.compile("(?:" + QUOTED + "|\\\\.|[^,\"'\\\\])++");

    private static final Pattern ALT = Pattern.compile("alt\\s*=.*");

    private static final Pattern NAMED = Pattern.compile("[A-Za-z0-9_-]+\\s*=.*");

    private static final Pattern POSITIONAL = Pattern.compile(QUOTED + "|[\\p{L}\\p{N}][\\p{L}\\p{N} /_.:()-]*");

    Optional<Boolean> authored() {
        Matcher macro = MACRO.matcher(this.source().strip());
        return macro.matches() ? attributes(macro.group(1)) : Optional.empty();
    }

    private static Optional<Boolean> attributes(String body) {
        List<MatchResult> fields = FIELD.matcher(body).results().toList();
        if (!complete(body, fields)) {
            return Optional.empty();
        }
        boolean named = fields.stream().anyMatch(field -> ALT.matcher(field.group().strip()).matches());
        boolean positional = !fields.isEmpty() && fields.getFirst().start() == 0
            && POSITIONAL.matcher(fields.getFirst().group().strip()).matches();
        return named || positional ? Optional.of(true) : absent(fields);
    }

    private static Optional<Boolean> absent(Collection<MatchResult> fields) {
        boolean literal = fields.stream().map(field -> field.group().strip())
            .allMatch(ImageAltSource::literalField);
        return literal ? Optional.of(false) : Optional.empty();
    }

    private static boolean literalField(String field) {
        boolean named = NAMED.matcher(field).matches() && !field.contains("{");
        return field.isEmpty() || named;
    }

    private static boolean complete(String body, List<MatchResult> fields) {
        return IntStream.rangeClosed(0, fields.size()).allMatch(
            index -> body.substring(
                index == 0 ? 0 : fields.get(index - 1).end(),
                index == fields.size() ? body.length() : fields.get(index).start()
            ).matches("[\\s,]*")
        );
    }
}
