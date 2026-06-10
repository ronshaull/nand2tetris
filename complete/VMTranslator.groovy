class VMTranslator {

    static void main(String[] args) {
        try {
            //first we validate arguments for this part are
            validateArgs(args)
            // internet command to use File and not Path (simpler then Path).
            File inputPath = new File(args[0])
            List<File> vmFiles = collectVmFiles(inputPath)

            if (vmFiles.isEmpty()) {
                println "No .vm files found in '${inputPath.path}'"
                return
            }

            File outputFile = determineOutputFile(inputPath)
            println "Output ASM file: ${outputFile.path}"

            // Use ONE CodeWriter for all files
            CodeWriter codeWriter = new CodeWriter(outputFile)
            // THE BOOTSTRAP: Must be the very first thing in the .asm file
            codeWriter.writeInit()
            /**
             * this is groovy cool syntax, each() function takes one param,
             * of type closure (similar to lambda but bit more powerful)
             * and operate on each element in the list.
             * also, since it is the only (or last) param, we can skip the ()
             * and just write it next to it for readability
             */
            vmFiles.each { File vmFile ->
                try {
                    processFile(vmFile, codeWriter) //there is a reason for not making it an attribute.
                } catch (Exception e) {
                    println "Error processing file '${vmFile.path}': ${e.message}"
                    e.printStackTrace()
                }
            }

            codeWriter.close()
            println "Translation completed successfully."

        } catch (Exception e) {
            println "VMTranslator failed: ${e.message}"
            e.printStackTrace()
        }
    }
    /**
     * this function makes sure we get singel path to eitther *.vm file or directory containing several *.vm files.
     * @param args list of arguments got from the cmd.
     */
    private static void validateArgs(String[] args) {
        if (args.length != 1) {
            throw new IllegalArgumentException("Usage: groovy VMTranslator.groovy <input path>")
        }
        File input = new File(args[0])
        if (!input.exists()) {
            throw new FileNotFoundException("Input path does not exist: ${input.path}")
        }
    }
    /**
     * this function first checks if given path is a singel file, and if so if its a .vm file, otherwise exception.
     * if not, and it is a directory,
     * @param input
     * @return
     */
    private static List<File> collectVmFiles(File input) {
        if (input.isFile()) {
            if (!input.name.endsWith(".vm")) {
                throw new IllegalArgumentException("Input file must have .vm extension: ${input.path}")
            }
            return [input] //list comprehension like python
        } else if (input.isDirectory()) {
            /** it is saved for lambda singel param, and findall() is a GDK function added to File,
             listFiles is standard JDK, but the ability to call findAll on the return value is GDK.
             (array is primitive and does not have findAll*/
            return input.listFiles().findAll { it.name.endsWith(".vm") } as List<File>
        } else {
            throw new IllegalArgumentException("Input path is neither a file nor a directory: ${input.path}")
        }
    }
    /**
     * simple method to create teh output file, with correct name.
     * @param input
     * @return File object representing the output file.
     */
    private static File determineOutputFile(File input) {
        if (input.isFile()) {
            return new File(input.parentFile, input.name.replace(".vm", ".asm"))
        }
        else {
            // directory: output file has same name as directory
            return new File(input, input.name + ".asm")
        }
    }
    /**
     * the actual function that uses the parser and the codeWriter to understand the command we deal with
     * and then to translate it to asm using the codewriter writing logics functions.
     * @param vmFile
     * @param codeWriter
     */
    private static void processFile(File vmFile, CodeWriter codeWriter) {
        println "Processing file: ${vmFile.path}"
        Parser parser = new Parser(vmFile)
        // Set the filename for static variable scoping (e.g., File.5)
        codeWriter.setFileName(vmFile.name.replace(".vm", ""))

        while (parser.hasMoreCommands()) {
            parser.advance()
            CommandType type = parser.commandType()

            switch (type) {
                case CommandType.C_ARITHMETIC:
                    codeWriter.writeArithmetic(parser.arg1())
                    break
                case CommandType.C_PUSH:
                case CommandType.C_POP:
                    codeWriter.writePushPop(type, parser.arg1(), parser.arg2())
                    break
                case CommandType.C_LABEL:
                    codeWriter.writeLabel(parser.arg1())
                    break
                case CommandType.C_GOTO:
                    codeWriter.writeGoto(parser.arg1())
                    break
                case CommandType.C_IF:
                    // Use writeIfGoTo to match your CodeWriter method name
                    codeWriter.writeIfGoTo(parser.arg1())
                    break
                case CommandType.C_FUNCTION:
                    codeWriter.writeFunction(parser.arg1(), parser.arg2())
                    break
                case CommandType.C_CALL:
                    codeWriter.writeCall(parser.arg1(), parser.arg2())
                    break
                case CommandType.C_RETURN:
                    codeWriter.writeReturn()
                    break
            }
        }
    }
}
