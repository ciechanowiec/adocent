# A tree transformation can remove sections after their numbers were assigned. The Java tree API
# exposes no reindex operation, so the native processor restores consecutive numbers before rendering.
class AdocentSectionIndexes < Asciidoctor::Extensions::TreeProcessor
  def process(document)
    document.reindex_sections
    document
  end
end

# Expand at native inline conversion, after substitutions have identified an
# actual note. The prose reader deliberately protects spans that the renderer
# still treats as markup, so its citation inventory is not a complete note list.
module AdocentRepeatedFootnotes
  def convert
    return super unless context == :footnote
    root = document
    root = root.parent_document while root.nested?
    return super unless (root.attr 'adocent-expand-footnotes') == 'true'
    note = adocent_note root
    return super unless note
    unless type == :xref
      root.register :footnotes, note unless root.footnotes.any? { |known| known.index == note.index }
      return super
    end
    number = root.counter 'footnote-number'
    root.register :footnotes, Asciidoctor::Document::Footnote.new(number, nil, note.text)
    Asciidoctor::Inline.new(parent, :footnote, note.text, attributes: { 'index' => number }).convert
  end

  def adocent_note root
    document.footnotes.find { |candidate| candidate.index == (attr 'index') } ||
      (root.footnotes.find { |candidate| candidate.id == target } if type == :xref && target)
  end
end

Asciidoctor::Inline.prepend AdocentRepeatedFootnotes
