require 'pdf/reader'
require 'json'

class SourceRecordText < PDF::Reader::PageTextReceiver
  attr_reader :fonts

  def initialize
    @fonts = []
  end

  def internal_show_text(string)
    font = state.current_font
    first = @characters.length
    super
    @fonts << {
      text: @characters.drop(first).map(&:text).join,
      font: font.basefont.to_s,
      widths: font.unpack(string).map { |glyph| font.glyph_width_in_text_space(glyph) }.uniq
    }
  end
end

pages = PDF::Reader.new(File.join(__dir__, 'source-record.pdf')).pages.map do |page|
  receiver = SourceRecordText.new
  page.walk(receiver)
  {
    runs: receiver.runs.map { |run| {text: run.text, x: run.x, y: run.y, right: run.endx, size: run.font_size} },
    fonts: receiver.fonts
  }
end
result = {runs: pages.flat_map { |page| page[:runs] }, fonts: pages.flat_map { |page| page[:fonts] }}
File.write(File.join(__dir__, 'source-record-runs.json'), JSON.generate(result))
