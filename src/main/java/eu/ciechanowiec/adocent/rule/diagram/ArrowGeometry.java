package eu.ciechanowiec.adocent.rule.diagram;

import eu.ciechanowiec.adocent.document.drawing.DrawingArrow;
import eu.ciechanowiec.adocent.document.drawing.DrawingBox;
import eu.ciechanowiec.adocent.document.drawing.DrawingPoint;
import java.util.List;
import java.util.stream.Stream;

/**
 * Supported straight paths and their explicitly established box or participant endpoints.
 *
 * @param block     the original drawing
 * @param boxes     the matching rectangular outlines
 * @param lifelines columns associated with participant names
 * @param arrows    the uninterrupted arrow runs
 */
record ArrowGeometry(
    DiagramBlock block, List<DrawingBox> boxes, List<Integer> lifelines, List<DrawingArrow> arrows
) {

    ArrowGeometry {
        boxes = List.copyOf(boxes);
        lifelines = List.copyOf(lifelines);
        arrows = List.copyOf(arrows);
    }

    static ArrowGeometry of(DiagramBlock block) {
        List<String> rows = block.lines().stream().map(line -> line.written().text()).toList();
        List<Integer> lifelines = new SequenceLifelines(block).columns();
        List<String> shafts = lifelines.isEmpty() ? rows : Stream.concat(Stream.of(""), rows.stream().skip(1)).toList();
        return new ArrowGeometry(block, DrawingBox.of(rows), lifelines, DrawingArrow.in(shafts));
    }

    boolean unnamed(DrawingPoint point) {
        List<String> rows = this.block().lines().stream().map(line -> line.written().text()).toList();
        boolean participant = point.row() > 0 && this.lifelines().contains(point.column())
            && this.block().at(point.row(), point.column()) == '|';
        return !participant && this.boxes().stream().noneMatch(box -> point.inside(box) && box.labelled(rows));
    }

    boolean branched(DrawingArrow arrow) {
        return this.junction(arrow.before()) || this.junction(arrow.after());
    }

    DrawingPoint head(DrawingArrow arrow) {
        DrawingPoint first = arrow.start();
        return this.block().is(first.row(), first.column(), "<^v>") ? first : arrow.end();
    }

    boolean doubled(DrawingArrow arrow) {
        DrawingPoint first = arrow.start();
        DrawingPoint last = arrow.end();
        return !first.equals(last) && this.block().is(first.row(), first.column(), "<^")
            && this.block().is(last.row(), last.column(), ">v");
    }

    private boolean junction(DrawingPoint point) {
        return this.block().at(point.row(), point.column()) == '+'
            && this.boxes().stream().noneMatch(point::inside);
    }
}
