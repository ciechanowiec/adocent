package eu.ciechanowiec.adocent.rule.structure;

import eu.ciechanowiec.adocent.api.Document;
import eu.ciechanowiec.adocent.api.Finding;
import eu.ciechanowiec.adocent.api.HeaderCell;
import eu.ciechanowiec.adocent.api.RuleId;
import eu.ciechanowiec.adocent.api.TableGrid;
import eu.ciechanowiec.adocent.document.CharacterReferences;
import eu.ciechanowiec.adocent.rule.BuiltInCheck;
import java.util.List;
import java.util.Optional;
import java.util.regex.Pattern;
import java.util.stream.IntStream;

/**
 * Requires a nonblank native column header over every physical table column.
 */
record TableHeaders() implements BuiltInCheck {

    private static final Pattern SVG_DRAWING = Pattern.compile(
        "(?s)<svg\\b[^>]*>(?:(?!</svg>).)*<(?:rect|circle|ellipse|path|line|polyline|polygon|image|use)\\b"
    );

    @Override
    public RuleId id() {
        return StructureReading.rule("TableHeaders");
    }

    @Override
    public List<Finding> findings(Document document) {
        return document.markup().structure().stream().flatMap(structure -> structure.tables().stream())
            .flatMap(table -> missing(table).stream()).toList();
    }

    private static Optional<Finding> missing(TableGrid table) {
        List<Integer> columns = IntStream.rangeClosed(1, table.columns())
            .filter(column -> table.headers().stream().noneMatch(header -> covers(header, column))).boxed().toList();
        return columns.isEmpty() ? Optional.empty() : Optional.of(
            new Finding(
                table.span(),
                "Table columns require nonblank headers; uncovered columns: " + columns, Optional.empty()
            )
        );
    }

    private static boolean covers(HeaderCell header, int column) {
        String text = new CharacterReferences(header.text().replaceAll("<[^>]*>", "")).resolved();
        boolean label = text.codePoints().anyMatch(
            point -> !Character.isWhitespace(point) && !Character.isSpaceChar(point)
        );
        boolean graphic = header.text().matches("(?s).*(?:<img[ >]|<i class=\"fa fa-[a-z0-9-]+(?: [^\"]*)?\").*");
        boolean content = label || graphic || SVG_DRAWING.matcher(header.text()).find();
        return header.column() <= column && column < header.column() + header.width() && content;
    }
}
