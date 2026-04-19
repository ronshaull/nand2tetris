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

    // Fixed base addresses for certain segments
    private static final Map<String, Integer> FIXED_SEGMENTS = [
            "temp": 5,
            "pointer": 3
    ]

    CodeWriter(File outputFile) {
        this.writer = new PrintWriter(outputFile)
    }

    /**
     * Informs the CodeWriter that the translation of a new VM file has started.
     */
    void setFileName(String fileName) {
        this.currentFileName = fileName
    }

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

    // --- Private Helper Methods (The Logic) ---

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

    // --- Stack Manipulation Macros ---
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
        emit("@SP", "AM=M-1", "D=M") //in hack the write phase is to the address where
        // A pointed to at the start of the cycle.
    }

    private void pushDToStack() {
        //first we make M point to empty slot in stack, then M=D, and then increase SP by 1.
        emit("@SP", "A=M", "M=D", "@SP", "M=M+1")
    }

    private String getSegmentLabel(String segment) {
        return [local: "LCL", argument: "ARG", this: "THIS", that: "THAT"][segment]
    }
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

    void close() {
        writer.close()
    }
}