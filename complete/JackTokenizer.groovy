class JackTokenizer {
    private String content
    private List<Map<String, String>> tokens = []
    private int currentIndex = -1

    // region Ctor
    JackTokenizer(File jackfile){
        //open the file, and get ready to read it.
        if(!jackfile.exists() || !jackfile.name.endsWith(".jack")){
            throw new FileNotFoundException("jack file was not found or wrong extension: ${jackfile.path}")
        }
        try{

            content=jackfile.text
            //remove comment over several lines.
            //notice we use "?" to be non-greedy, catching the shortest match.
            content = content.replaceAll(/\/\*[\s\S]*?\*\//, " ")
            //remove inline comments.
            content = content.replaceAll(/\/\/.*/, "")

            //tokenize the clean content
            tokenize(content)

        }catch (IOException e){
            throw new IOException("Error reading file ${jackfile.path} : ${e.message}")
        }

    }
    //endregion
    //region Tokenize function
    private void tokenize(String content){
        String remaining = content.trim()

        while (remaining.length() > 0) {
            boolean matched = false
            //its not very efficient but it works! we try every pattern one buy one.
            for (entry in Patterns.PATTERNS) {
                // The =~ operator creates a java.util.regex.Matcher object
                def matcher = (remaining =~ entry.value)
                if (matcher.find()) { //if we matched a pattern
                    //we check if its a string const type if so we take group capturing no. 1 which is the txt itself.
                    String value = (entry.key == "STRING_CONST") ? matcher.group(1) : matcher.group(0)
                    tokens << [type: entry.key, value: value]

                    // 'Chop' the matched part off. matcher.end() gives the index after the match.
                    // We trim() again to remove any whitespace before the next token.
                    remaining = remaining.substring(matcher.end()).trim()
                    matched = true

                    // Break the inner for loop, we found the token, now start over for the next one
                    break
                }
            }
            if (!matched) {
                // .take is a groovy method to return first n chars from a string.
                throw new Exception("Lexical Error: Unexpected character sequence at: " + remaining.take(15))
            }
        }

    }
    //endregion
    //region API functions for parser
    void advance() {
        if (hasMoreTokens()) {
            currentIndex++
        }
    }

    boolean hasMoreTokens() {
        return currentIndex < tokens.size() - 1
    }

    String tokenType() {
        return tokens[currentIndex].type
    }

    String symbol() {
        return tokens[currentIndex].value
    }

    int intVal(){
        if (tokens[currentIndex].type != "INT_CONST")
            throw new Exception("current token type is not INT_CONST.")
        int value = tokens[currentIndex].value.toInteger()

        // Jack Specification Check:
        // The Jack language supports non-negative integers from 0 to 32767.
        if (value < 0 || value > 32767) {
            throw new Exception("Integer constant out of range (0-32767): " + value)
        }

        return value
    }

    String stringVal() {
        if (tokens[currentIndex].type != "STRING_CONST")
            throw new Exception("current token type is not STRING_CONST.")
        return tokens[currentIndex].value
    }

    String keyWord(){
        if (tokens[currentIndex].type != "KEYWORD")
            throw new Exception("current token type is not KEYWORD.")
        return tokens[currentIndex].value.toUpperCase()
    }

    String identifier(){
        if (tokens[currentIndex].type != "IDENTIFIER")
            throw new Exception("current token type is not IDENTIFIER, token value is: ${tokens[currentIndex].value}.")
        return tokens[currentIndex].value
    }

    String valueLookAhead(){
        if (hasMoreTokens())
            return tokens[currentIndex+1].value
        else
            return ""
    }
    String typeLookAhead(){
        if (hasMoreTokens())
            return tokens[currentIndex+1].type
        else
            return ""
    }
    //endregion
}