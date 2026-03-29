class Parser {

    private List<String> lines
    private int currentIndex = -1
    private String currentCommand

    Parser(File vmFile) {
        if (!vmFile.exists() || !vmFile.name.endsWith(".vm")) {
            throw new FileNotFoundException("VM file not found or wrong extension: ${vmFile.path}")
        }

        try {
            // Read lines, remove comments and empty lines
            lines = vmFile.readLines()
                    .collect { it.split("//")[0].trim() } // remove inline comments
                    .findAll { it }                         // remove empty lines
        } catch (IOException e) {
            throw new IOException("Error reading file '${vmFile.path}': ${e.message}", e)
        }

        if (lines.isEmpty()) {
            throw new IllegalArgumentException("VM file '${vmFile.path}' is empty or only comments")
        }
    }
    /**
     * checks if we got more lines in the file to read.
     * @return True if we do, False otherwise.
     */
    boolean hasMoreCommands() {
        return currentIndex + 1 < lines.size()
    }
    /**
     * move on to read the next line of code in the *.vm file.
     * making sure we do not exceed the file size.
     */
    void advance() {
        if (!hasMoreCommands()) {
            throw new NoSuchElementException("No more commands to advance")
        }
        currentIndex++
        currentCommand = lines[currentIndex]
    }
    /**
     * function determine the command (in vm) type, after that we can operate accordingly
     * since each command is structured differently.
     * @return enum type, of the command type.
     */
    CommandType commandType() {
        //ensure we have a command to process
        if (!currentCommand || currentCommand.trim().isEmpty()) {
            throw new IllegalStateException("No current command to determine type. Did you call advance()?")
        }


        /** tokenize() is like split, but automatically ignore white spaces,
         *  just another way to split txt, also it returns List<string> and not String[]
         */
        String mnemonic = currentCommand.tokenize()[0]

        // 3. Look up the type in your new Dictionary
        CommandType type = CommandDictionary.COMMAND_MAP[mnemonic]

        // 4. Handle unknown commands gracefully
        if (type == null) {
            throw new IllegalArgumentException("Unknown VM command: '$mnemonic' in line: $currentCommand")
        }

        return type
    }
    //================================
    // arg1 and arg2 are used by the code writer, according to the command type.
    //================================
    /**
     * Returns arg1 of the current command
     * For arithmetic commands, returns the command itself (e.g., "add")
     * For push/pop, returns the segment (e.g., "local")
     */
    String arg1() {
        def type = commandType()
        /**
         * notice that just like python we can determine or not the type of an object, if not it will
         * be determine in runtime, if it is we can get write time type mismatch error.
         * just like python.
         */
        def parts = currentCommand.split("\\s+") as List// the reggex is to ignoring white space between command pars

        switch (type) {
            case CommandType.C_ARITHMETIC:
                return parts[0] // e.g., "add", "sub", "neg"
            case CommandType.C_PUSH:
            case CommandType.C_POP:
                if (parts.size() < 2) throw new IllegalStateException("Missing argument1 in command: '${currentCommand}'")
                return parts[1]
            default:
                throw new IllegalStateException("Unknown command type '${type}'")
        }
    }

    /**
     * Returns arg2 of the current command
     * Only valid for push/pop
     */
    int arg2() {
        def type = commandType()
        if (!(type in [CommandType.C_PUSH, CommandType.C_POP])) {
            throw new IllegalStateException("arg2 is only valid for push/pop commands, not '${type}'")
        }

        def parts = currentCommand.split("\\s+") as List
        if (parts.size() < 3) throw new IllegalStateException("Missing argument2 in command: '${currentCommand}'")

        try {
            return parts[2] as int
        } catch (NumberFormatException e) {
            throw new NumberFormatException("arg2 is not a number in command: '${currentCommand}'")
        }
    }
}