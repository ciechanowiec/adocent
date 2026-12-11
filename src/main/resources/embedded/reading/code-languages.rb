# Membership evidence comes from the selected native adapter, never authored attributes.
class AdocentCodeLanguages < Asciidoctor::Extensions::Treeprocessor
  def process(document)
    slot = 'adocent-language-support'
    document.find_by(context: :listing, traverse_documents: true).each do |node|
      node.set_attr slot, nil
      next unless node.style == 'source'

      adapter = node.document.syntax_highlighter
      next unless adapter && adapter.name == 'coderay'
      next unless adapter.instance_of?(Asciidoctor::SyntaxHighlighter::CodeRayAdapter)
      next unless adapter.highlight?
      next unless CodeRay::VERSION == '1.1.3'

      language = node.attr 'language', nil, false
      next if language.nil? || language.strip.empty?

      fact = Java::EuCiechanowiecAdocentFactsParse::LanguageSupport.new(language, adapter.name, supported?(language))
      node.set_attr slot, fact
    end
    document
  end

  def supported?(language)
    scanner = begin
      CodeRay::Scanners[language.to_sym]
    rescue ArgumentError, CodeRay::PluginHost::PluginNotFound
      return false
    end
    return true unless scanner.plugin_id == :text

    registry = CodeRay::Scanners.plugin_hash
    return true if registry.key? language

    # A successful missing-key lookup used CodeRay's lowercase plugin-file path.
    # An alias alone cannot turn a missing file's default-text fallback into support.
    canonical = language.downcase
    CodeRay::Scanners.list.map(&:to_s).include?(canonical) && registry.fetch(canonical, nil).equal?(scanner)
  end
end
