package eu.ciechanowiec.adocent.rule.diagram.drawio;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashSet;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import org.w3c.dom.Element;

/**
 * Page-local structural predicates, applied before maps or renderers can erase source defects.
 *
 * @param page   the declared page ID, or its one-based index
 * @param model  the decoded graph model
 * @param budget shared asset limits
 */
record DrawioGraph(String page, Element model, DrawioBudget budget) {

    private static final int CELLS = 10_000;

    private static final List<String> REFERENCES = List.of("source", "target", "parent");

    DrawioAssessment assessed() {
        List<Element> roots = DrawioXml.children(this.model(), "root");
        if (roots.size() != 1) {
            throw new DrawioMalformedException("expected one graph root");
        }
        List<Element> records = DrawioXml.children(roots.getFirst());
        DrawioBudget.atMost(records.size(), CELLS, "cells per page");
        List<DrawioCell> cells = records.stream().map(DrawioCell::from).flatMap(Optional::stream).toList();
        return cells.size() == records.size() ? this.indexed(cells) : new DrawioAssessment(false, List.of());
    }

    private DrawioAssessment indexed(List<DrawioCell> cells) {
        List<DrawioIssue> duplicates = this.duplicates(cells);
        if (!duplicates.isEmpty()) {
            return new DrawioAssessment(true, duplicates);
        }
        Map<String, DrawioCell> indexed = new LinkedHashMap<>();
        cells.forEach(cell -> indexed.put(cell.id(), cell));
        List<DrawioIssue> references = this.references(indexed);
        return new DrawioAssessment(true, references.isEmpty() ? this.contained(indexed) : references);
    }

    private List<DrawioIssue> contained(Map<String, DrawioCell> cells) {
        List<DrawioIssue> cycles = this.cycles(cells);
        return cycles.isEmpty()
            ? cells.values().stream().flatMap(
                cell -> new DrawioGeometry(this.page(), this.budget()).issues(cell).stream()
            ).toList()
            : cycles;
    }

    private List<DrawioIssue> duplicates(List<DrawioCell> cells) {
        Set<String> seen = new HashSet<>();
        return cells.stream().map(DrawioCell::id).filter(id -> !seen.add(id)).distinct()
            .map(
                id -> this.issue(
                    "DrawioDuplicateId", "cell " + id + " repeats an identifier; give each cell a unique ID"
                )
            ).toList();
    }

    private List<DrawioIssue> references(Map<String, DrawioCell> cells) {
        return cells.values().stream().flatMap(
            cell -> REFERENCES.stream()
                .filter(cell.element()::hasAttribute)
                .filter(field -> !cells.containsKey(cell.element().getAttribute(field)))
                .map(
                    field -> this.issue(
                        "DrawioReference", "cell %s names missing %s %s; restore that cell or correct the reference"
                            .formatted(cell.id(), field, cell.element().getAttribute(field))
                    )
                )
        ).toList();
    }

    private List<DrawioIssue> cycles(Map<String, DrawioCell> cells) {
        Set<String> finished = new HashSet<>();
        Collection<DrawioIssue> issues = new ArrayList<>();
        for (DrawioCell cell : cells.values()) {
            this.cycle(cell, cells, finished).ifPresent(issues::add);
        }
        return List.copyOf(issues);
    }

    private Optional<DrawioIssue> cycle(DrawioCell start, Map<String, DrawioCell> cells, Set<String> finished) {
        Set<String> path = new LinkedHashSet<>();
        List<String> cursor = new ArrayList<>(List.of(start.id()));
        while (!cursor.isEmpty() && !finished.contains(cursor.getFirst())) {
            this.budget().tick();
            String current = cursor.removeFirst();
            if (!path.add(current)) {
                finished.addAll(path);
                return Optional.of(
                    this.issue(
                        "DrawioHierarchy", "cell " + current
                            + " belongs to a parent cycle; remove the cyclic parent reference"
                    )
                );
            }
            Optional.ofNullable(cells.get(current)).orElseThrow().parent().ifPresent(cursor::add);
        }
        finished.addAll(path);
        return Optional.empty();
    }

    private DrawioIssue issue(String rule, String detail) {
        this.budget().finding();
        return new DrawioIssue(rule, this.page(), detail);
    }
}
