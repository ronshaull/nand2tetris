enum CommandType {
    //project 7
    C_ARITHMETIC,    // add, sub, neg, eq, gt, lt, and, or, not
    C_PUSH,          // push segment index
    C_POP,           // pop segment index

    // project 8
    C_LABEL,         // label labelName
    C_GOTO,          // goto labelName
    C_IF,            // if-goto labelName
    C_FUNCTION,      // function functionName nVars
    C_RETURN,        // return
    C_CALL           // call functionName nArgs
}