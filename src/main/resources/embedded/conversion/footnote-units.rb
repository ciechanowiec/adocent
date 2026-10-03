# Stable structural identities survive full reparsing, unlike Ruby object IDs.
Asciidoctor::Extensions.register do
  treeprocessor do
    process do |document|
      ordinal = 0
      walk = lambda do |node, enclosure|
        ordinal += 1
        own = "unit-#{ordinal}"
        unit = enclosure || own
        node.set_attr 'adocent-layout-unit', unit
        nested = [:example, :sidebar].include?(node.context) ? unit : enclosure
        node.blocks.each { |block| walk.call(block, nested) if block.respond_to? :context }
        if node.context == :table
          (node.rows.head + node.rows.body + node.rows.foot).flatten.each do |cell|
            walk.call(cell.inner_document, unit) if cell.inner_document
          end
        end
        node.items.each { |item| walk.call(item, nested) } if [:olist, :ulist].include? node.context
      end
      walk.call document, nil
      opening = lambda do |node|
        return node.attr('adocent-layout-unit') if node.context == :list_item && node.text?
        child = [:olist, :ulist].include?(node.context) ? node.items.first : node.blocks.first
        # A description list holds its entries as arrays of terms and a description, not as nodes.
        child = nil unless child.respond_to? :context
        first = child ? opening.call(child) : node.attr('adocent-layout-unit')
        first = "#{node.attr('adocent-layout-unit')}:row-0" if node.context == :table
        node.set_attr 'adocent-opening-unit', first if node.context == :section
        first
      end
      (document.find_by context: :section).each { |section| opening.call section }
      nil
    end
  end
end

# A table renders cells after measuring the complete table. The draw-time row,
# rather than the converter's last visited cell, owns the marker's position.
module AdocentFootnoteTable
  def initialize data, pdf, options = {}, &block
    @adocent_table_unit = pdf.adocent_unit if pdf.respond_to? :adocent_unit
    super
    @cells.each do |cell|
      cell.instance_variable_set :@adocent_note_unit, "#{@adocent_table_unit}:row-#{cell.row}"
    end if @adocent_table_unit
  end

  def start_new_page? cell, offset, bounds
    forced = @adocent_table_unit && cell.column == 0 && @pdf.adocent_layout &&
      @pdf.page_number < @pdf.adocent_minimum("#{@adocent_table_unit}:row-#{cell.row}", cell.y + offset, false)
    reference = [bounds, @pdf.margin_box].max_by(&:absolute_bottom)
    forced || super(cell, offset, reference)
  end

  def ink_and_draw_cells_and_start_new_page cells, cell
    result = super
    return result unless @adocent_table_unit && @pdf.adocent_layout
    minimum = @pdf.adocent_minimum "#{@adocent_table_unit}:row-#{cell.row}", cell.y + result[1], false
    return result if @pdf.page_number >= minimum
    @pdf.adocent_advance_to minimum
    next_cells = []
    offset = @pdf.y - cell.y - add_header(cell.row, next_cells)
    [next_cells, offset]
  end

  def initial_row_on_initial_page
    if @adocent_table_unit && @pdf.adocent_layout
      @pdf.adocent_prepare "#{@adocent_table_unit}:row-0", false
    end
    super
  end
end

module AdocentFootnoteCell
  def draw_bounded_content point
    return super unless @adocent_note_unit && @pdf.respond_to?(:adocent_in_unit)
    bottom = @pdf.bounds.absolute_bottom + point[1] - height
    @pdf.adocent_in_unit(@adocent_note_unit) { super }
    @pdf.adocent_unit_bottom @adocent_note_unit, bottom
    @pdf.adocent_layout.record_unit @adocent_note_unit, @pdf.page_number, bottom + height, @pdf.page_number, bottom if @pdf.adocent_layout && !@pdf.scratch?
  end
end

Prawn::Table.prepend AdocentFootnoteTable
Prawn::Table::Cell.prepend AdocentFootnoteCell


# Measured body and note heights let us discard obsolete page pins. A pin is a
# cycle breaker, not a permanent blank area in the finished document.
class AdocentFootnoteLayout
  attr_reader :note_heights, :bottoms, :heights

  # Plain hashes survive the converter's scratch-document Marshal copies.
  # Index values share the marker records, so row-bottom updates stay visible.
  def index_markers
    previous = @input.fetch('markers', {})
    @markers_by_unit = previous.group_by { |_, marker| marker['unit'] }.transform_values(&:to_h)
    @markers_by_page = {}
    @marker_order = {}
    chunks = @input.fetch('signature', [nil, nil, []])[2]
    @carry_by_page = chunks.group_by { |_, page, _| page }.transform_values do |entries|
      entries.select { |index, page, _| previous.dig(index, 'page').to_i < page }.sum { |_, _, height| height }
    end
  end

  def on_page page
    @markers_by_page.fetch page, {}
  end

  def record_unit unit, first, top, last, bottom
    previous = @units[unit]
    top = [top, previous['top']].max if previous && previous['first'] == first
    @units[unit] = { 'first' => first, 'top' => top, 'last' => last, 'bottom' => bottom }
    @heights[unit] = [@heights.fetch(unit, 0), (top - bottom).round(PRECISION)].max if first == last
  end

  def pin_marker unit, target, marker_page
    first = @units.fetch(unit, {}).fetch('first', marker_page)
    target -= marker_page - first
    @pins[unit] = [minimum(unit), target].max
  end

  def page_fits? pdf, page
    bottom = @bottoms[page]
    geometry = pdf.instance_variable_get(:@adocent_geometry)[page]
    bottom && geometry && bottom >= geometry[:margin][2] + @reserves.fetch(page.to_s, 0)
  end

  # A unit's content is fixed, so its height varies only with where it lands:
  # leading space collapses at a page top, and an overrun splits it. Judging
  # by the latest landing alone lets each decision reverse the one before it.
  # The tallest single-page landing is the in-flow height, and it only grows.
  def unit_height unit
    metric = @units[unit] || @input.fetch('units', {})[unit]
    latest = metric['top'] - metric['bottom'] if metric && metric['first'] == metric['last']
    [latest, @heights[unit]].compact.max
  end

  def admission unit, page, geometry, position
    height = unit_height unit
    return unless height
    markers = @markers_by_unit.fetch unit, {}
    return if markers.empty?
    metric = @units[unit] || @input.fetch('units', {})[unit]
    return unless metric
    # The final marker can sit closer to the block's bottom than the planner's
    # clearance allows, especially in the last list item (no trailing margin).
    depth = markers.values.map { |marker| metric['top'] - marker['y'] + position[:clearance] }.max
    height = [[height, depth].max - position[:prefix], 0].max
    owners = markers.keys
    heights = @input.fetch('note_heights', {})
    own = owners.sum { |index| heights.fetch(index, Float::INFINITY) }
    maximum = geometry[:height] - geometry[:margin][0] - geometry[:margin][2]
    return if height + own + GAP > maximum
    current = on_page(page).keys
    admitted = @admitted.fetch(page, [])
    notes = (owners + current + admitted).uniq.sum { |index| heights.fetch(index, Float::INFINITY) }
    carry = @carry_by_page.fetch page, 0
    required = notes + carry + GAP
    @pins.delete unit
    return false unless position[:top] - height >= geometry[:margin][2] + required
    @admitted[page] = (admitted + owners).uniq
    required
  end

end

module AdocentFootnoteMeasurements
  def adocent_minimum unit, top = y, reserve = true
    return @adocent_layout.minimum(unit) if scratch?
    geometry = @adocent_geometry.fetch page_number
    prefix = @adocent_prefixes[unit]
    used = prefix && prefix[0] == page_number ? prefix[1] - top : 0
    position = { top: top, prefix: used, clearance: @root_font_size * AdocentFootnoteLayout::MARKER_CLEARANCE }
    required = @adocent_layout.admission unit, page_number, geometry, position
    return @adocent_layout.minimum(unit) if required.nil?
    return page_number + 1 if required == false
    margin = geometry[:margin].dup
    margin[2] += required
    set_page_margin margin if reserve
    page_number
  end

  def adocent_prepare unit, reserve = true
    while (minimum = adocent_minimum(unit, y, reserve)) > page_number
      adocent_advance_to minimum
    end
  end

  def adocent_body_bottom
    return unless page_number > 0
    previous = @adocent_layout.bottoms.fetch(page_number, y)
    @adocent_layout.bottoms[page_number] = [previous, y].min
  end

  def adocent_record_unit unit, start
    adocent_body_bottom unless @adocent_planning
    prefix = @adocent_prefixes.delete unit
    start = prefix if prefix && prefix[0] == start[0]
    ending = @adocent_prose_ends.delete(unit) || [page_number, y]
    @adocent_layout.record_unit unit, *start, *ending
  end

  def traverse node, opts = {}
    if @adocent_layout && !scratch? && node.context == :list_item && !@adocent_ink_unit
      @adocent_prose_ends[adocent_unit] = [page_number, y]
    end
    super
  end

  def ink_general_heading node, title, opts = {}
    if @adocent_layout && !scratch? && (unit = node.attr('adocent-opening-unit'))
      @adocent_prefixes[unit] ||= [page_number, y]
    end
    super
  end

  # The theme's fixed amount of space below a heading can admit the heading
  # alone when a table follows it. Use the converter's actual-content probe on
  # footnote pages, after reserving the opening block's notes.
  def arrange_heading node, title, opts
    occupied = @adocent_layout && (@adocent_layout.reserved(page_number) > 0 ||
      !@adocent_layout.on_page(page_number).empty?)
    return super unless occupied && !scratch?
    saved = @theme.heading_min_height_after
    @theme.heading_min_height_after = 'auto'
    begin
      super
    ensure
      @theme.heading_min_height_after = saved
    end
  end

  def convert_section node, opts = {}
    return super unless @adocent_layout && !scratch?
    unit = node.attr 'adocent-opening-unit'
    adocent_prepare unit if unit
    super
  end
end

Asciidoctor::PDF::Converter.prepend AdocentFootnoteMeasurements
