# The number is drawn beside the first text fragment, after Prawn has chosen
# its page and baseline. It takes no part in the justified line's word spacing.
module AdocentFootnoteNumber
  module_function

  def render_behind fragment
    fragment.document.adocent_note_number fragment.format_state[:adocent_note_number], fragment
    fragment.conceal true
  end
end

module AdocentFootnoteTypography
  def adocent_note_column notes
    @adocent_number_gap = rendered_width_of_string ' '
    @adocent_note_indent = notes.map { |note| rendered_width_of_string "[#{note.index}]" }.max.to_f +
      @adocent_number_gap
  end

  def adocent_note_fragments index, text, definition = true
    dummy = Asciidoctor::PDF::Converter::DummyText
    anchor = definition ? %(<a id="_footnotedef_#{index}">#{dummy}</a>) : dummy
    marker = (parse_text anchor, inline_format: true).first
    marker[:callback] = [*marker[:callback], AdocentFootnoteNumber]
    marker[:adocent_note_number] = index
    ([marker] + (parse_text text, inline_format: [{ normalize: true }])).map do |fragment|
      { color: @font_color }.merge fragment
    end
  end

  def adocent_note_number index, fragment
    return if scratch?
    label = parse_text %([<a anchor="_footnoteref_#{index}">#{index}</a>]), inline_format: true
    settings = { document: self, at: [fragment.left - @adocent_note_indent, fragment.top],
                 width: @adocent_note_indent - @adocent_number_gap, height: font_size * 2,
                 size: font_size, align: :right, fallback_fonts: @fallback_fonts }
    Prawn::Text::Formatted::Box.new(label, settings).render
  end

  # End notes retain the converter's flowing paragraphs, caption, spacing and
  # page-break handling. Only their text column and alignment are different.
  def ink_footnotes node
    doc = node.document
    notes = doc.footnotes - @rendered_footnotes
    return if notes.empty?
    theme_margin :block, :bottom
    theme_margin :footnotes, :top unless (bottom = @theme.footnotes_margin_top == 'auto')
    with_dry_run do |extent|
      if bottom && (height = extent&.single_page_height) && (delta = cursor - height - 0.0001) > 0
        move_down delta
      end
      theme_font :footnotes do
        adocent_note_column doc.footnotes
        (title = doc.attr 'footnotes-title') && (ink_caption title, category: :footnotes)
        notes.each { |note| adocent_end_note note }
        @rendered_footnotes += notes if extent
      end
    end
    nil
  end

  def adocent_end_note note
    text = (defined? @hyphenator) ? (hyphenate_text note.text, @hyphenator) : note.text
    fragments = adocent_note_fragments note.index, text
    indent @adocent_note_indent do
      typeset_formatted_text fragments, (calc_line_metrics @base_line_height), align: :justify
    end
    margin_bottom @theme.footnotes_item_spacing
  end
end

Asciidoctor::PDF::Converter.prepend AdocentFootnoteTypography
