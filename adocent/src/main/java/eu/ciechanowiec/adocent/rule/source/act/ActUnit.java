package eu.ciechanowiec.adocent.rule.source.act;

import java.util.List;
import java.util.stream.Collectors;

/**
 * A contiguous provision and its path from the act's outer unit to its innermost heading.
 *
 * @param path    the unit labels, outermost first
 * @param start   the first source character, including the heading
 * @param end     the first character outside this provision
 * @param content the first character after the heading
 */
record ActUnit(List<ActLabel> path, int start, int end, int content) {

    ActUnit {
        path = List.copyOf(path);
    }

    int order() {
        return this.path().isEmpty() ? 0 : this.path().getLast().unit().order();
    }

    String described() {
        return this.path().stream().map(ActLabel::described).collect(Collectors.joining(" "));
    }

    boolean inside(ActUnit parent) {
        return this.start() >= parent.start() && this.end() <= parent.end() && this.order() > parent.order();
    }
}
