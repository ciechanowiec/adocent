package eu.ciechanowiec.adocent.document.expansion;

import java.util.ArrayDeque;
import java.util.ArrayList;
import java.util.Collection;
import java.util.Deque;
import java.util.Iterator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.SequencedSet;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * One walk through an included file, taking the lines of the tags a directive names.
 *
 * <p>The walk follows the one Asciidoctor 2.0.26 takes when it reads a tag selection, because the
 * document a reader meets is what Asciidoctor renders. A marker is recognized by the expression
 * Asciidoctor recognizes it by, a marker line is never content, and a line is taken while a named
 * tag stays open. Only the named tags are opened: the marker of any other tag is passed over, and an
 * end marker closes the open tag it names or, when it names no open tag, raises the complaint
 * Asciidoctor raises. A named tag the file never opens, and one it leaves open, is complained about
 * as well, which is what keeps a directive naming a tag the file does not declare from contributing
 * an empty snippet in silence.
 */
final class TagWalk {

    /*
     * The tag directive of Asciidoctor, as the regular expression engine of the packaged JRuby reads
     * it. The keyword opens the line or follows a character that is not a word character, and that
     * engine counts an alphabetic character, a mark, any number and a connector as a word character,
     * so a letter number, a superscript digit or a circled letter before the keyword leaves the line
     * an ordinary line. The name holds no ASCII whitespace and is taken as short as the brackets after
     * it allow. The brackets close the marker only at the very end of the line or before a space or a
     * carriage return, so a tab, a line or paragraph separator or any other character after them
     * leaves the line an ordinary line.
     */
    private static final Pattern MARKER = Pattern.compile(
        "(?<![\\p{IsAlphabetic}\\p{M}\\p{N}\\p{Pc}])(?:tag|(e)nd)::([^ \\t\\r\\n\\f\\x0B]+?)\\[](?=\\z|[ \\r])"
    );

    private final SequencedSet<String> wanted;

    private final Deque<OpenTag> open;

    private final Collection<String> opened;

    private final List<Integer> taken;

    private final List<String> complaints;

    /**
     * Starts a walk taking the lines of the named tags.
     *
     * @param wanted the tags the directive names, in the order it names them
     */
    TagWalk(Collection<String> wanted) {
        this.wanted = new LinkedHashSet<>(wanted);
        this.open = new ArrayDeque<>();
        this.opened = new LinkedHashSet<>();
        this.taken = new ArrayList<>();
        this.complaints = new ArrayList<>();
    }

    /**
     * Walks through every line of the file and says what the walk took and complained about.
     *
     * @param texts every line of the included file, in the order it was written
     * @return the taken lines and the complaints, complaints about unclosed tags before the complaint
     *         about tags the file never opens
     */
    TagReading read(List<String> texts) {
        for (int index = 0; index < texts.size(); index += 1) {
            this.line(index + 1, texts.get(index));
        }
        Iterator<OpenTag> oldestFirst = this.open.descendingIterator();
        oldestFirst.forEachRemaining(
            tag -> this.complaints.add(
                "leaves the tag '%s' opened at line %d unclosed".formatted(tag.name(), tag.line())
            )
        );
        List<String> missing = this.wanted.stream().filter(name -> !this.opened.contains(name)).toList();
        this.missed(missing).ifPresent(this.complaints::add);
        return new TagReading(this.taken, this.complaints);
    }

    private void line(int number, String text) {
        Matcher marker = MARKER.matcher(text);
        if (marker.find()) {
            this.marked(Optional.ofNullable(marker.group(1)).isEmpty(), marker.group(2), number);
        } else if (!this.open.isEmpty()) {
            this.taken.add(number);
        }
    }

    private void marked(boolean opening, String name, int number) {
        if (opening) {
            this.opening(name, number);
        } else {
            this.closing(name, number);
        }
    }

    private void opening(String name, int number) {
        if (this.wanted.contains(name)) {
            this.opened.add(name);
            this.open.push(new OpenTag(name, number));
        }
    }

    /*
     * An end marker naming the tag open innermost closes it. One naming a tag that is not wanted
     * closes nothing and raises nothing. One naming a wanted tag open further out closes that tag and
     * complains that the innermost one was expected, and one naming a wanted tag that is not open at
     * all complains that it closes nothing.
     */
    private void closing(String name, int number) {
        Optional<String> innermost = Optional.ofNullable(this.open.peek()).map(OpenTag::name);
        if (innermost.filter(name::equals).isPresent()) {
            this.open.pop();
        } else if (this.wanted.contains(name)) {
            this.complaints.add(this.unmatched(name, number));
        }
    }

    /*
     * Asciidoctor removes only the innermost open tag of the name, so a name opened twice keeps its
     * outer opening. The walk keeps the innermost first, which makes it the first open tag found, and
     * the tag open innermost is read before anything is removed.
     */
    private String unmatched(String name, int number) {
        String innermost = Optional.ofNullable(this.open.peek()).map(OpenTag::name).orElse("");
        Optional<OpenTag> named = this.open.stream().filter(tag -> tag.name().equals(name)).findFirst();
        named.ifPresent(this.open::removeFirstOccurrence);
        return named.isPresent()
            ? "closes the tag '%s' at line %d while the tag '%s' is open inside it".formatted(name, number, innermost)
            : "closes the tag '%s' at line %d, which no open tag of that name matches".formatted(name, number);
    }

    private Optional<String> missed(List<String> missing) {
        String noun = missing.size() == 1 ? "tag" : "tags";
        return Optional.of(missing)
            .filter(names -> !names.isEmpty())
            .map(names -> "declares no %s '%s'".formatted(noun, String.join(", ", names)));
    }

    /*
     * A wanted tag the walk has opened and not yet closed, with the line its marker stands on.
     */
    private record OpenTag(String name, int line) {
    }
}
