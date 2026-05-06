//this is the parser class, as commanded its name is compilationEngine.
//mak eusre to check the book in page 247 in the pdf for the grammar.
class CompilationEngine {
    private JackTokenizer tokenizer
    private PrintWriter writer
    private int indentLevel = 0

    //region Ctor
    CompilationEngine(File input, File output) {
        this.tokenizer = new JackTokenizer(input)
        this.writer = new PrintWriter(output)

        // Start the parsing process
        try {
            if (tokenizer.hasMoreTokens()) { //we check that file is not empty, and advance to first token.
                tokenizer.advance()
                CompileClass() //first token in every jack file is always class!
            }
            writer.close()
        }catch (Exception e){
            println(e.message)
            println("compilation of ${input.name} was unsuccesfull. check file.")
            throw e
        }
    }
    //endregion
    //region compile functions
    /*
    those functions are from the book 10.3.3 page 254 in the pdf.
    their job is to handle the actual writing of the tokens WITH indentations by the structure.
     */

    void CompileClass() {

        writer.println("<class>") // The opening tag
        indentLevel++

        // write The keyword 'class'
        process("class")

        // we go by the jack structure, after keyword class should be class name identifier,
        // if not, then its a syntax error.
        if (tokenizer.tokenType() == "IDENTIFIER") {
            writeTokenXml()
            tokenizer.advance()
        } else {
            throw new Exception("Syntax Error: Expected a class name (identifier) but found ${tokenizer.tokenType()}")
        }
        // after name an opening braces.
        process("{")

        /* now we handel the variable declarations, since we dont know how many variables there are, we loop until the
        next token is not static or field.
        We stay in this loop as long as the next token is 'static' or 'field'
        also, for each varibale dec, we have a separated <ClassVarDec> token.
        */
        while (tokenizer.tokenType() == "KEYWORD" &&
                (tokenizer.keyWord() == "STATIC" || tokenizer.keyWord() == "FIELD")) {
            CompileClassVarDec()
        }

        // Handle Subroutines (constructor/function/method)
        // We stay in this loop as long as the next token starts a subroutine
        while (tokenizer.tokenType() == "KEYWORD" &&
                (tokenizer.keyWord() == "CONSTRUCTOR" || tokenizer.keyWord() == "FUNCTION" || tokenizer.keyWord() == "METHOD")) {
            CompileSubroutine()
        }

        // The closing curly brace
        process("}")

        indentLevel--
        printIndent()
        writer.println("</class>") // The closing tag
    }

    void CompileClassVarDec() {
        // first we check if there are any var declarations
        String key = tokenizer.keyWord().toLowerCase()
        if (!(key == "static" || key == "field")) {
            return //if not return.
        }
        //here means we got a field or static tokens.
        printIndent()
        writer.println("<classVarDec>") //notice that tokens that are not leafs we print with println.
        indentLevel++

        // Write 'static' or 'field'
        writeTokenXml()
        tokenizer.advance()

        // Write Type (Keyword or Identifier)
        if (tokenizer.tokenType() == "KEYWORD" || tokenizer.tokenType() == "IDENTIFIER") {
            writeTokenXml()
            tokenizer.advance()
        } else {
            throw new Exception("Expected type in var declaration,got: ${tokenizer.symbol()} ")
        }

        // Handle variable names (The Chain)
        do {
            // Handle the name
            if (tokenizer.tokenType() == "IDENTIFIER") {
                writeTokenXml()
                tokenizer.advance()
            } else {
                throw new Exception("Expected variable name, got ${tokenizer.symbol()}")
            }

            // Look ahead: is there a comma?
            if (tokenizer.symbol() == ",") {
                process(",") // write and advance
            } else {
                break // No comma? Exit the do-while
            }
        } while (true)

        // 5. Finalize the line
        process(";")

        indentLevel--
        printIndent()
        writer.println("</classVarDec>") //end the var dec tree.
    }

    void CompileSubroutine() {

        //first we check like before that the token is actually a subroutine.
        if (!(tokenizer.keyWord() in ["CONSTRUCTOR", "METHOD", "FUNCTION"]))
            throw new Exception("illegal routine declaration expected constructor/method/function got ${tokenizer.symbol()}")
        //we handle the subroutine token.
        printIndent()
        writer.println("<subroutineDec>")
        indentLevel++
        //now the ctor\function\method tokens
        writeTokenXml()
        tokenizer.advance()
        //now we handle return type
        //we must check it that way due to short circuiting, if keyword() throws an exception
        // we dont check the second part ot the condition.
        if (tokenizer.tokenType() == "KEYWORD" && tokenizer.keyWord() in ["INT", "VOID", "CHAR", "BOOLEAN"])
        {
            writeTokenXml()
            tokenizer.advance()
        } else if (tokenizer.tokenType() == "IDENTIFIER") {
            writeTokenXml()
            tokenizer.advance()
        } else {
            throw new Exception("Syntax Error: Expected a return type (void, int, etc., or a class name) it is: ${tokenizer.symbol()}")
        }
        //now function name.
        if (tokenizer.tokenType() != "IDENTIFIER")
            throw new Exception("illegal function name : ${tokenizer.symbol()}")
        else {
            writeTokenXml()
            tokenizer.advance()
        }
        //open "("
        process("(")
        //handle param list.
        /*
            notice we dont iterate in this function like in the compileClass function (that iterate through the var
            declaration, this is due to the fact that parameter list should be inside a single <parameterList> tag,
            so no need for iteration outside of the CompileParameterList() function.
             */
        CompileParameterList()
        //now ")"
        process(")")
        //now we handle subroutine body, i'v come to know the { } tokens are inside the <subroutineBody>
        CompileSubroutineBody()
        //at last we close the subroutineDec xml
        indentLevel--
        printIndent()
        writer.println("</subroutineDec>")
    }

    void CompileParameterList() {

        printIndent()
        writer.println("<parameterList>")
        indentLevel++

        if (tokenizer.symbol() != ")") {

            // first parameter
            compileType()

            writeTokenXml() // varName
            tokenizer.advance()

            // more parameters
            while (tokenizer.symbol() == ",") {
                process(",") // writes + advance

                compileType()

                writeTokenXml() // varName
                tokenizer.advance()
            }
        }

        indentLevel--
        printIndent()
        writer.println("</parameterList>")
    }
    //this is a helper for param list.
    void compileType() {
        if ((tokenizer.tokenType() == "KEYWORD" && tokenizer.symbol() in ["int","char","boolean"]) ||
                tokenizer.tokenType() == "IDENTIFIER")
        {
            writeTokenXml()
            tokenizer.advance()
        } else {
            throw new Exception("illegal type: ${tokenizer.symbol()}")
        }
    }

    void CompileSubroutineBody(){
        printIndent()
        writer.println("<subroutineBody>")
        indentLevel++
        //now opening "{"
        process("{")
        // In Jack, all 'var' lines must come before any logic.
        while (tokenizer.keyWord() == "VAR") {
            CompileVarDec()
        }
        //now handle statements
        CompileStatements()
        //now closing "}"
        process("}")
        //end
        indentLevel--
        printIndent()
        writer.println("</subroutineBody>")

    }

    void CompileVarDec() {
        printIndent()
        writer.println("<varDec>")
        indentLevel++

        //every var declaration must start with var so
        process("var")
        //then type
        if ((tokenizer.tokenType() == "KEYWORD" && tokenizer.keyWord() in ["INT", "CHAR", "BOOLEAN"])||
                tokenizer.tokenType() == "IDENTIFIER") {
            writeTokenXml()
            tokenizer.advance()
            //then name.
            do {
            if (!(tokenizer.tokenType() == "IDENTIFIER"))
                throw new Exception("illegal varibale name : ${tokenizer.symbol()}")
            else {
                writeTokenXml()
                tokenizer.advance()
                if(tokenizer.symbol()!=",")
                    break
                else
                    process(",")
            }
            }while(true)
            process(";")
        }
        indentLevel--
        printIndent()
        writer.println("</varDec>")
    }

    void CompileStatements() {
        printIndent()
        writer.println("<statements>")
        indentLevel++

        // We loop until we hit the '}' that closes the subroutine body
        while (tokenizer.symbol() != "}") {
            String key = tokenizer.keyWord()

            switch (key) {
                case "LET":    CompileLet(); break
                case "IF":     CompileIf(); break
                case "WHILE":  CompileWhile(); break
                case "DO":     CompileDo(); break
                case "RETURN": CompileReturn(); break
                default:
                    // If it's not one of these, something is wrong!
                    throw new Exception("Expected statement, got: " + key)
            }
        }

        indentLevel--
        printIndent()
        writer.println("</statements>")
    }

    void CompileLet() {
        //letStatement 'let' varName ('[' expression ']')? '=' expression ';'
        printIndent()
        writer.println("<letStatement>")
        indentLevel++

        process("let")

        // The variable name
        if (!(tokenizer.tokenType() == "IDENTIFIER"))
        {
           throw new Exception("illegal var name in let statment : ${tokenizer.symbol()}")
        }
        writeTokenXml()
        tokenizer.advance()

        // a var can have an expression (optional) inside an array braces
        if (tokenizer.symbol() == "[") {
            process("[")
            CompileExpression()
            process("]")
        }

        // must have equals sign
        process("=")

        // The right-hand side expression , that is a must expression.
        CompileExpression()

        process(";")

        indentLevel--
        printIndent()
        writer.println("</letStatement>")
    }

    void CompileDo() {
        //doStatement 'do' subroutineCall ';'
        printIndent()
        writer.println("<doStatement>")
        indentLevel++

        //first we must have a "do"
        process("do")

        /*then the function name
          here is a tricky part, function call can have 2 formats, 1. only the function name (function is
          in the same class) 2. className.function_name (if we call another class function.)
          we must address both
         */

        //we process first identifier any way.
        if (tokenizer.tokenType() == "IDENTIFIER") {
            writeTokenXml()
            tokenizer.advance()
        } else {
            throw new Exception("Expected subroutine, class, or variable name.")
        }
        //then we check for . symbol.
        if (tokenizer.symbol() == ".") {
            process(".") //if its there, we process it and move on to function name.

            // After the dot, we MUST have the subroutine name
            if (tokenizer.tokenType() == "IDENTIFIER") {
                writeTokenXml()
                tokenizer.advance()
            } else {
                throw new Exception("Expected subroutine name after '.'")
            }
        }
        //here we handle the (expr); part of the calling
        process("(")
        // parameter list handle, this is an expression
        CompileExpressionList()
        process(")")
        process(";")
        indentLevel--
        printIndent()
        writer.println("</doStatement>")
    }

    void CompileWhile() {
        //whileStatement 'while' '(' expression ')' '{' statment '}'
        printIndent()
        writer.println("<whileStatement>")
        indentLevel++

        process("while")
        process("(")
        CompileExpression()
        process(")")
        process("{")
        CompileStatements()
        process("}")

        indentLevel--
        printIndent()
        writer.println("</whileStatement>")
    }

    void CompileReturn() {
        //ReturnStatment 'return' expression? ';'
        printIndent()
        writer.println("<returnStatement>")
        indentLevel++
        process("return")
        //here we say, if its  not ';' its an expression.
        if (tokenizer.symbol() != ";") {
            CompileExpression()
        }
        process(";")
        indentLevel--
        printIndent()
        writer.println("</returnStatement>")
    }

    void CompileIf() {
        //ifStatement 'if' '(' expression ')' '{' statements '}'
        printIndent()
        writer.println("<ifStatement>")
        indentLevel++

        process("if")
        process("(")
        CompileExpression()
        process(")")
        process("{")
        CompileStatements()
        process("}")

        // Handle the optional 'else' block
        if (tokenizer.tokenType() == "KEYWORD" && tokenizer.keyWord() == "ELSE") {
            process("else")
            process("{")
            CompileStatements()
            process("}")
        }

        indentLevel--
        printIndent()
        writer.println("</ifStatement>")
    }

    void CompileExpression() {
        printIndent()
        writer.println("<expression>")
        indentLevel++
        //expression term (op term)*
        CompileTerm()

        while(tokenizer.tokenType() == "SYMBOL" && tokenizer.symbol() in ["+","-","*","/","&","|","<",">","="])
        {
            process(tokenizer.symbol())
            CompileTerm()
        }
        indentLevel--
        printIndent()
        writer.println("</expression>")
    }
    /**
     * compiling a term and expression are unique, since they can call each other recursively.
     * a term can be (by the grammar): intConst,stringConst,keywordConst,varName,varame[expr],subroutineCall
     * (expression), unaryOp.
     * we need to handle each one.
     */
    void CompileTerm(){
    //first we wrap it with the term tag
        printIndent()
        writer.println("<term>")
        indentLevel++

        String type = tokenizer.tokenType()
        switch(type){
            case "STRING_CONST":
            case "INT_CONST":
                writeTokenXml()
                tokenizer.advance()
                break
            case "KEYWORD":
                if (!(tokenizer.symbol() in ["true", "false", "null", "this"]))
                    throw new Exception("illegal term! : ${tokenizer.symbol()}")
                writeTokenXml()
                tokenizer.advance()
                break
            case "SYMBOL":
                if (tokenizer.symbol() == "(")
                    {process("(")
                    CompileExpression()
                    process(")")
                    break}
                if(tokenizer.symbol() == "-")
                {
                    process("-")
                    CompileTerm()
                    break
                }
                if(tokenizer.symbol() == "~") //jack bitwise NOT.
                {
                    process("~")
                    CompileTerm()
                    break
                }
                throw new Exception("illegal term structure. : ${tokenizer.symbol()}")
            case "IDENTIFIER":
                /*
                this is important! it can be VarName or varName[expression] or subroutine call. in sub routine call
                it can be either routingName() or class.routineName().
                so we need to determine, and pick the right route.
                 */
                String lookaheadValue=tokenizer.valueLookAhead()
                switch (lookaheadValue){
                    case "[":
                        writeTokenXml()
                        tokenizer.advance()
                        process("[")
                        CompileExpression()
                        process("]")
                        break
                    case "(":
                        writeTokenXml()
                        tokenizer.advance()
                        process("(")
                        CompileExpressionList() //for routine params
                        process(")")
                        break
                    case ".":
                        writeTokenXml()
                        tokenizer.advance()
                        process(".")
                        if (tokenizer.tokenType() != "IDENTIFIER") //for routine name.
                            throw new Exception("illegal routine name : ${tokenizer.symbol()}")
                        writeTokenXml()
                        tokenizer.advance()
                        process("(")
                        CompileExpressionList() //for routine params
                        process(")")
                        break
                    default:
                        //in case its just varName, we write it and continue.
                        writeTokenXml()
                        tokenizer.advance()
                }
        }
        indentLevel--
        printIndent()
        writer.println("</term>")
    }

    void CompileExpressionList() {
        //expressionList (expression (',' expression)*)?   meaning 0 or more expression separated by ,
        printIndent()
        writer.println("<expressionList>")
        indentLevel++

        // Check if the list is empty (is the next token a closing parenthesis?)
        if (tokenizer.symbol() != ")") {

            //Compile the first expression
            CompileExpression()

            // While there is a comma, we know another expression must follows
            while (tokenizer.symbol() == ",") {
                process(",")       // Writes <symbol> , </symbol> and advances
                CompileExpression()
            }
        }

        indentLevel--
        printIndent()
        writer.println("</expressionList>")
    }
    //endregion
    //region Helper functions
    /**
     * this function enforce the token value to be equal to expected value by context, if not raise syntax error.
     * then call writeTokenXml, then advance.
     * then return.
     * @param curr current token must be equal to curr.
     */
    private void process(String expectedValue) {
        String actual = ""

        // Look at the TYPE to get the VALUE
        if (tokenizer.tokenType() == "KEYWORD") {
            actual = tokenizer.keyWord().toLowerCase()
        } else if (tokenizer.tokenType() == "SYMBOL") {
            actual = tokenizer.symbol()
        } else {
            // If we were expecting a specific keyword/symbol but got an identifier
            throw new Exception("Syntax Error: Expected '${expectedValue}' but got a ${tokenizer.tokenType()}")
        }

        // Now compare the VALUE
        if (actual == expectedValue) {
            //if its equal then its good and we can write it to xml file.
            writeTokenXml()
            if (tokenizer.hasMoreTokens()) { //then we advance and return.
                tokenizer.advance()
            }
        } else {
            throw new Exception("Syntax Error: Expected '${expectedValue}' but found '${actual}'")
        }
    }
    /**
     * this function writes the token to the xxx.xml output file, notice we use printIndent() before we write the token.
     */
    private void writeTokenXml() {
        String type = tokenizer.tokenType()
        String tag = ""
        String value = ""

        switch (type) {
            case "KEYWORD": tag = "keyword"; value = tokenizer.keyWord().toLowerCase(); break
            case "SYMBOL": tag = "symbol"; value = XmlUtils.escape(tokenizer.symbol()); break
            case "IDENTIFIER": tag = "identifier"; value = tokenizer.identifier(); break
            case "INT_CONST": tag = "integerConstant"; value = tokenizer.intVal().toString(); break
            case "STRING_CONST": tag = "stringConstant"; value = tokenizer.stringVal(); break
        }

        printIndent() // Indent the line
        writer.println("<${tag}> ${value} </${tag}>")
    }
    /**
     * this function helps us with the indentations, printing it just before we write each new token.
     */
    private void printIndent() {
        // Multiplying a string by an integer is a nice Groovy shortcut
        writer.print("  " * indentLevel)
    }
    //endregion
}