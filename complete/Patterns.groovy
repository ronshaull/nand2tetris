class Patterns {
   static final Map<String, String> PATTERNS = [
            KEYWORD     : /^(class|constructor|function|method|field|static|var|int|char|boolean|void|true|false|null|this|let|do|if|else|while|return)\b/,
            SYMBOL      : /^([{}()\[\].,;+\-\*\/&|<>=~])/,
            INT_CONST   : /^(\d+)/,
            STRING_CONST: /^"([^"\n]*)"/,  //notice the first capturing group is the txt itself.(easy to extract)
            IDENTIFIER  : /^([a-zA-Z_]\w*)/
    ]
}