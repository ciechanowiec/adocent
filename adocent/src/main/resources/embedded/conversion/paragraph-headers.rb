# Header eligibility comes from the same native source recognition used by the
# markup rules. Probe only whether the body starts here, not whether it all fits.
module AdocentParagraphHeaders
  def convert_list_item node, list, opts = {}
    return super unless node.respond_to?(:attr?) && node.attr?('adocent-paragraph-header')
    # Section headings probe their opening in a scratch document. That probe
    # must see the header's keep-with-body rule before accepting the section.
    if scratch?
      adocent_keep_header node
      return super
    end
    unit = node.blocks.first&.attr 'adocent-layout-unit'
    adocent_prepare unit if @adocent_layout && unit && !@adocent_ink_unit
    adocent_keep_header node
    @adocent_prefixes[unit] ||= [page_number, y] if @adocent_layout && unit && !@adocent_ink_unit
    super
  end

  def adocent_keep_header node
    orphaned = nil
    first = nil
    doc = node.document
    dry_run single_page: true do
      push_scratch doc
      first ||= page_number
      ink_prose node.text, hyphenate: true, normalize_line_height: true
      if page_number == first
        page.tare_content_stream
        orphaned = stop_if_first_page_empty { traverse node }
      else
        orphaned = true
      end
    ensure
      pop_scratch doc
    end
    advance_page if orphaned && !at_page_top?
  end
end

Asciidoctor::PDF::Converter.prepend AdocentParagraphHeaders
