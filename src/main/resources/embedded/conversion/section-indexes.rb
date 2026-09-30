# A tree transformation can remove sections after their numbers were assigned. The Java tree API
# exposes no reindex operation, so the native processor restores consecutive numbers before rendering.
class AdocentSectionIndexes < Asciidoctor::Extensions::TreeProcessor
  def process(document)
    document.reindex_sections
    document
  end
end
