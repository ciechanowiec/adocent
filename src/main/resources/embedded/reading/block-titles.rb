# Retain the parser's own source title; authored attributes cannot supply this evidence.
class AdocentBlockTitles < Asciidoctor::Extensions::Treeprocessor
  def process(document)
    slot = 'adocent-title-source'
    document.find_by(traverse_documents: true).each do |node|
      node.set_attr slot, nil
      title = node.instance_variable_get :@title
      next if title.nil?

      node.set_attr slot, Java::EuCiechanowiecAdocentDocumentTree::NativeTitle.new(title)
    end
    document
  end
end
