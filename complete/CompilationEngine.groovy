//this is the parser class, as commanded its name is compilationEngine.
//mak eusre to check the book in page 247 in the pdf for the grammar.
class CompilationEngine {
    private JackTokenizer tokenizer
    private PrintWriter writer
    private String currentClass = ""
    private String currentFunc = ""
    private int currClassFields = 0
    int labelCounter = 0
    //region Ctor
    CompilationEngine(File input, File output) {
        this.tokenizer = new JackTokenizer(input)
        this.writer = new PrintWriter(output)

        // Start the parsing process
        try {
            if (tokenizer.hasMoreTokens()) { //we check that file is not empty, and advance to first token.
                tokenizer.advance()
                SymbolTable.startClass()
                CompileClass() //first token in every jack file is always class!
            }
            writer.close()
        } catch (Exception e) {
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
        currClassFields = 0
        currentClass = ""
        // we used to write the class token and change indentation, no need for that!!

        // we only check that file start with class, and move on.
        process("class")

        // we go by the jack structure, after keyword class should be class name identifier,
        // if not, then its a syntax error.
        if (tokenizer.tokenType() == "IDENTIFIER") {
            this.currentClass = tokenizer.symbol()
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
        // that's it!! we compiled a class here!
    }

    void CompileClassVarDec() {
        // first we check if there are any var declarations
        String keyword = tokenizer.keyWord()
        if (!(keyword == "STATIC" || keyword == "FIELD")) {
            return //if not return.
        }
        //here means we got a field or static tokens.
        process(keyword.toLowerCase())

        SymbolTable.Kind kind = SymbolTable.Kind.valueOf(keyword)

        //now for type it should be a keyword or identifier (class type)
        if (!(tokenizer.tokenType() == "KEYWORD" && tokenizer.keyWord() in ["INT", "VOID", "CHAR", "BOOLEAN"])
                && !(tokenizer.tokenType() == "IDENTIFIER")) //if its not primitive and not class type.
            throw new Exception("Expected ${keyword} type, and got ${tokenizer.symbol()}")

        String type = tokenizer.symbol()//type is legal.
        tokenizer.advance()

        // Handle variable names (The Chain)
        List<String> names = []
        do {
            // Handle the name
            if (tokenizer.tokenType() == "IDENTIFIER") {
                names << tokenizer.symbol()
                tokenizer.advance()
            } else {
                throw new Exception("Expected variable name, got ${tokenizer.symbol()}")
            }

            // Look ahead: is there a comma?
            if (tokenizer.symbol() == ",") {
                process(",") //check and advance.
            } else {
                break // No comma? Exit the do-while
            }
        } while (true)
        // here we got a list of names all of them are the same kind, and same type, we update symbol table.
        names.each { name ->
            SymbolTable.define(name, type, kind)
        }

        // we accumulate the number of vars of each class into currClassFields, but only for variables not statics.
        if (kind == SymbolTable.Kind.FIELD) {
            currClassFields += names.size()
        }
        // Finalize the line
        process(";")
    }

    void CompileSubroutine() {
        // we reset the subroutine table!
        SymbolTable.startSubroutine()
        // we also reset label counter
        this.labelCounter = 0
        String function_type = tokenizer.keyWord()
        //first we check like before that the token is actually a subroutine.
        if (!(function_type in ["CONSTRUCTOR", "METHOD", "FUNCTION"]))
            throw new Exception("illegal routine declaration expected constructor/method/function got ${tokenizer.symbol()}")

        if (function_type == "METHOD") // in case its a method it has first arg as this!
        {
            SymbolTable.define("this", this.currentClass, SymbolTable.Kind.ARG)
        }
        //we can just advance if token is one of the above.
        tokenizer.advance()

        //now we handle return type
        //we must check it that way due to short circuiting, if keyword() throws an exception
        // we dont check the second part ot the condition.
        if (!(tokenizer.tokenType() == "KEYWORD" && tokenizer.keyWord() in ["INT", "VOID", "CHAR", "BOOLEAN"]) &&
                !(tokenizer.tokenType() == "IDENTIFIER")) {
            throw new Exception("Syntax Error: Expected a return type (void, int, etc., or a class name) it is: ${tokenizer.symbol()}")
        }
        tokenizer.advance()

        //now function name.
        this.currentFunc = tokenizer.identifier()
        tokenizer.advance()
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
        CompileSubroutineBody(function_type)
    }

    void CompileParameterList() {
        //no vm code is generated only updating the subroutine symbol table.

        if (tokenizer.symbol() != ")") {

            // first parameter
            String type = compileType()
            tokenizer.advance()
            //now param name
            if (tokenizer.tokenType() != "IDENTIFIER")
                throw new Exception("illegal param name: ${tokenizer.symbol()}")
            SymbolTable.define(tokenizer.symbol(), type, SymbolTable.Kind.ARG)
            tokenizer.advance()

            // more parameters?
            while (tokenizer.symbol() == ",") {
                process(",") // writes + advance
                type = compileType()
                tokenizer.advance()
                if (tokenizer.tokenType() != "IDENTIFIER")
                    throw new Exception("illegal param name: ${tokenizer.symbol()}")
                SymbolTable.define(tokenizer.symbol(), type, SymbolTable.Kind.ARG)
                tokenizer.advance()
            }
        }

    }
    /**
     * this a helper for param list, we just check for legal param type and return it.
     * exception if not legal.
     * @return
     */
    String compileType() {
        if ((tokenizer.tokenType() == "KEYWORD" && tokenizer.symbol() in ["int", "char", "boolean"]) ||
                tokenizer.tokenType() == "IDENTIFIER") {
            return tokenizer.symbol()
        } else {
            throw new Exception("illegal param type: ${tokenizer.symbol()}")
        }
    }

    void CompileSubroutineBody(String function_type) {
        //now opening "{"
        process("{")
        // In Jack, all 'var' lines must come before any logic.
        while (tokenizer.tokenType() == "KEYWORD" && tokenizer.keyWord() == "VAR") {
            CompileVarDec()
        }
        //here we can actually write some VM code, for declaration of the function.
        writer.println("function ${this.currentClass}.${this.currentFunc} ${SymbolTable.varCountFunc(SymbolTable.Kind.VAR)}")

        //we have to check for the type of function, if its a Ctor we need to allocate memory for the instance.
        if (function_type == "CONSTRUCTOR") {
            writer.println("push constant ${currClassFields}")
            writer.println("call Memory.alloc 1")
            writer.println("pop pointer 0")
        }
        if (function_type == "METHOD") {
            writer.println("push argument 0\n" +
                    "pop pointer 0") // we anchor first argument to this pointer
        }
        //now handle statements
        CompileStatements()
        //now closing "}"
        process("}")
    }

    void CompileVarDec() {
        //every var declaration must start with var so
        process("var")
        //then type
        String type = compileType()
        tokenizer.advance()
        //then name.
        do {
            if (!(tokenizer.tokenType() == "IDENTIFIER"))
                throw new Exception("illegal varibale name : ${tokenizer.symbol()}")
            else {
                SymbolTable.define(tokenizer.symbol(), type, SymbolTable.Kind.VAR)
                tokenizer.advance()
                if (tokenizer.symbol() != ",")
                    break
                else
                    process(",")
            }
        } while (true)
        process(";")
    }

    void CompileStatements() {
        // We loop until we hit the '}' that closes the subroutine body
        while (tokenizer.symbol() != "}") {
            String key = tokenizer.keyWord()

            switch (key) {
                case "LET": CompileLet(); break
                case "IF": CompileIf(); break
                case "WHILE": CompileWhile(); break
                case "DO": CompileDo(); break
                case "RETURN": CompileReturn(); break
                default:
                    // If it's not one of these, something is wrong!
                    throw new Exception("Expected statement, got: " + key)
            }
        }
    }

    void CompileLet() {
        /**
         * in complete compiler order of operations in let statement is different between regular variable
         * and array, in regular variable, we first calculate the right hand and then pop into the variable.
         * in array. we first calculate the array base + index, save it in that, and then calculate right hand and then
         * pop into that 0
         */
        //letStatement 'let' varName ('[' expression ']')? '=' expression ';'
        process("let")
        //here we need to check symbol table we collect varibale name, kind
        String name = tokenizer.identifier() //this will make sure it is identifier, and return the symbol.
        List<Object> result = SymbolTable.resolve(name)
        if (result == null)
            throw new Exception("varible not found: ${name}")
        tokenizer.advance()
        //in case it is an array
        if (tokenizer.symbol() == "[") {
            process("[")
            // push array base to stack
            writer.println("push ${SymbolTable.translate[result[SymbolTable.KIND]]} ${result[SymbolTable.INDEX]}")
            // evaluate index, we do it by compile the expression, which leave the index on top of the stack.
            CompileExpression()
            process("]")
            //add base+index
            writer.println("add")
            // must have equals sign
            process("=")
            //evaluate right hand side
            CompileExpression()
            //now we write the right hand side into the base+index
            writer.println("pop temp 0") //save right hand side temoporarly
            writer.println("pop pointer 1") //pop base+index into that
            writer.println("push temp 0") //push RHS into stack
            writer.println("pop that 0") //write it into place!
            process(";")
        } else {
            // must have equals sign
            process("=")

            // The right-hand side expression , that is a must expression.
            CompileExpression()
            //now write it into place, expression value here is on top of the stack.
            writer.println("pop ${SymbolTable.translate[result[SymbolTable.KIND]]} ${result[SymbolTable.INDEX]}")
            process(";")
        }
    }

    void CompileDo() {
        //doStatement 'do' subroutineCall ';

        //first we must have a "do"
        process("do")

        /*then the function name
          here is a tricky part, function call can have 2 formats, 1. only the function name (function is
          in the same class) 2. className.function_name (if we call another class function.)
          or obj.func_name
          we must address both
          NOTICE: in case of function name, or varName.function_name, we  need nARGS+1!!
         */

        //we process first identifier any way.
        String name = tokenizer.identifier() //returns the symbol if identifier else error.
        tokenizer.advance()
        //then we check for . symbol.
        if (tokenizer.symbol() == ".") {
            process(".") //if its there, we process it and move on to function name.

            // After the dot, we MUST have the subroutine name
            if (tokenizer.tokenType() == "IDENTIFIER") {
                String subroutineName = tokenizer.symbol()
                tokenizer.advance()
                //we need to check if name is class name or varname.
                if (SymbolTable.resolve(name) == null)//no entry in table, its className
                {
                    //here we handle the (expr); part of the calling
                    process("(")
                    // parameter list handle, this is an expression
                    int nARGS = CompileExpressionList()  // this will push all args to stack.
                    process(")")
                    writer.println("call ${name}.${subroutineName} ${nARGS}")
                    writer.println("pop temp 0") //do always discard of return value!
                    process(";")
                    return
                } else {
                    // obj.method()
                    List<Object> result = SymbolTable.resolve(name)
                    //push this as first arg.
                    writer.println("push ${SymbolTable.translate[result[SymbolTable.KIND]]} ${result[SymbolTable.INDEX]}")
                    process("(")
                    int nARGS = CompileExpressionList()
                    process(")")
                    process(";")
                    writer.println("call ${result[SymbolTable.TYPE]}.${subroutineName} ${nARGS + 1}")
                    writer.println("pop temp 0")
                    return
                }
            } else {
                throw new Exception("Expected subroutine name after '.'")
            }
        }
        //in case there is no . its a local function, we call it with current class name.
        process("(")
        writer.println("push pointer 0") //we push this
        // parameter list handle, this is an expression
        int nARGS = CompileExpressionList()
        process(")")
        writer.println("call ${this.currentClass}.${name} ${nARGS + 1}")
        writer.println("pop temp 0") //discard of return value.
        process(";")
    }

    void CompileWhile() {
        //whileStatement 'while' '(' expression ')' '{' statment '}'

        process("while")
        writer.println("label ${this.currentClass}.${this.currentFunc}\$while_start.${this.labelCounter}")
        process("(")
        CompileExpression()
        writer.println("not")
        process(")")
        writer.println("if-goto ${this.currentClass}.${this.currentFunc}\$while_end.${this.labelCounter}")
        //fall through if condition is true!
        process("{")
        CompileStatements()
        process("}")
        //jump back to top of the while statement
        writer.println("goto ${this.currentClass}.${this.currentFunc}\$while_start.${this.labelCounter}")
        writer.println("label ${this.currentClass}.${this.currentFunc}\$while_end.${this.labelCounter}")
        this.labelCounter++ //increment for next use.
    }

    void CompileReturn() {
        //ReturnStatment 'return' expression? ';'
        process("return")
        //here we say, if its  not ';' its an expression.
        if (tokenizer.symbol() != ";") {
            CompileExpression()
        }
        else
            writer.println("push constant 0") //void case we return 0
        writer.println("return")
        process(";")
    }

    void CompileIf() {
        //ifStatement 'if' '(' expression ')' '{' statements '}'
        process("if")
        process("(")
        CompileExpression()
        process(")")
        writer.println("not")
        writer.println("if-goto ${this.currentClass}.${this.currentFunc}\$if_false.${this.labelCounter}")
        process("{")
        CompileStatements()
        process("}")

        // Handle the optional 'else' block
        if (tokenizer.tokenType() == "KEYWORD" && tokenizer.keyWord() == "ELSE") {
            writer.println("goto ${this.currentClass}.${this.currentFunc}\$if_end.${this.labelCounter}")
            writer.println("label ${this.currentClass}.${this.currentFunc}\$if_false.${this.labelCounter}")
            process("else")
            process("{")
            CompileStatements()
            process("}")
            writer.println("label ${this.currentClass}.${this.currentFunc}\$if_end.${this.labelCounter}")
        }
        else{ //no else statement
            writer.println("label ${this.currentClass}.${this.currentFunc}\$if_false.${this.labelCounter}")
        }
        this.labelCounter++
    }

    void CompileExpression() {
        //expression term (op term)*
        CompileTerm()

        while (tokenizer.tokenType() == "SYMBOL" && tokenizer.symbol() in ["+", "-", "*", "/", "&", "|", "<", ">", "="]) {
            String op = tokenizer.symbol()
            process(op)
            CompileTerm()

            //here we do a switch case for the operation after both terms on the stack.
            switch (op) {
                case "+":
                    writer.println("add")
                    break
                case "-":
                    writer.println("sub")
                    break
                case "*":
                    // Multiplication is handled by the OS Math library
                    writer.println("call Math.multiply 2")
                    break
                case "/":
                    // Division is handled by the OS Math library
                    writer.println("call Math.divide 2")
                    break
                case "&":
                    writer.println("and")
                    break
                case "|":
                    writer.println("or")
                    break
                case "<":
                    writer.println("lt")
                    break
                case ">":
                    writer.println("gt")
                    break
                case "=":
                    writer.println("eq")
                    break
                default:
                    throw new Exception("Unknown operator: " + op)
            }
        }
    }
    /**
     * compiling a term and expression are unique, since they can call each other recursively.
     * a term can be (by the grammar): intConst,stringConst,keywordConst,varName,varame[expr],subroutineCall
     * (expression), unaryOp.
     * we need to handle each one.
     */
    void CompileTerm() {
        String type = tokenizer.tokenType()
        switch (type) {
            case "STRING_CONST":
                String val = tokenizer.symbol()
                //in complete compiler we cant  treat string like int! we need to use some other logic
                //we first create a string object.
                writer.println("push constant ${val.length()}")
                writer.println("call String.new 1")
                val.each { ch ->
                    writer.println("push constant ${(int) ch}") // we push every char into stack by ascii value.
                    writer.println("call String.appendChar 2")
                }
                tokenizer.advance() //we advance to next token.
                break
            case "INT_CONST":
                writer.println("push constant ${tokenizer.intVal()}")
                tokenizer.advance()
                break
            case "KEYWORD":
                if (!(tokenizer.symbol() in ["true", "false", "null", "this"]))
                    throw new Exception("illegal term! : ${tokenizer.symbol()}")
                if (tokenizer.symbol() in ["false", "null"])
                    writer.println("push constant 0") // both represented with 0
                else if (tokenizer.symbol() == "true") {
                    writer.println("push constant 0")
                    writer.println("not")
                } else //its "this"
                    writer.println("push pointer 0")
                tokenizer.advance()
                break
            case "SYMBOL":
                if (tokenizer.symbol() == "(") {
                    process("(")
                    CompileExpression()
                    process(")")
                    break
                }
                if (tokenizer.symbol() == "-") {
                    process("-")
                    CompileTerm()
                    writer.println("neg")
                    break
                }
                if (tokenizer.symbol() == "~") //jack bitwise NOT.
                {
                    process("~")
                    CompileTerm()
                    writer.println("not")
                    break
                }
                throw new Exception("illegal term structure. : ${tokenizer.symbol()}")
            case "IDENTIFIER":
                /*
                this is important! it can be VarName or varName[expression] or subroutine call. in sub routine call
                it can be either routingName() or class.routineName().
                so we need to determine, and pick the right route.
                 */
                String lookaheadValue = tokenizer.valueLookAhead()
                String name = tokenizer.identifier() //this is the current token name.
                switch (lookaheadValue) {
                    case "[":
                        tokenizer.advance()
                        process("[")
                        //here we add array base address to the expr value.
                        List<Object> resolve = SymbolTable.resolve(name)
                        writer.println("push ${SymbolTable.translate[resolve[SymbolTable.KIND]]} ${resolve[SymbolTable.INDEX]}")
                        CompileExpression() //this will resolve with expr value on top of the stack and the arr base.
                        process("]")
                        writer.println("add") // we add array base and index.
                        writer.println("pop pointer 1") //now "that" pointer points to arr[expr]
                        writer.println("push that 0") //we push arr[expr] VALUE to the top of the stack.
                        // remember that "that" is a segment , so we push the value that that 0 points to.
                        break
                    case "(":
                        tokenizer.advance()
                        process("(")
                        writer.println("push pointer 0") //its a method call, so we must push current object as first arg.
                        int nARGS = CompileExpressionList() //for routine params
                        process(")")
                        writer.println("call ${this.currentClass}.${name} ${nARGS + 1}")
                        break
                    case ".":
                        tokenizer.advance()
                        process(".")
                        String routineName = tokenizer.identifier()
                        tokenizer.advance()
                        int nARGS = 0
                        List<Object> result = SymbolTable.resolve(name)
                        if (result == null) {
                            //its a class name, static call, no need to push object as first argument.
                            process("(")
                            nARGS = CompileExpressionList()
                            process(")")
                            writer.println("call ${name}.${routineName} ${nARGS}")
                        } else {
                            // its a var name, push it as first argument (this).
                            writer.println("push ${SymbolTable.translate[result[SymbolTable.KIND]]} ${result[SymbolTable.INDEX]}")
                            process("(")
                            nARGS = CompileExpressionList()
                            process(")")
                            writer.println("call ${result[SymbolTable.TYPE]}.${routineName} ${nARGS + 1}")
                        }
                        break
                    default:
                        //in case its just varName, we write it and continue.
                        List<Object> resolve = SymbolTable.resolve(name)
                        if (resolve != null) {
                            String segment = SymbolTable.translate[resolve[SymbolTable.KIND]]
                            int index = (int) resolve[SymbolTable.INDEX]
                            writer.println("push $segment $index") // another way to handle string:)
                        }
                        tokenizer.advance()
                }
        }
    }
    /**
     * in full compiler, this function will push
     * @return
     */
    int CompileExpressionList() {
        /**expressionList (expression (',' expression)*)?   meaning 0 or more expression separated by ,
         this will only be used in function args, so we go over each arg (which is an expression)
         and push it to the stack.
         notice that we dont push anything here, because compile expression already does, inside compile term.
         **/
        int nARGS = 0 //we must count the number of args!
        //Check if the list is empty (is the next token a closing parenthesis?)
        if (tokenizer.symbol() != ")") {

            //Compile the first expression
            CompileExpression()
            nARGS += 1
            // While there is a comma, we know another expression must follows
            while (tokenizer.symbol() == ",") {
                process(",")       // Writes <symbol> , </symbol> and advances
                CompileExpression()
                nARGS += 1
            }
        }
        return nARGS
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
            //here we used to write the token xml but now, we only checks for correctness.
            if (tokenizer.hasMoreTokens()) { //then we advance and return.
                tokenizer.advance()
            }
        } else {
            throw new Exception("Syntax Error: Expected '${expectedValue}' but found '${actual}'")
        }
    }
    //endregion
}