class CommandDictionary {
    static final Map<String, CommandType> COMMAND_MAP = [
            "push":     CommandType.C_PUSH,
            "pop":      CommandType.C_POP,
            "add":      CommandType.C_ARITHMETIC,
            "sub":      CommandType.C_ARITHMETIC,
            "neg":      CommandType.C_ARITHMETIC,
            "eq":       CommandType.C_ARITHMETIC,
            "gt":       CommandType.C_ARITHMETIC,
            "lt":       CommandType.C_ARITHMETIC,
            "and":      CommandType.C_ARITHMETIC,
            "or":       CommandType.C_ARITHMETIC,
            "not":      CommandType.C_ARITHMETIC,
            // these are here for next project.
            "label":    CommandType.C_LABEL,
            "goto":     CommandType.C_GOTO,
            "if-goto":  CommandType.C_IF,
            "function": CommandType.C_FUNCTION,
            "call":     CommandType.C_CALL,
            "return":   CommandType.C_RETURN
    ]
}
