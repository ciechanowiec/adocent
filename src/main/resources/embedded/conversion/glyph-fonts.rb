# Before a run of text is set, the PDF converter asks of every character which font carries its
# glyph: the font of the run, or else the first fallback font that has it. Each question switches the
# document to a font, looks that font up by the path of its file, and asks it for the glyph, so a
# long document spends a large part of its conversion asking about the same few hundred characters
# in the same few fonts again.
#
# The answer depends on nothing but the character, the font and style of the run, the fallback fonts
# still to try, and the font the run started from, and none of those change while a document is
# converted. The converter here remembers each answer for the document it converts and asks only
# about a character it has not asked about in that combination before. A dry run used to measure
# content is remembered apart from the real one, because only the real one reports a character no
# font carries, and it reports such a character the first time it asks, as it did before.
#
# Every character of one run is asked about in the same combination, so the answers of that
# combination are picked out once, at the first character of the run, and only looked up after it.
# A question the converter asks itself while answering one, about the next fallback font, is passed
# straight to it.
module AdocentGlyphFonts
  def analyze_glyphs_for_fallback_font_support fragment_hash
    outer = @adocent_run_answers
    @adocent_run_answers = false
    super
  ensure
    @adocent_run_answers = outer
  end

  def find_font_for_this_glyph char, current_font, current_font_opts = {}, fallback_fonts_to_check = [],
                               original_font = current_font
    return super if @adocent_answering
    answers = @adocent_run_answers ||
              adocent_glyph_answers(current_font, current_font_opts, fallback_fonts_to_check, original_font)
    @adocent_run_answers = answers if @adocent_run_answers == false
    answers.fetch char do
      @adocent_answering = true
      begin
        answers[char] = super
      ensure
        @adocent_answering = false
      end
    end
  end

  def adocent_glyph_answers current_font, current_font_opts, fallback_fonts_to_check, original_font
    doc = @document
    remembered = (doc.instance_variable_get :@adocent_glyph_fonts) ||
                 (doc.instance_variable_set :@adocent_glyph_fonts, {})
    # The converter shifts the fonts still to try off the list it is given, so the key holds a copy.
    asked = [doc.scratch?, current_font, current_font_opts.dup, fallback_fonts_to_check.dup, original_font]
    remembered[asked] ||= {}
  end
end

Prawn::Text::Formatted::Box.prepend AdocentGlyphFonts
