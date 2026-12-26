# The PDF converter goes on without a picture it cannot draw: it puts the alternative text of the picture
# in its place, or nothing at all, and says so in its log, which a conversion does not show. Each picture
# it goes on without is named here to the object the conversion hands over in the
# adocent-undrawn-pictures attribute, which refuses the conversion once the converter has ended.
#
# Nothing is raised from here, because the converter catches what is raised while it draws a picture. A
# picture is named by the path it was read from, and by an empty text when it was written into the
# document as data. An admonition or an inline icon whose picture is missing is not named: the converter
# falls back to the label of the icon, which says the same as its picture.
module AdocentUndrawnPictures
  ATTRIBUTE = 'adocent-undrawn-pictures'
  FAILED = /\Acould not embed [^:]*: (.+?); /m

  def self.named path
    doc = AdocentConvertedDocument.current
    told = doc && (doc.attr ATTRIBUTE)
    told.accept path.to_s if told
  end

  # Block images and the logo of the title page. The converter comes here for a picture it did not find, one
  # of a format it does not draw, and one that failed while it was drawn.
  def on_image_error reason, node, target, opts
    AdocentUndrawnPictures.named adocent_picture_path node, target, (opts.fetch :relative_to_imagesdir, true)
    super
  end

  # An inline image is found here and drawn later, so a picture that isn't there, or is of a format the
  # converter does not draw, is told apart here. One that fails as it is drawn is told apart below.
  def convert_inline_image node
    unless node.type == 'icon'
      target, format = (node.extend ::Asciidoctor::Image).target_and_format
      path = adocent_picture_path node, target, true
      AdocentUndrawnPictures.named path if format == 'gif' || !(path.empty? || (::File.readable? path))
    end
    super
  end

  # The backgrounds of the pages and the covers. The converter answers with nothing both when none was asked
  # for and when the one asked for is not there, and only the second has resolved a path on the way.
  def resolve_background_image doc, theme, key, opts = {}
    @adocent_resolved_picture = nil
    resolved = super
    AdocentUndrawnPictures.named @adocent_resolved_picture if resolved.nil? && @adocent_resolved_picture
    resolved
  end

  def resolve_image_path node, image_path, image_format, relative_to = true
    @adocent_resolved_picture = super
  end

  # A picture that fails while it is drawn as a cover, a background, an icon or a part of a header or a
  # footer is caught by the converter where it is drawn, and the only trace of it is this message, which
  # names the file between a colon and a semicolon.
  def log severity, message = nil, &block
    AdocentUndrawnPictures.named $1 if message.to_s =~ FAILED
    super
  end

  # A front cover that failed leaves the page it was meant for behind, opened without the measures every page
  # of a document with floating footnotes needs, so the document goes on from a page of its own.
  def ink_cover_page doc, face
    super
    start_new_page if @adocent_layout && page_number > 0 && !(@adocent_geometry.key? page_number)
  end

  private

  def adocent_picture_path node, target, relative_to
    return '' if ::Asciidoctor::Image::Base64Encoded === target
    (resolve_image_path node, target, nil, relative_to) || target
  end
end

Asciidoctor::PDF::Converter.prepend AdocentUndrawnPictures

# The pictures of a run of text are read as the run is laid out. A picture that was read leaves its object
# in its fragment, and one that could not be read leaves an empty place there. A dry run used to measure
# content empties the place of every picture, so only the real one tells the two apart.
module AdocentUndrawnInlinePictures
  def arrange_images fragments
    pictures = fragments.select { |fragment| (fragment.key? :image_path) && !(fragment.key? :image_obj) }
    super
    return if @document.scratch?
    pictures.each do |fragment|
      next unless (fragment.key? :image_obj) && fragment[:image_obj].nil?
      written = (@document.instance_variable_get :@tmp_files)&.value? fragment[:image_path]
      AdocentUndrawnPictures.named written ? '' : fragment[:image_path]
    end
  end
end

Prawn::Text::Formatted::Box.prepend AdocentUndrawnInlinePictures
