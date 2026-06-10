import java.io.File
import java.io.PrintWriter
import XmlUtils
import JackTokenizer

class TokenizerTest {

    static void main(String[] args) {
        if (args.length != 1) {
            println "Wrong number of args."
            return
        }

        File input = new File(args[0])
        List<File> files = []

        if (input.isFile() && input.name.endsWith(".jack")) {
            files << input
        }
        else if (input.isDirectory()) {
            files = input.listFiles().findAll { it.name.endsWith(".jack") }
        }

        files.each { file ->
            String outPath = file.absolutePath.replaceAll(/\.jack$/, "T_mine.xml")
            processTokenizerOnly(file, new File(outPath))
        }

        println "Tokenization complete. Check for T_mine.xml files."
    }

    private static void processTokenizerOnly(File jackFile, File xmlFile) {
        JackTokenizer tokenizer = new JackTokenizer(jackFile)
        PrintWriter writer = new PrintWriter(xmlFile)

        writer.println("<tokens>")

        while (tokenizer.hasMoreTokens()) {
            tokenizer.advance()

            String type = tokenizer.tokenType()
            String tag = ""
            String value = ""

            // Map the types to the XML tags used in XXXT.xml files
            switch (type) {
                case "KEYWORD":
                    tag = "keyword"
                    value = tokenizer.keyWord().toLowerCase()
                    break
                case "SYMBOL":
                    tag = "symbol"
                    // Use your escape utility for <, >, &, etc.
                    value = XmlUtils.escape(tokenizer.symbol())
                    break
                case "IDENTIFIER":
                    tag = "identifier"
                    value = tokenizer.identifier()
                    break
                case "INT_CONST":

                    tag = "integerConstant"
                    value = tokenizer.intVal().toString()
                    break
                case "STRING_CONST":
                    tag = "stringConstant"
                    value = tokenizer.stringVal()
                    break
            }

            writer.println("    <${tag}> ${value} </${tag}>")
        }

        writer.println("</tokens>")
        writer.close()
    }
}