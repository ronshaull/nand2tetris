/**
 * JackCompiler.groovy
 * Full compiler: .jack → .vm, then passes output to VMTranslator.
 */
class JackCompiler {

    static void main(String[] args) {
        try {
            File inputPath = validateArgs(args)
            List<File> jackFiles = collectJackFiles(inputPath)

            if (jackFiles.isEmpty()) {
                println "No .jack files found in '${inputPath.path}'"
                return
            }

            boolean hadError = false

            jackFiles.each { File jackFile ->
                try {
                    processFile(jackFile)
                } catch (Exception e) {
                    println "Error compiling file '${jackFile.path}': ${e.message}"
                    hadError = true
                }
            }

            if (hadError) {
                println "Compilation finished with errors."
                return
            }

            println "Compilation completed successfully."

            // pass compiled output to VMTranslator
            File vmInput = inputPath.isDirectory() ? inputPath : inputPath.parentFile
            println "Running VMTranslator on: ${vmInput.path}"
            VMTranslator.main([vmInput.path] as String[])

        } catch (Exception e) {
            println "An error occurred: ${e.message}"
        }
    }

    private static File validateArgs(String[] args) {
        if (args.length != 1) {
            throw new IllegalArgumentException("Wrong number of arguments")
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

    private static void processFile(File jackFile) {
        File outputFile = new File(jackFile.parentFile, jackFile.name.replace(".jack", ".vm"))
        println "Compiling: ${jackFile.name} -> ${outputFile.name}"
        new CompilationEngine(jackFile, outputFile)
    }
}