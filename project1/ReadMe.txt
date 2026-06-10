if by any reason zip does not work, i have a git repo for the project, go to branch "project1" https://github.com/ronshaull/nand2tetris
📟 VM Translator (Project 7)
This program is a Virtual Machine Translator built for the Nand2Tetris course. It translates Hack VM code into Hack Assembly language (.asm).

🚀 How to Run
To run the translator, you must have Groovy installed on your machine.

Navigate to the project folder:
Open your terminal and cd into the directory where the .groovy files are located.

PowerShell
cd C:\Users\user\Desktop\coding\java\nand2tetris\project1
Execute the Translator:
Run the VMTranslator.groovy script and provide the absolute or relative path to your .vm file.

PowerShell
groovy VMTranslator.groovy "C:\Path\To\Your\File\SimpleAdd.vm"
Check Output:
The program will generate a .asm file in the same directory as the source .vm file.
🛠️ Internal Structure
The translator is built using a modular design to ensure Integrity and Maintainability:

Parser.groovy: Handles the reading and "tokenizing" of VM commands. It strips comments and whitespace.

CodeWriter.groovy: The engine that generates the specific Hack Assembly mnemonics for each VM command.

CommandType.groovy: A centralized Enum that categorizes commands (e.g., C_ARITHMETIC, C_PUSH).

CommandDictionary.groovy: A mapping of VM keywords to their respective types.

🛡️ Security & Reliability Features
Following the Security+ principles we've applied during development:

Input Validation: The Parser checks for the .vm extension before processing, preventing "injection" or "malformed file" errors.

Error Handling: Implements try-catch blocks and specific exceptions (FileNotFoundException, IllegalArgumentException) to provide clear feedback if the translation fails.

Version Control: Developed using a branching strategy to maintain a stable main codebase while adding new features.

Summary of Supported Operations (Project 7)
Stack Arithmetic: add, sub, neg, eq, gt, lt, and, or, not.

Memory Access: push, pop (supports local, argument, this, that, constant, static, pointer, temp).