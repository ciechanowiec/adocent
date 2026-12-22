# The PDF converter draws a text that is longer than its page by handing the whole of it to the box of
# the page, taking back what the box had no room for and handing that to the box of the next page. A
# box prepares everything it is handed before it sets the first line: it asks which font carries each
# character, encodes the text and cuts it into lines. A listing running over many pages is therefore
# prepared again from every page to its end, and a document holding long listings spent a third of its
# conversion there.
#
# The box here is handed only as many lines as its page can hold, and the lines held back join what it
# had no room for. Every line of the source takes at least one line of the page, and a line is at least
# as high as half the size its text is set at, which even a superscript exceeds. The lines handed over
# are counted by that height until they are higher than the room left on the page, so the box always
# stops for want of room, as it would have stopped with the whole text, and draws the same lines.
#
# Only a text cut off at the end of its box is held back. A text shrunk to fit its box, or aligned
# within it, is measured whole, so it is handed over whole.
module AdocentPagedText
  LEAST_HEIGHT = 0.5

  def fill_formatted_text_box text, options
    return super unless adocent_cut_off? options
    merge_text_box_positioning_options options
    ahead, behind = adocent_paged text, options[:height], (options[:size] || font_size)
    remaining = super ahead, options
    Array === remaining ? remaining + behind : remaining
  end

  private

  def adocent_cut_off? options
    [nil, :truncate].include?(options[:overflow]) && [nil, :top].include?(options[:valign])
  end

  # Splits a text after the line that fills the given height, however low its lines may be.
  def adocent_paged text, height, size
    text.each_with_index do |fragment, index|
      string = fragment[:text] || ''
      line = adocent_least_height fragment[:size] || size
      position = 0
      while height >= 0 && (ended = string.index ?\n, position)
        height -= line
        position = ended + 1
      end
      next unless height < 0
      behind = text.drop index + 1
      behind.unshift fragment.merge text: (string.slice position..) if position < string.length
      return [(text.take index) << (fragment.merge text: (string.slice 0, position)), behind]
    end
    [text, []]
  end

  # A size stated relative to another one is not worked out here. Its lines count as having no height,
  # so none is held back because of them.
  def adocent_least_height size
    Numeric === size ? size * LEAST_HEIGHT : 0
  end
end

Asciidoctor::PDF::Converter.prepend AdocentPagedText
