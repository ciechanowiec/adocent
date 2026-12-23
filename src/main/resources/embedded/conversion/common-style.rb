require 'asciidoctor/extensions'
require 'asciidoctor-pdf'

Asciidoctor::Extensions.register do
  treeprocessor do
    process do |document|
      styles = ['upperalpha', 'upperroman', 'lowergreek', 'lowerroman',
                'korean-consonant', 'hebrew', 'cjk-decimal']
      walk = lambda do |node, depth|
        node.blocks.each do |block|
          # A dlist's blocks are [terms, description] Array pairs, not nodes.
          next unless block.respond_to?(:context)
          # Shrink each wide verbatim block (diagram or code) just enough to
          # fit the page width. A block whose longest line would fall below the
          # theme's minimum font size anyway -- a prose-like prompt line -- is
          # left alone, so it keeps its normal size and wraps instead.
          if [:literal, :listing].include?(block.context)
            longest = Array(block.lines).map(&:length).max.to_i
            block.set_attr('autofit-option', '') if longest.between?(1, 125)
          end
          # A list inside a cell continues the nesting of the list that holds
          # the table, so the cell's blocks are walked at the table's depth.
          if block.context == :table
            (block.rows.head + block.rows.body + block.rows.foot).each do |row|
              row.each do |cell|
                walk.call(cell.inner_document, depth) if cell.inner_document
              end
            end
          end
          if block.context == :olist
            block.style = styles[depth] || styles.last
            block.set_attr('style', styles[depth] || styles.last)
            walk.call(block, depth + 1)
          else
            walk.call(block, depth) if block.respond_to?(:blocks)
          end
        end
      end
      walk.call(document, 0)
      nil
    end
  end
end

# The three added schemes follow the W3C ready-made counter definitions.
# Each counter keeps its ordinal so starts, reversed lists, and multi-character
# markers use the same progression as the browser's CSS counters.
class AdocentListNumeral
  KOREAN = 'ㄱㄴㄷㄹㅁㅂㅅㅇㅈㅊㅋㅌㅍㅎ'.chars.freeze
  HAN = '〇一二三四五六七八九'.chars.freeze
  HEBREW = [
    [10000, 'י׳'], [9000, 'ט׳'], [8000, 'ח׳'], [7000, 'ז׳'], [6000, 'ו׳'],
    [5000, 'ה׳'], [4000, 'ד׳'], [3000, 'ג׳'], [2000, 'ב׳'], [1000, 'א׳'],
    [400, 'ת'], [300, 'ש'], [200, 'ר'], [100, 'ק'], [90, 'צ'], [80, 'פ'],
    [70, 'ע'], [60, 'ס'], [50, 'נ'], [40, 'מ'], [30, 'ל'], [20, 'כ'],
    [19, 'יט'], [18, 'יח'], [17, 'יז'], [16, 'טז'], [15, 'טו'], [10, 'י'],
    [9, 'ט'], [8, 'ח'], [7, 'ז'], [6, 'ו'], [5, 'ה'], [4, 'ד'], [3, 'ג'],
    [2, 'ב'], [1, 'א'],
  ].map(&:freeze).freeze

  def initialize style, ordinal
    @style = style
    @ordinal = ordinal
  end

  def next
    self.class.new @style, @ordinal + 1
  end

  def pred
    self.class.new @style, @ordinal - 1
  end

  # Prawn paints this marker on a left-to-right line. Reverse only the Hebrew
  # glyph run; the paragraph and the trailing period retain their direction.
  def to_s
    result = text
    @style == 'hebrew' && @ordinal.between?(1, 10999) ? result.reverse : result
  end

  def text
    case @style
    when 'korean-consonant'
      korean
    when 'hebrew'
      hebrew
    when 'cjk-decimal'
      @ordinal < 0 ? @ordinal.to_s : @ordinal.to_s.chars.map { |digit| HAN[digit.to_i] }.join
    end
  end

  private

  def korean
    return @ordinal.to_s if @ordinal < 1
    remaining = @ordinal
    symbols = []
    while remaining > 0
      remaining, digit = (remaining - 1).divmod KOREAN.length
      symbols.unshift KOREAN[digit]
    end
    symbols.join
  end

  def hebrew
    return @ordinal.to_s unless @ordinal.between? 1, 10999
    remaining = @ordinal
    HEBREW.map do |value, symbol|
      count, remaining = remaining.divmod value
      symbol * count
    end.join
  end
end

module AdocentOrderedMarkers
  STYLES = ['korean-consonant', 'hebrew', 'cjk-decimal'].freeze

  def convert_olist node
    return super unless STYLES.include? node.style
    add_dest_for_block node if node.id
    start = (node.attr 'start') || ((node.option? 'reversed') ? node.items.size : 1)
    @list_numerals << AdocentListNumeral.new(node.style, start.to_i)
    begin
      convert_list node
    ensure
      @list_numerals.pop
    end
  end

  # The converter indents a list by the theme's list indent and hangs each marker left of its item,
  # set flush right against the text. It reserves no room for a wide marker, so VIII. or a long
  # counter of another style reaches past the start of the block that holds the list: into the page
  # margin in prose and across the rule of a table cell. A list whose widest marker needs more room
  # than the indent gives moves as a whole by the difference, so its items keep one edge and every
  # marker stays inside the block. A list whose markers fit keeps the theme's indent.
  def convert_list node
    overhang = node.context == :olist ? (adocent_marker_overhang node) : 0
    overhang > 0 ? (indent(overhang) { super }) : super
  end

  private

  # Each marker is built and measured the way the item converter builds and draws it: from the
  # numeral the list starts at, in the marker font, with its characters set half a point closer, and
  # with the gap of one x that separates it from its item. A marker drawn flush right ends at that
  # gap, so its drawn width decides how far it reaches. The closer setting is subtracted rather than
  # applied, because applying it writes to the page, and a page that holds anything no longer counts
  # as empty when a heading tests whether it starts a page.
  def adocent_marker_overhang node
    numeral = @list_numerals[-1]
    return 0 if numeral.nil? || numeral == ''
    direction = (node.option? 'reversed') ? :pred : :next
    decimal = node.style == 'decimal'
    markers = node.items.map do
      current, numeral = numeral, (numeral.public_send direction)
      decimal && current.abs < 10 ? %(#{current < 0 ? '-' : ''}0#{current.abs}.) : %(#{current}.)
    end
    family, size, style = [:font_family, :font_size, :font_style].map { |key| @theme[%(olist_marker_#{key})] }
    overhang = 0
    font (family || font_family), size: (size || font_size), style: style&.to_sym do
      widest = markers.map { |marker| (rendered_width_of_string marker) - (0.5 * marker.length) }.max
      overhang = [widest + (rendered_width_of_char 'x') - @theme.list_indent, 0].max
    end
    overhang
  end
end

Asciidoctor::PDF::Converter.prepend AdocentOrderedMarkers

# A cell keeps a ragged edge. Justifying a cell spreads six or seven words across a narrow column,
# which opens rivers down a table that the same setting never opens in prose. A plain cell takes its
# column's alignment, but an AsciiDoc cell sets its blocks in the document's justified alignment
# unless it is centred or right-aligned and holds paragraphs alone. Its blocks are therefore set
# flush left for both the measuring and the drawing of the cell. A centred or right-aligned cell of
# paragraphs still takes its own alignment, and a block whose role names an alignment keeps it.
module AdocentRaggedCells
  private

  def apply_font_properties
    aligned = @pdf.instance_variable_get :@base_text_align
    @pdf.instance_variable_set :@base_text_align, 'left'
    begin
      super
    ensure
      @pdf.instance_variable_set :@base_text_align, aligned
    end
  end
end

Prawn::Table::Cell::AsciiDoc.prepend AdocentRaggedCells

module ExampleBlockRoleColors
  ROLE_COLORS = {
    'bad-example'  => { background: 'FDECEA', border: 'D9534F' },
    'good-example' => { background: 'E6F4EA', border: '28A745' },
  }.freeze

  def convert_example node
    role = (node.roles || []).find { |r| ROLE_COLORS.key? r }
    return super unless role

    colors = ROLE_COLORS[role]
    saved = {
      bg: @theme.example_background_color,
      bc: @theme.example_border_color,
      bw: @theme.example_border_width,
    }
    @theme.example_background_color = colors[:background]
    @theme.example_border_color = colors[:border]
    @theme.example_border_width = saved[:bw] || 0.75
    begin
      super
    ensure
      @theme.example_background_color = saved[:bg]
      @theme.example_border_color = saved[:bc]
      @theme.example_border_width = saved[:bw]
    end
  end
end

Asciidoctor::PDF::Converter.prepend ExampleBlockRoleColors

# A bibliography entry's metadata block (`[horizontal.source-fields]`) is a
# machine-facing record: it renders small and muted so it recedes behind the
# prose, and its monospaced values (paths, digests) take the same muted color
# instead of the code accent. The stock horizontal-dlist table carries row
# spacing this block can't tune away, so the rows are drawn directly: term
# floated left in a fixed column, value indented beside it, a hair of space
# between rows. The sizes and colors live in the theme under `source_fields`.
# Any incompatibility with a future asciidoctor-pdf falls back to the stock
# renderer instead of failing the export.
module SourceFieldsRole
  TERM_COLUMN_WIDTH = 68
  TERM_GUTTER = 8
  ROW_GAP = 1.5
  # What a code span is drawn as outside a record: a filled, framed chip.
  CHIP_KEYS = %i[background_color border_color border_width border_offset border_radius].freeze

  def convert_dlist node
    return super unless (node.roles || []).include? 'source-fields'
    # Inline code colors are compiled into the text formatter's Transform at
    # converter startup, so a theme override mid-render has no effect; the
    # compiled setting itself is swapped for the duration of the block.
    code_settings = text_formatter.instance_variable_get(:@transform)
      &.instance_variable_get(:@theme_settings)&.dig(:code)
    saved_code = code_settings && code_settings[:color]
    muted = @theme.source_fields_font_color
    code_settings[:color] = muted if code_settings && muted
    # A record is a column of paths and digests rather than a sentence with a
    # span quoted into it, so the chip the span is drawn as is put away for the
    # length of the record. Its frame would stand the monospaced values a point
    # to the right of the plain ones, which breaks the one alignment the record
    # is read by, and a column of framed values reads as a grid of boxes.
    saved_chip = code_settings ? CHIP_KEYS.to_h { |key| [key, code_settings[key]] } : {}
    CHIP_KEYS.each { |key| code_settings.delete key } if code_settings
    begin
      # The DOCX export sets a symmetric 6pt gap above and below the record;
      # match it here: halve the inherited top margin, close with 6pt.
      move_up 6 unless at_page_top?
      theme_font :source_fields do
        line_height = @theme.source_fields_line_height || 1.2
        node.items.each do |terms, desc|
          term_text = terms.map(&:text).join ' '
          desc_text = desc && desc.text? ? desc.text : ''
          advance_page if !at_page_top? && cursor < 16
          float do
            bounding_box [0, cursor], width: TERM_COLUMN_WIDTH do
              theme_font :description_list_term do
                ink_prose term_text, margin_bottom: 0,
                          line_height: line_height
              end
            end
          end
          indent TERM_COLUMN_WIDTH + TERM_GUTTER do
            ink_prose desc_text, margin_bottom: ROW_GAP,
                      line_height: line_height
          end
        end
      end
      move_down 6
    rescue StandardError
      super
    ensure
      if code_settings
        code_settings[:color] = saved_code
        saved_chip.each do |key, value|
          value.nil? ? code_settings.delete(key) : code_settings[key] = value
        end
      end
    end
  end
end

Asciidoctor::PDF::Converter.prepend SourceFieldsRole

# Prawn draws an underline a fixed point and a quarter below the baseline,
# whatever size the text is set at, so on anything larger than small print the
# rule is drawn straight through the descenders: the tail of a p or a g is cut
# by the line that is supposed to sit under it. The rule is dropped to the
# descent line of the font the fragment is set in, which is where the page
# draws it and which clears every descender the face has.
module AdocentUnderlineBelowDescenders
  def underline_points
    y = baseline - descender
    [[left, y], [right, y]]
  end
end

Prawn::Text::Formatted::Fragment.prepend AdocentUnderlineBelowDescenders

# A table cell draws its own four borders, and the cells are drawn one after
# another, so the light line dividing two columns is laid over the ends of the
# heavy navy rules that close the header and the table, and each rule is left
# notched where a column boundary crosses it. The page draws no such notch: its
# borders collapse, and the heavier rule wins the crossing.
#
# Ordering the sides of one cell is not enough, because the next cell draws its
# own side after this cell has drawn its top and its bottom. The whole page of
# cells is therefore drawn in two passes: every side first, every rule across
# second. Where two rules of one weight cross, the crossing is invisible; where
# a navy rule crosses a light divider, the navy covers it.
module AdocentHorizontalRulesLast
  SIDES = [:left, :right].freeze
  ACROSS = [:top, :bottom].freeze

  def draw_cells cells
    cells.each do |cell, pt|
      cell.set_width_constraints
      cell.draw_background pt
    end
    [SIDES, ACROSS].each do |drawn|
      cells.each do |cell, pt|
        asked = cell.borders
        cell.borders = asked & drawn
        cell.draw_borders pt
        cell.borders = asked
      end
    end
    cells.each { |cell, pt| cell.draw_bounded_content pt }
  end
end

Prawn::Table::Cell.singleton_class.prepend AdocentHorizontalRulesLast

# A footnote marker is a link to the note and the number of the note is a link
# back, and a link is underlined. An underline under a superscript marker sits
# in the line of text above it, and the page draws neither: the stylesheet
# clears the rule from both. The mark these two carry is their own, so the
# decoration is taken off them alone and every other link keeps it.
module AdocentPlainFootnoteMarkers
  FOOTNOTE = /\A_footnote(?:def|ref)_/

  def apply parsed, inherited = nil, format_options = {}
    super.each do |fragment|
      next unless FOOTNOTE.match? fragment[:anchor].to_s
      styles = fragment[:styles]
      next unless styles&.delete? :underline
      fragment.delete :styles if styles.empty?
    end
  end
end

Asciidoctor::PDF::FormattedText::Transform.prepend AdocentPlainFootnoteMarkers

# Track the code element itself, not its font: a custom theme may use the same
# face for prose and code. The marker follows nested formatting in either link
# nesting order. Unframed source metadata and ordinary links keep their styles.
module AdocentLinkedCodeFrames
  private

  def build_fragment fragment, tag_name, attributes
    result = super
    result[:adocent_code_span] = true if tag_name == :code
    if result[:adocent_code_span] && (result[:link] || result[:anchor]) && result[:border_width]
      result[:border_color] = @theme_settings[:link][:color]
      result[:border_width] = 1
      result[:styles]&.delete :underline
    end
    result
  end
end

Asciidoctor::PDF::FormattedText::Transform.prepend AdocentLinkedCodeFrames

# Measurement and painting must use the same leading. Change the text-box
# options before either happens, and only for cells with a framed code link.
module AdocentCodeLinkCellLeading
  protected

  def text_box extra_options = {}
    if (inline = @text_options[:inline_format])
      options = inline.is_a?(Array) ? inline : []
      fragments = @pdf.text_formatter.format @content, *options
      linked = fragments.any? do |fragment|
        fragment[:adocent_code_span] && fragment[:border_width] && (fragment[:link] || fragment[:anchor])
      end
      if linked
        leading = [extra_options.fetch(:leading, @text_options[:leading]).to_f, @pdf.font_size * 0.5].max
        return super extra_options.merge(leading: leading)
      end
    end
    super
  end
end

Prawn::Table::Cell::Text.prepend AdocentCodeLinkCellLeading

# A framed span is painted wider than its words: the offset of the frame is added to the fragment on
# both of its sides when the fragment is drawn, but the line wrap measures the words alone. A line
# holding a framed span therefore runs past its measure by twice the offset, and a table cell lets
# its text run a point past the measure on top of that, so a span that fills a cell is drawn across
# the rule that closes the cell.
#
# Justified text is left as it is set. Its word spacing is worked out from the widths the fragments
# are drawn at, so the overrun is already taken back out of the spaces of the line, and reserving the
# width there as well would move the breaks of every paragraph that holds a span. Text set any other
# way keeps the width of the frame back while it places the span and charges it to the line once the
# span is placed, so the frame never holds more than the line had room for. The width is kept back
# from the measure rather than added to what the line holds, which leaves an empty line empty, so a
# span too long for a line of its own is still broken between its characters.
module AdocentFramedWidthReserve
  def wrap array
    @line_wrap.instance_variable_set :@adocent_framed_reserve, @align != :justify
    super
  end
end

Prawn::Text::Formatted::Box.prepend AdocentFramedWidthReserve

module AdocentFramedLineWrap
  def add_fragment_to_line fragment
    offset = @adocent_framed_reserve && fragment != "\n" && !fragment.empty? &&
             @arranger.current_format_state[:border_offset]
    return super unless offset
    reserve = offset * 2
    @width -= reserve
    begin
      placed = super
    ensure
      @width += reserve
    end
    @accumulated_width += reserve if placed
    placed
  end
end

Prawn::Text::Formatted::LineWrap.prepend AdocentFramedLineWrap

# The page frames a table along its top and its bottom and leaves the sides of
# it open: the columns are divided by the grid rather than closed by a frame.
# AsciiDoc frames every table on all four sides unless the author says
# otherwise, so a table carrying that default is reframed and one the author
# framed deliberately is left as it was asked for.
#
# This is decided as the table is converted rather than while the tree is
# walked, because a document gains tables after the walk: the record of when it
# was written is one the conversion adds for itself, and reframing only what
# the author wrote would leave that one boxed and every other open.
module AdocentOpenTableSides
  def convert_table node
    node.set_attr('frame', 'topbot') if (node.attr 'frame', 'all') == 'all'
    super
  end
end

Asciidoctor::PDF::Converter.prepend AdocentOpenTableSides

require_relative 'footnote-typography'
require_relative 'footnote-layout'
require_relative 'footnote-units'
require_relative 'paragraph-headers'
require_relative 'markup-parsing'
require_relative 'glyph-fonts'
require_relative 'paged-text'
require_relative 'code-page-characters'
require_relative 'png-pixel-data'
require_relative 'png-palette-opacity'
require_relative 'undrawn-pictures'

# The PDF converter resolves every image it draws through resolve_image_path rather than through
# Asciidoctor: block and inline images, admonition icons, the cover, the title logo and the page
# backgrounds and foregrounds. Each path it resolves is held to the rule repository-paths.rb holds
# Asciidoctor's own paths to. An image the converter wrote out itself, from data written into the
# document, is a temporary file of its own and is left alone. An inline icon drawn from an image is
# the one image the converter finds without that method, so its path is checked where it is formed.
module AdocentPdfImagePaths
  def resolve_image_path node, image_path, image_format, relative_to = true
    resolved = super
    return resolved if resolved.nil? || @tmp_files&.value?(resolved)
    AdocentRepositoryPaths.verified node.document, resolved
  end

  def convert_inline_icon node
    doc = node.document
    if (icons = doc.attr 'icons') && icons != 'font'
      AdocentRepositoryPaths.verified doc,
        (::File.absolute_path %(#{node.target}.#{doc.attr 'icontype', 'png'}), (doc.attr 'iconsdir'))
    end
    super
  end
end

Asciidoctor::PDF::Converter.prepend AdocentPdfImagePaths

# Two readers of images reach a file without either method above. The formatter loads the picture an
# img tag of formatted text names, and a raw img tag in a passthrough names one directly. The SVG
# renderer loads each picture an SVG links to, and asciidoctor-pdf hands it no jail in the unsafe mode a
# conversion runs in. Neither sees the document being converted, so the conversion marks it on its
# thread for its length, and both readers hold each path to the repository of the marked document. An
# image the converter wrote out itself, from data written into the document, is left alone as above.
module AdocentConvertedDocument
  KEY = :adocent_converted_document

  def self.current
    Thread.current[KEY]
  end

  def convert_document doc
    previous = Thread.current[KEY]
    Thread.current[KEY] = doc
    super
  ensure
    Thread.current[KEY] = previous
  end
end

Asciidoctor::PDF::Converter.prepend AdocentConvertedDocument

module AdocentFormattedImagePaths
  def wrap fragments
    if (doc = AdocentConvertedDocument.current)
      written = (@document.instance_variable_get :@tmp_files) || {}
      fragments.each do |fragment|
        next unless (path = fragment[:image_path]) && !(written.value? path)
        AdocentRepositoryPaths.verified doc, path
      end
    end
    super
  end
end

Prawn::Text::Formatted::Box.prepend AdocentFormattedImagePaths

Prawn::SVG::Loaders::File.prepend (Module.new do
  def assert_valid_path! path
    super
    (doc = AdocentConvertedDocument.current) && (AdocentRepositoryPaths.verified doc, path)
  end
end)
