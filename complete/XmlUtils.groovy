class XmlUtils {
    // Map of Jack symbols to their XML-safe equivalents
    static final Map<String, String> ESCAPE_MAP = [
            '<': '&lt;',
            '>': '&gt;',
            '&': '&amp;',
            '"': '&quot;'
    ]

    static String escape(String symbol) {
        // If the symbol is in our map, return the escaped version.
        // Otherwise, return the symbol as-is.
        return ESCAPE_MAP.getOrDefault(symbol, symbol)
    }
}
