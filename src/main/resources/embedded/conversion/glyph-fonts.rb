# Before a run of text is set, the PDF converter asks of every character which font carries its
# glyph: the font of the run, or else the first fallback font that has it. Each question switches the
# document to a font, looks that font up by the path of its file, and asks it for the glyph, so a
# long document spends a large part of its conversion asking about the same few hundred characters
# in the same few fonts again.
#
# The answer depends on nothing but the character, the font and style of the run, the fallback fonts,
# and whether the document is a dry run used to measure content, and none of those change while a
# document is converted. The converter here remembers each answer for the document it converts and
# asks the converter's own question only about a character it has not asked about in that
# combination before. A dry run is remembered apart from the real one, because only the real one
# reports a character no font carries, and it reports such a character the first time it asks, as it
# did before.
#
# The reading of a run follows the one the converter would make, step for step, from the font and
# style it resolves to the pieces it cuts the run into wherever the font changes. What it leaves out
# is the work that repeats an answer already known: it switches fonts only to ask about a character
# it has not met, and it grows each piece in place rather than copying it for every character added.
module AdocentGlyphFonts
  ZERO_WIDTH_SPACE = Prawn::Text::ZWSP

  def analyze_glyphs_for_fallback_font_support fragment_hash
    return [fragment_hash] if fragment_hash[:image_obj]
    doc = @document
    fragment_font = fragment_hash[:font] || (original_font = doc.font.family)
    fragment_font_opts = adocent_font_opts fragment_hash
    answers = adocent_glyph_answers fragment_font, fragment_font_opts
    text = fragment_hash[:text]
    unless text.each_char.all? {|char| answers.key? char }
      doc.save_font do
        text.each_char do |char|
          next if answers.key? char
          answers[char] = find_font_for_this_glyph char, fragment_font, fragment_font_opts, (@fallback_fonts.drop 0)
        end
      end
    end
    adocent_fragments fragment_hash, text, answers, original_font
  end

  # The style the converter resolves for a run, from the styles of the document and of the run.
  def adocent_font_opts fragment_hash
    effective_font_styles = @document.font_styles
    fragment_font_opts = {}
    if (fragment_font_styles = fragment_hash[:styles])
      effective_font_styles.merge fragment_font_styles
      if effective_font_styles.include? :bold
        fragment_font_opts[:style] = (effective_font_styles.include? :italic) ? :bold_italic : :bold
      elsif effective_font_styles.include? :italic
        fragment_font_opts[:style] = :italic
      end
    elsif !effective_font_styles.empty?
      fragment_font_opts[:style] = @document.resolve_font_style effective_font_styles
    end
    fragment_font_opts
  end

  def adocent_glyph_answers fragment_font, fragment_font_opts
    doc = @document
    remembered = (doc.instance_variable_get :@adocent_glyph_fonts) ||
                 (doc.instance_variable_set :@adocent_glyph_fonts, {})
    remembered[[doc.scratch?, fragment_font, fragment_font_opts[:style], @fallback_fonts]] ||= {}
  end

  # A run with no font of its own names the document's font in none of its pieces.
  #
  # A zero-width space stays in the piece it follows. It is a place where a line may break rather
  # than a glyph: the line wrap measures it as nothing, and the text is drawn with it taken out. The
  # converter breaks a bare address after its slashes this way, and the monospaced face carries no
  # glyph for the mark, so asking which font carries one would cut the span at every break into a
  # fallback piece of no width, and a code span is framed piece by piece: the address would be drawn
  # as a row of boxes, each pair parted by the frame of an empty one. Here the converter's reading is
  # departed from on purpose.
  def adocent_fragments fragment_hash, text, answers, original_font
    fragments = []
    fragment = current_font = nil
    text.each_char do |char|
      if fragment && char == ZERO_WIDTH_SPACE
        fragment[:text] << char
        next
      end
      font = answers[char]
      font = nil if original_font && font == original_font
      if fragment && font == current_font
        fragment[:text] << char
      else
        current_font = font
        fragment = fragment_hash.dup
        fragment[:text] = char
        fragment[:font] = font unless font.nil?
        fragments << fragment
      end
    end
    fragments
  end
end

Prawn::Text::Formatted::Box.prepend AdocentGlyphFonts
