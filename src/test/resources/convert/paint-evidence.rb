require 'pdf/reader'
require 'json'

# Read painted paths and glyphs from the PDF, independently of its converter.
class PaintEvidence < PDF::Reader::PageTextReceiver
  attr_reader :strokes, :text

  def initialize
    @strokes, @text, @points, @graphics = [], [], [], []
    @color, @width, @spacing = [], 1, 0
  end

  def save_graphics_state
    super
    @graphics << [@color, @width, @spacing]
  end

  def restore_graphics_state
    super
    @color, @width, @spacing = @graphics.pop
  end

  # Justified text is set by widening the space between words, so the word spacing in force when a
  # run is shown tells a justified line from a ragged one.
  def set_word_spacing spacing
    super
    @spacing = spacing
  end

  def set_line_width width
    @width = width
  end

  def set_rgb_color_for_stroking *color
    @color = color
  end
  alias set_color_for_stroking set_rgb_color_for_stroking
  alias set_color_for_stroking_and_special set_rgb_color_for_stroking

  def begin_new_subpath x, y
    @points << [x, y]
  end
  alias append_line begin_new_subpath

  def append_curved_segment *coordinates
    @points.concat coordinates.each_slice(2).to_a
  end

  def append_rectangle x, y, width, height
    @points.concat [[x, y], [x + width, y + height]]
  end

  def end_path
    @points = []
  end
  alias fill_path_with_nonzero end_path
  alias fill_path_with_even_odd end_path

  def stroke_path
    unless @points.empty?
      @strokes << { left: @points.map(&:first).min, right: @points.map(&:first).max,
                    bottom: @points.map(&:last).min, top: @points.map(&:last).max,
                    width: @width, color: @color.map { |value| (value * 255).round } }
    end
    end_path
  end
  alias close_and_stroke_path stroke_path
  alias fill_stroke stroke_path
  alias close_fill_stroke stroke_path

  def internal_show_text string
    start = @characters.length
    super
    glyphs = @characters.drop start
    unless glyphs.empty?
      @text << { text: glyphs.map(&:text).join, left: glyphs.map(&:x).min,
                 right: glyphs.map { |glyph| glyph.x + glyph.width }.max,
                 baseline: glyphs.map(&:y).min, spacing: @spacing }
    end
  end
end

# Every PDF beside this script is read, and what each paints is written beside it under the name of
# the PDF with -evidence.json in place of .pdf, so one reader serves every fixture that renders one.
Dir.glob(File.join(__dir__, '*.pdf')).each do |path|
  reader = PDF::Reader.new path
  pages = reader.pages.map do |page|
    receiver = PaintEvidence.new
    page.walk receiver
    { text: receiver.text, strokes: receiver.strokes,
      links: (page.attributes[:Annots] || []).map { |reference| reader.objects.deref reference } }
  end
  File.write path.sub(/\.pdf\z/, '-evidence.json'), JSON.generate(pages)
end
