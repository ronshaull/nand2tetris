   /**
 * Translates VM commands into Hack assembly code.
 */
class CodeWriter {

    /**
     * PrintWriter is one of the ways to write String\human readable data to a file
     * easy use has a println function  that add a new line, and convert non String objects automatically.
     */
    private final PrintWriter writer
    private String currentFileName
    private int labelCounter = 0
    private String currentFunctionName=""

    // Fixed base addresses for certain segments
    private static final Map<String, Integer> FIXED_SEGMENTS = [
            "temp": 5,
            "pointer": 3
    ]

    //region ctor and setters
    CodeWriter(File outputFile) {
        this.writer = new PrintWriter(outputFile)
    }
    /**
     * Informs the CodeWriter that the translation of a new VM file has started.
     */
    void setFileName(String fileName) {
        this.currentFileName = fileName
    }
    //endregion
    //region bootstraping
    /**
     * this function job is to enter the bootstrapping part at the very top of the .asm output file.
     * we will call it once, BEFORE we process each .vm file.
     */
    void writeInit() {
        writeComment("Bootstrap: Initialize SP and call Sys.init")

        // SP = 256
        emit("@256", "D=A", "@SP", "M=D")

        /**
         * call Sys.init 0
         * the reason we set current function name here to bootstrap is we call Sys.init from no function! se we
         * dont have a "legal" label to return to (label is function_name.$label_name)
         * so we just use Bootstrap.
          */


        this.currentFunctionName = "Bootstrap"
        writeCall("Sys.init", 0)
    }
    //endregion
    //region writing logic functions

    /**
     * Writes the assembly code that is the translation of the given arithmetic command.
     */
    void writeArithmetic(String command) {
        writeComment(command) //this is for our sake, making the .asm file more readable.
        /**
         * we use the logic that the asm command uses same logic up until the operation itself.
         * so operation is correspond to the vm op, other acts correspond to the type of op.
         * (either binary, unary or comparison.)
         */
        switch (command) {
            case "add":  binaryOp("M=D+M"); break
            case "sub":  binaryOp("M=M-D"); break
            case "and":  binaryOp("M=D&M"); break
            case "or":   binaryOp("M=D|M"); break
            case "neg":  unaryOp("M=-M");  break
            case "not":  unaryOp("M=!M");  break
            case "eq":   compareOp("JEQ"); break
            case "gt":   compareOp("JGT"); break
            case "lt":   compareOp("JLT"); break
            default: throw new IllegalArgumentException("Unknown arithmetic command: $command")
        }
    }
    /**
     * Writes the assembly code that is the translation of the given push or pop command.
     */
    void writePushPop(CommandType type, String segment, int index) {
        writeComment("$type $segment $index")

        if (type == CommandType.C_PUSH) {
            handlePush(segment, index)
        } else if (type == CommandType.C_POP) {
            handlePop(segment, index)
        }
    }
    /**
     * general logic function to emit the logic of call statement.
     * notice! we dont push our arguments here, they are to be pushed using a regular push command.
     * @param functionName - the callee
     * @param numArgs  - number of args callee has
     */
    void writeCall(String functionName, int numArgs) {
        /** i saw that in order to prevent double usage of labels in 2 different functions we use the
         * convention of the "current_function_name".$"label_name".
         * here we can see that the return label is just like it.
          */

        /**
         * creating a return label.
         * notice we create it here, and push it, and only at the end of the procedure we actually declare it in code.
         */
        String returnLabel = "${currentFunctionName}\$ret.${labelCounter++}"
        writeComment("call $functionName $numArgs")

        //Push returnAddress (using the label created above), here A=address of next command, then we transfer it to
        // D and push it to stack.
        emit("@$returnLabel", "D=A")
        pushDToStack()

        //Push LCL, ARG, THIS, THAT (Save the caller's frame)
        ["LCL", "ARG", "THIS", "THAT"].each { segment ->
            emit("@$segment", "D=M")
            pushDToStack()
        }

        //Reposition ARG (ARG = SP - 5 - numArgs)
        // notice: M=D at the end is RAM[ARG]=D and RAM[ARG] makes the ARG pointer address value to be D.
        emit("@SP", "D=M", "@5", "D=D-A", "@$numArgs", "D=D-A", "@ARG", "M=D")

        // Reposition LCL (LCL = SP)
        emit("@SP", "D=M", "@LCL", "M=D")

        // Transfer control to the function (goto functionName)
        // notice: function name is a label, which is actually an address (a number) determined in pass 1 by assembler.
        emit("@$functionName", "0;JMP")

        // Declare the return address label
        emit("($returnLabel)")
    }
    /**
     *  Writes assembly code that for VM the function command.
     * @param functionName - the current function we dealing with.
     * @param numLocals - number of local different arguments in that function.
     */
    void writeFunction(String functionName, int numLocals) {
        writeComment("function $functionName $numLocals")

        // Update our state so internal labels (goto/if) use this name
        this.currentFunctionName = functionName

        // 1. Declare the entry point label
        emit("($functionName)")

        // 2. Initialize k local variables to 0
        // We push 0 onto the stack k times to ensure LCL segment is clean
        numLocals.times { //times is yet again a groovy method executing the closure "numLocals" times
            emit("D=0")
            pushDToStack()
        }
    }
    /**
     * Writes assembly code that effects the label command.
     */
    void writeLabel(String label) {
        // Convention: functionName$label
        // we had to fix this function in complete compiler due to double function name.
        emit("($label)")
    }
    /**
     * Writes assembly code that effects the goto command.
     */
    void writeGoto(String label) {
        // Unconditional jump to the label
        emit("@${label}", "0;JMP")
    }
    /**
     * Writes assembly code that effects the if-goto command.
     */
    void writeIfGoTo(String label) {
        // Pop the top value: if it's NOT zero, jump
        popStackToD()
        emit("@${label}", "D;JNE")
    }
    /**
     * Writes assembly code that effects the return command.
     */
    void writeReturn() {
        writeComment("return")

        // 1. endFrame = LCL (temporary variable R13) where endFrame meaning LCL (for it is the end of the frame)
        // We use R13 to store the base of the frame we are about to dismantle
        emit("@LCL", "D=M", "@R13", "M=D")

        // 2. retAddr = *(endFrame - 5) (temporary variable R14)
        // We grab the return address BEFORE we potentially overwrite it
        emit("@5", "A=D-A", "D=M", "@R14", "M=D") // at D=M D has the value of the return address.

        // 3. *ARG = pop()
        // The top of the stack is the return value.
        // We put it at the very beginning of the caller's ARG segment.
        popStackToD()
        emit("@ARG", "A=M", "M=D")

        // 4. SP = ARG + 1
        // The caller's new Stack Pointer is just after the return value we just set
        emit("@ARG", "D=M+1", "@SP", "M=D")

        // 5. Restore THAT, THIS, ARG, LCL for the caller
        // We go backwards from our anchor (R13)
        restoreSegment("THAT", 1)
        restoreSegment("THIS", 2)
        restoreSegment("ARG", 3)
        restoreSegment("LCL", 4)

        // 6. goto retAddr
        // Jump back to the ROM address we saved in R14
        emit("@R14", "A=M", "0;JMP")
    }
    /**
     * Helper to restore segments during return
     * segment = *(endFrame - offset)
     */
    private void restoreSegment(String segment, int offset) {
        emit("@R13", "D=M", "@$offset", "A=D-A", "D=M", "@$segment", "M=D")
    }
    //endregion
    //region Private Helper Methods (The Logic)

    private void handlePush(String segment, int index) {
        switch (segment) {
            case "constant":
                emit("@$index", "D=A")
                break
            case "local": case "argument": case "this": case "that":
                String label = getSegmentLabel(segment)
                emit("@$label", "D=M", "@$index", "A=D+A", "D=M")
                break
            case "temp": case "pointer":
                int base = FIXED_SEGMENTS[segment]
                emit("@${base + index}", "D=M")
                break
            case "static":
                emit("@${currentFileName}.$index", "D=M")
                break
        }
        pushDToStack()
    }

    private void handlePop(String segment, int index) {
        if (segment == "constant") throw new IllegalArgumentException("Cannot pop to constant")

        // 1. Calculate target address and store in R13 (general purpose register)
        if (segment in ["local", "argument", "this", "that"]) {
            String label = getSegmentLabel(segment)
            emit("@$label", "D=M", "@$index", "D=D+A", "@R13", "M=D")
            popStackToD()
            emit("@R13", "A=M", "M=D")
        } else if (segment in ["temp", "pointer"]) {
            int addr = FIXED_SEGMENTS[segment] + index
            popStackToD()
            emit("@$addr", "M=D")
        } else if (segment == "static") {
            popStackToD()
            emit("@${currentFileName}.$index", "M=D")
        }
    }

    private String getSegmentLabel(String segment) {
        return [local: "LCL", argument: "ARG", this: "THIS", that: "THAT"][segment]
    }
    //endregion\
    //region Stack Manipulation Macros
    /**
     * all binary operation has same structure, first we pop second variable to D (popStackToD())
     * then we pop
     * @param operation
     */
    private void binaryOp(String operation) {
        popStackToD()         // D = Y (top)
        /**
         * reminder- @sp -> makes A=0 (sp pointer is stored in RAM[0]
         * then A=M-1 -> M-1 is RAM[0]-1 meaning sp-1 (A now points to X itself in the stack segment)
         * when we run the operation we do it like M=something overriding X with the result.
         * (so we technically dont pop x before the operation
         */
        emit("@SP", "A=M-1")  // A = point to X (second top)
        emit(operation)       // Perform operation (e.g., M=M+D)
    }

    private void unaryOp(String operation) {
        // here also we dont pop the value, just overriding it. it saves steps in asm.
        emit("@SP", "A=M-1", operation)
    }

    private void compareOp(String jumpType) {
        String labelTrue = "COMP_TRUE_${labelCounter}"
        String labelEnd = "COMP_END_${labelCounter++}"

        popStackToD()
        emit("@SP", "A=M-1", "D=M-D", "@$labelTrue", "D;$jumpType")
        // False Case
        emit("@SP", "A=M-1", "M=0", "@$labelEnd", "0;JMP")
        // True Case
        emit("($labelTrue)", "@SP", "A=M-1", "M=-1")
        emit("($labelEnd)")
    }

    private void popStackToD() {
        //notice that we dont override the value, just moving SP,
        // and putting the value in D, remember SP points to next empty slot.
        emit("@SP", "AM=M-1", "D=M")
    }
    /**
     * notice we cannot push A register to stack, for A makes M points to RAM[value of sp].
     */
    private void pushDToStack() {
        //first we make M point to empty slot in stack, then M=D, and then increase SP by 1.
        emit("@SP", "A=M", "M=D", "@SP", "M=M+1")
    }
    //endregion
    //region actual writing to file methods (cmd and comment)
    /**
     * writes each line given to the .asm file.
     * we use cool groovy syntax "String..." makes the function accept 0 or more String args.
     * inside the function it is treated as a String[], thats why we can use each function.
     * notice the closure knows writer.
     * @param lines
     */
    private void emit(String... lines) {
        lines.each { writer.println(it) }
    }
    /**
     * for convenient, i added some comment adder, so we can see in assembly what command was translated at each block.
     * @param text
     */
    private void writeComment(String text) {
        writer.println("// $text")
    }
    //endregion
    //region Dtor
    void close() {
        writer.close()
    }
    //endregion
}