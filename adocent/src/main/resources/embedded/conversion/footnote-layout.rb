require 'json'
require 'digest'

# Pass state is plain data: the converter marshals itself when it measures boxes.
# The Java caller starts each pass from a fresh source tree, not yesterday's catalog.
class AdocentFootnoteLayout
  GAP = 12.0
  RULE_WIDTH = 36.0
  RULE_WEIGHT = 0.5
  PRECISION = 3
  TOLERANCE = 0.001
  MARKER_CLEARANCE = 2
  BODY_CLEARANCE = 3
  RULE_OFFSET = 4

  attr_reader :markers, :chunks, :reserves, :pins

  def initialize path
    @path = path
    @input = JSON.parse File.read(path)
    @markers = {}
    @chunks = []
    @reserves = {}
    @units = {}
    @note_heights = {}
    @measurements = {}
    @admitted = {}
    @bottoms = {}
    @heights = @input.fetch('heights', {}).dup
    @pins = @input.fetch('pins', {}).dup
    index_markers
  end

  def reserved page
    @input.fetch('reserves', {}).fetch(page.to_s, 0).to_f
  end

  def minimum unit
    @pins.fetch(unit.to_s, 0)
  end

  def measurement key
    @input.fetch('measurements', {})[key]&.transform_keys(&:to_sym) if key
  end

  def remember_measurement key, value
    @measurements[key] = value if key
  end

  def marker index, page, owner, position
    previous = @markers[index]
    @marker_order[index] ||= @markers.length
    on_page(previous['page']).delete index if previous
    current = @markers[index] = { 'page' => page, 'unit' => owner, 'y' => position.round(PRECISION) }
    (@markers_by_page[page] ||= {})[index] = current
    # Re-drawing a marker must preserve the canonical insertion order, even if
    # it changes page. Admission sums use that order in the unindexed layout.
    @markers_by_page[page] = on_page(page).sort_by { |number, _| @marker_order[number] }.to_h if previous
  end

  def add index, page, fragments, metrics
    @chunks << { index: index, page: page, fragments: fragments }.merge(metrics)
    @reserves[page.to_s] = (@reserves.fetch(page.to_s, GAP) + metrics[:height]).round(PRECISION)
  end

  def finish pdf, empty_pages
    assignments = @markers.transform_values { |marker| marker['page'] }
    signature = [assignments, @reserves, @chunks.map { |chunk| [chunk[:index], chunk[:page], chunk[:height]] },
                 pdf.page_count]
    previous = @input['signature']
    @markers.each do |index, marker|
      later = @input.fetch('markers', {}).dig(index, 'page').to_i
      if marker['page'] < later && !page_fits?(pdf, marker['page'])
        pin_marker marker['unit'], later, marker['page']
      end
    end
    aligned = @chunks.group_by { |chunk| chunk[:index] }.all? do |index, chunks|
      chunks.first[:page] == @markers.fetch(index)['page']
    end
    stable = aligned && signature == previous && @pins == @input.fetch('pins', {}) &&
             @heights == @input.fetch('heights', {})
    stable = true if @markers.empty? && @chunks.empty?
    count = @input.fetch('passes', 0) + 1
    pdf.state.store.info.data[:AdocentFootnotePasses] = count
    result = { stable: stable, passes: count, markers: @markers, reserves: @reserves,
               pins: @pins, signature: signature, units: @units, heights: @heights, note_heights: @note_heights,
               measurements: @measurements }
    result = compact(result, empty_pages) unless empty_pages.empty?
    File.write @path, JSON.generate(result)
    result[:stable]
  end

  # Re-layout with compressed page numbers, rather than deleting pages from an
  # inked PDF: the fresh pass also rebuilds page references, the TOC and the index.
  def compact result, empty_pages
    page = lambda { |number| number - empty_pages.count { |empty| empty < number } }
    markers = result[:markers].transform_values { |marker| marker.merge('page' => page.call(marker['page'])) }
    reserves = result[:reserves].to_h { |number, height| [page.call(number.to_i).to_s, height] }
    pins = result[:pins].transform_values { |number| page.call number }
    signature = [markers.transform_values { |marker| marker['page'] }, reserves,
                 result[:signature][2].map { |index, number, height| [index, page.call(number), height] },
                 result[:signature][3] - empty_pages.size]
    result.merge stable: false, markers: markers, reserves: reserves, pins: pins, signature: signature
  end
end

module AdocentPageFootnotes
  def init_pdf doc
    super
    path = doc.attr 'adocent-footnote-layout'
    @adocent_continuation = doc.attr 'adocent-footnote-continuation'
    if (doc.attr 'adocent-footnotes', 'end') == 'floating' && path && !path.empty?
      @adocent_layout = AdocentFootnoteLayout.new path
    end
    @adocent_unit = nil
    @adocent_ink_unit = nil
    @adocent_geometry = {}
    @adocent_prefixes = {}
    @adocent_prose_ends = {}
    @adocent_forced_blanks = Set.new
    allocate_scratch_prototype if @adocent_layout
    self
  end

  def adocent_layout
    @adocent_layout
  end

  def adocent_unit
    @adocent_ink_unit || @adocent_unit || 'document'
  end

  def adocent_in_unit unit
    saved = @adocent_ink_unit
    @adocent_ink_unit = unit
    yield
  ensure
    @adocent_ink_unit = saved
  end

  def convert node, name = nil, opts = {}
    return super unless @adocent_layout && !node.inline? && node.context != :document
    saved = @adocent_unit
    @adocent_unit = node.attr 'adocent-layout-unit', saved
    if !scratch? && !@adocent_ink_unit && @adocent_unit != saved
      adocent_prepare @adocent_unit
    end
    start = [page_number, y]
    begin
      super
    ensure
      adocent_record_unit @adocent_unit, start unless scratch? || @adocent_ink_unit || @adocent_unit == saved
      @adocent_unit = saved
    end
  end

  def convert_list_item node, list, opts = {}
    return super unless @adocent_layout && !scratch? && node.respond_to?(:attr)
    saved = @adocent_unit
    @adocent_unit = node.attr 'adocent-layout-unit', saved
    adocent_prepare @adocent_unit unless @adocent_ink_unit || @adocent_unit == saved
    start = [page_number, y]
    begin
      super
    ensure
      adocent_record_unit @adocent_unit, start unless scratch? || @adocent_ink_unit || @adocent_unit == saved
      @adocent_unit = saved
    end
  end

  def adocent_advance_to minimum
    while page_number < minimum
      @adocent_forced_blanks << page_number if !scratch? && page.empty?
      advance_page
    end
  end

  def adocent_empty_pages
    @adocent_forced_blanks.select do |number|
      !@adocent_layout.reserves.key?(number.to_s) &&
        !(@toc_extent && @toc_extent.page_range.cover?(number)) && state.pages[number - 1]&.empty?
    end.to_a
  end

  def adocent_unit_bottom unit, bottom
    return unless @adocent_layout && !scratch?
    @adocent_layout.on_page(page_number).each_value do |marker|
      next unless marker['unit'] == unit
      marker['bottom'] = [marker.fetch('bottom', bottom), bottom].min
    end
  end

  def init_page doc, current
    super
    return unless @adocent_layout
    base = @page_margin.fetch(page.layout).fetch(page_side(nil, @folio_placement[:inverted])).dup
    @adocent_geometry[page_number] = { margin: base.dup, width: page_width, height: page_height }
    base[2] += @adocent_layout.reserved page_number
    set_page_margin base
  end

  def dry_run ** options, &block
    return super unless @adocent_layout
    measured = scratch
    saved = measured.instance_variable_get :@adocent_virtual_next
    measured.instance_variable_set :@adocent_virtual_next,
                                   ((scratch? ? @adocent_virtual_page : page_number) || page_number) + options.fetch(:pages_advanced, 0)
    begin
      super
    ensure
      measured.instance_variable_set :@adocent_virtual_next, saved
    end
  end

  def start_new_page options = {}
    adocent_body_bottom if @adocent_layout && !scratch? && !@adocent_planning
    if @adocent_layout && scratch? && @adocent_virtual_next
      @adocent_virtual_page = @adocent_virtual_next
      @adocent_virtual_next += 1
      base = @page_margin.fetch(options[:layout] || page.layout).fetch(:recto).dup
      base[2] += @adocent_layout.reserved @adocent_virtual_page
      options = options.merge margin: base
    end
    super options
  end

  # The contents are measured in a scratch copy of the starting page's bounds, so
  # their end cursor counts from that page's bottom margin. A note reserve raises
  # the bottom of the page they end on, and replaying the cursor unconverted there
  # would start the body over the last contents entries.
  def allocate_toc doc, toc_num_levels, toc_start_cursor, break_after_toc
    return super unless @adocent_layout && !break_after_toc
    bottom = bounds.absolute_bottom
    extent = super
    move_cursor_to bottom + extent.to.cursor - bounds.absolute_bottom
    extent
  end

  def add_dest name, destination
    if @adocent_layout && !scratch? && name.start_with?('_footnoteref_') && !@adocent_inking
      @adocent_layout.marker name.delete_prefix('_footnoteref_'), page_number, adocent_unit, destination[3]
    end
    super
  end

  def ink_footnotes node
    return if node.context != :document
    return super unless @adocent_layout
    @adocent_planning = true
    adocent_plan_notes node
    @adocent_stable = @adocent_layout.finish self, adocent_empty_pages
    adocent_ink_notes if @adocent_stable
  end

  def write pdf, target
    if @adocent_layout && !@adocent_stable
      remove_tmp_files
      return
    end
    super
  end

  def adocent_plan_notes doc
    missing = doc.footnotes.reject { |note| @adocent_layout.markers.key? note.index.to_s }
    raise "PDF footnote markers were not drawn: #{missing.map(&:index).join(', ')}" unless missing.empty?
    theme_font :footnotes do
      adocent_note_column doc.footnotes
      @adocent_measurement_context = doc.footnotes.empty? ? nil : adocent_measurement_context
      scheduled = doc.footnotes.map { |note| adocent_note_entry note }.group_by { |entry| entry[:marker]['page'] }
      pending = []
      page = scheduled.keys.min
      while page
        geometry = @adocent_geometry[page] || @adocent_geometry.values.last
        current, capacity = adocent_page_entries scheduled, pending, page, geometry
        pending = adocent_fit_entries current, page, geometry, capacity
        page = pending.empty? ? scheduled.keys.min : page + 1
      end
    end
    last = @adocent_layout.chunks.map { |chunk| chunk[:page] }.max || page_count
    go_to_page page_count
    start_new_page while page_count < last
  end

  def adocent_note_entry note
    index = note.index.to_s
    fragments = adocent_note_fragments index, note.text
    { index: index, marker: @adocent_layout.markers.fetch(index), fragments: fragments }
  end

  # Every note starting or continuing on a page receives at least its first line.
  # Packing whole notes serially would strand a second long note several pages away.
  def adocent_page_entries scheduled, pending, page, geometry
    fresh = (scheduled.delete(page) || []).sort_by { |entry| entry[:index].to_i }
    maximum = adocent_page_capacity [], page, geometry
    raise 'PDF footnotes cannot fit between the page margins' if maximum <= 0
    loop do
      current = (pending + fresh).sort_by { |entry| entry[:index].to_i }
                                 .map { |entry| adocent_measured_entry entry, geometry }
      current.group_by { |entry| entry[:marker]['unit'] }.each do |unit, group|
        body = @adocent_layout.unit_height(unit) || @root_font_size * AdocentFootnoteLayout::BODY_CLEARANCE
        whole = group.sum { |entry| entry[:whole] }
        if whole + body <= maximum
          group.each { |entry| entry[:minimum] = entry[:whole] unless entry[:continued] }
        end
      end
      capacity = adocent_page_capacity fresh, page, geometry
      return [current, capacity] if current.sum { |entry| entry[:minimum] } <= capacity
      raise 'PDF footnote continuations cannot fit between the page margins' if fresh.empty?
      unit = fresh.last[:marker]['unit']
      postponed, fresh = fresh.partition { |entry| entry[:marker]['unit'] == unit }
      required = postponed.sum { |entry| (adocent_measured_entry entry, geometry)[:minimum] }
      raise 'PDF footnotes from one layout unit cannot all start on its page' if required > maximum
      @adocent_layout.pin_marker unit, page + 1, postponed.first[:marker]['page']
      (scheduled[page + 1] ||= []).concat postponed
    end
  end

  def adocent_measured_entry entry, geometry
    width = geometry[:width] - geometry[:margin][1] - geometry[:margin][3]
    measured = entry[:measurement]
    return entry.merge(measured) if measured && measured[:width] == width
    key = adocent_measurement_key entry, geometry
    measured = @adocent_layout.measurement(key) || adocent_compute_measurement(entry, geometry)
    @adocent_layout.remember_measurement key, measured
    @adocent_layout.note_heights[entry[:index]] = measured[:whole] unless entry[:continued]
    entry[:measurement] = measured
    entry.merge measured
  end

  def adocent_compute_measurement entry, geometry
    box = adocent_note_box entry[:fragments], geometry, geometry[:height], single_line: true
    box.render dry_run: true
    raise "PDF footnote #{entry[:index]} cannot fit in the page width" if box.nothing_printed?
    padding = font.descender + @theme.footnotes_item_spacing.to_f + 1 + AdocentFootnoteLayout::TOLERANCE
    minimum = box.height + padding
    full = adocent_note_box entry[:fragments], geometry, geometry[:height] * 100
    full.render dry_run: true
    whole = full.height + padding
    { width: geometry[:width] - geometry[:margin][1] - geometry[:margin][3], minimum: minimum, whole: whole }
  end

  # Only numeric measurements cross passes. Drawing callbacks and PDF objects
  # are always fresh. Image and other layout-dependent callbacks bypass reuse.
  def adocent_measurement_key entry, geometry
    return if entry[:continued] || !@adocent_measurement_context
    callbacks = [Asciidoctor::PDF::FormattedText::InlineDestinationMarker, AdocentFootnoteNumber]
    eligible = entry[:fragments].all? do |fragment|
      (!fragment[:font] || font_families.key?(fragment[:font])) &&
        Array(fragment[:callback]).all? { |value| callbacks.include? value }
    end
    return unless eligible
    dimensions = [geometry[:width] - geometry[:margin][1] - geometry[:margin][3] - @adocent_note_indent,
                  geometry[:height]]
    Digest::SHA256.hexdigest Marshal.dump([@adocent_measurement_context, dimensions, entry[:fragments]])
  end

  def adocent_measurement_context
    paths = font_families.values.flat_map(&:values)
    return unless paths.all? { |path| String === path }
    fonts = paths.uniq.map { |path| [path, (Digest::SHA256.file(path).hexdigest if File.file? path)] }
    settings = [font_family, font_style, font_size, font_scale, font.descender,
                (calc_line_metrics @base_line_height).leading, @theme.footnotes_item_spacing,
                @fallback_fonts, font_families, fonts, character_spacing, default_kerning?, text_direction]
    Digest::SHA256.hexdigest Marshal.dump(settings)
  end

  def adocent_page_capacity fresh, page, geometry
    top = geometry[:height] - geometry[:margin][0] - @root_font_size * AdocentFootnoteLayout::BODY_CLEARANCE
    fresh.each do |entry|
      marker = entry[:marker]
      next unless marker['page'] == page
      ceiling = marker['y'] - @root_font_size * AdocentFootnoteLayout::MARKER_CLEARANCE
      top = [top, ceiling, marker.fetch('bottom', ceiling)].min
    end
    top - geometry[:margin][2] - AdocentFootnoteLayout::GAP
  end

  def adocent_fit_entries entries, page, geometry, capacity
    pending = []
    reserved = entries.sum { |entry| entry[:minimum] }
    entries.each do |entry|
      reserved -= entry[:minimum]
      padding = font.descender + @theme.footnotes_item_spacing.to_f + 1 + AdocentFootnoteLayout::TOLERANCE
      box = adocent_note_box entry[:fragments], geometry, capacity - reserved - padding
      remaining = box.render dry_run: true
      raise "PDF footnote #{entry[:index]} has no room for its opening line" if box.nothing_printed?
      ink_height = (box.height + AdocentFootnoteLayout::TOLERANCE).ceil(AdocentFootnoteLayout::PRECISION)
      used = (ink_height + @theme.footnotes_item_spacing.to_f + 1).ceil(AdocentFootnoteLayout::PRECISION)
      @adocent_layout.add entry[:index], page, entry[:fragments], { height: used, ink_height: ink_height }
      capacity -= used
      unless remaining.empty?
        label = @adocent_continuation
        raise 'Missing document footnote continuation wording' unless label

        prefix = adocent_note_fragments entry[:index], label + ' ', false
        pending << entry.merge(fragments: prefix + remaining, continued: true, measurement: nil)
      end
    end
    pending
  end

  def adocent_note_box fragments, geometry, height, options = {}
    margins = geometry[:margin]
    settings = { document: self, at: [@adocent_note_indent, height],
                 width: geometry[:width] - margins[1] - margins[3] - @adocent_note_indent, height: height,
                 size: font_size, align: :justify, leading: (calc_line_metrics @base_line_height).leading,
                 fallback_fonts: @fallback_fonts, overflow: :truncate }.merge(options)
    Prawn::Text::Formatted::Box.new fragments.map(&:dup), settings
  end

  def adocent_ink_notes
    @adocent_inking = true
    saved = page_number
    @adocent_layout.chunks.group_by { |chunk| chunk[:page] }.each do |number, chunks|
      go_to_page number
      geometry = @adocent_geometry.fetch number
      margin = geometry[:margin]
      height = @adocent_layout.reserves.fetch number.to_s
      canvas do
        renderer.add_content '/AdocentFootnotes BMC'
        bounding_box [margin[3], margin[2] + height],
                     width: geometry[:width] - margin[1] - margin[3], height: height do
          stroke do
            line_width AdocentFootnoteLayout::RULE_WEIGHT
            horizontal_line 0, AdocentFootnoteLayout::RULE_WIDTH, at: height - AdocentFootnoteLayout::RULE_OFFSET
          end
          move_down AdocentFootnoteLayout::GAP
          theme_font :footnotes do
            chunks.each do |chunk|
              box = adocent_note_box chunk[:fragments], geometry, chunk[:ink_height], at: [@adocent_note_indent, cursor]
              box.render
              move_down chunk[:height]
            end
          end
        end
        renderer.add_content 'EMC'
      end
    end
    go_to_page saved
  ensure
    @adocent_inking = false
  end
end

Asciidoctor::PDF::Converter.prepend AdocentPageFootnotes
