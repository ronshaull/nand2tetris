class JackAnalyzer {

    static void main(String[] args) {
        try {
            File inputPath = validateArgs(args)
            List<File> jackFiles = collectJackFiles(inputPath)

            if (jackFiles.isEmpty()) {
                println "No .jack files found in '${inputPath.path}'"
                return
            }

            /**
             * Unlike VMTranslator, we don't have a single CodeWriter here.
             * Each .jack file produces its own independent .xml file.
             */
            boolean hadError = false

            jackFiles.each { File jackFile ->
                try {
                    processFile(jackFile)
                } catch (Exception e) {
                    println "Error analyzing file '${jackFile.path}': ${e.message}"
                    hadError = true
                }
            }

            if (hadError) {
                println "Analysis finished with errors."
            } else {
                println "Analysis completed successfully."
            }
        } catch (Exception e) {
            println("An error occurred: ${e.message}")
        }
    }

    private static File validateArgs(String[] args) {
        if (args.length != 1) {
            throw new IllegalArgumentException("Wrong number of arguments>")
        }
        File input = new File(args[0])
        if (!input.exists()) {
            throw new FileNotFoundException("Input path does not exist: ${input.path}")
        }
        return input
    }

    private static List<File> collectJackFiles(File input) {
        if (input.isFile()) {
            if (!input.name.endsWith(".jack")) {
                throw new IllegalArgumentException("Input file must have .jack extension: ${input.path}")
            }
            return [input]
        } else if (input.isDirectory()) {
            return input.listFiles().findAll { it.name.endsWith(".jack") } as List<File>
        } else {
            throw new IllegalArgumentException("Input path is neither a file nor a directory: ${input.path}")
        }
    }

    /**
     * This replaces 'processFile' from your VMTranslator.
     * It handles the setup for a single Jack file and its specific XML output.
     */
    private static void processFile(File jackFile) {
        // Create output file: MyClass.jack -> MyClass.xml
        File outputFile = new File(jackFile.parentFile, jackFile.name.replace(".jack", "My.xml"))
        println "Analyzing: ${jackFile.name} -> ${outputFile.name}"

        /**
         * Your CompilationEngine already handles the Tokenizer and the Writing logic.
         * Simply initializing it triggers the recursive descent (CompileClass).
         */
        new CompilationEngine(jackFile, outputFile)
    }
}