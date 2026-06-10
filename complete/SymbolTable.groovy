class SymbolTable {

    // we use enum to not use indexes , so its more readable.
    enum Kind {
        STATIC, FIELD, ARG, VAR, NONE
    }
    static Map<Kind, String> translate = [
            (Kind.STATIC) : "static",
            (Kind.FIELD)  : "this",     // Object fields are accessed via the 'this' segment
            (Kind.ARG)    : "argument", // Subroutine parameters
            (Kind.VAR)    : "local"     // Local variables defined with 'var'
    ]
    // we use those constants instead of indexes in the symbol table values,
    // we keep the values as list of objects (like string for type, and int for index), and access them via index.
    static final int TYPE = 0
    static final int KIND = 1
    static final int INDEX = 2

    // we use these counter to keep track of the indexes across all types of variables.
    // we got static variables, field for class field, arg for function arguments, and var for function variable.
    static int staticCount = 0
    static int fieldCount = 0
    static int argCount = 0
    static int varCount = 0

    // we use 2 maps, (for 2 tables) one is global the the whole class in the file,
    // second is for function scope, being emptied when we start compiling another function.
    //
    static Map<String, List<Object>> classScope = [:]
    static Map<String, List<Object>> subroutineScope = [:]
    //region clear functions
    /**
     * this function resets the symbol table at the class level.
     * we will run it when we start compiling a new file.
     */
    static void startClass() {
        classScope.clear()
        staticCount = 0
        fieldCount = 0
        startSubroutine() // we make sure subroutine table is clear too!
    }
    /**
     * this function clears subroutine symbol table, we call it when we start to compile a new FUNCTION.
     */
    static void startSubroutine() {
        subroutineScope.clear()
        argCount = 0
        varCount = 0
    }
    // endregion
    //region functions
    /**
     * this function will insert a new token into the tables, depending on it's kind,type,index and scope.
     * we increment counters, and insert into table according to type,
     * field and static are class objects, arg and var are function objects.
     * @param name
     * @param type
     * @param kind
     */
    static void define(String name, String type, Kind kind) {
        int index = 0
        switch (kind) {
            case Kind.STATIC: index = staticCount++; break
            case Kind.FIELD:  index = fieldCount++; break
            case Kind.ARG:    index = argCount++; break
            case Kind.VAR:    index = varCount++; break
            default: return // NONE case
        }

        List<Object> info = [type, kind, index]

        if (kind == Kind.STATIC || kind == Kind.FIELD) {
            classScope[name] = info
        } else {
            subroutineScope[name] = info
        }
    }
    /**
     * Returns the entire list [type, kind, index] for a name.
     * Checks subroutine scope first, then class scope.
     */
    static List<Object> resolve(String name) {
        if (subroutineScope.containsKey(name)) {
            return subroutineScope[name]
        }
        return classScope[name] // returns null if not found anywhere
    }
    /**
     * this function return the number of element created in the table of specific type.
     * @param kind - that we want to know the amount of.
     * @return current index of specific type.
     */
    static int varCountFunc(Kind kind) {
        switch (kind) {
            case Kind.STATIC: return staticCount
            case Kind.FIELD:  return fieldCount
            case Kind.ARG:    return argCount
            case Kind.VAR:    return varCount
            default: return 0
        }
    }
    //endregion
    // region helper functions
    // Helper methods for cleaner code in the CompilationEngine:
    static Kind kindOf(String name) {
        def res = resolve(name)
        return res ? (Kind)res[KIND] : Kind.NONE //this is Elvis operator! if res is not null we return the left,
        // else we return the right
    }

    static String typeOf(String name) {
        def res = resolve(name)
        return res ? (String)res[TYPE] : null
    }

    static int indexOf(String name) {
        def res = resolve(name)
        return res ? (int)res[INDEX] : -1
    }
    //endregion
}