@echo off

:: 1. Check if the folder exists, if not, create it and echo the action
if not exist ".\complete" (
    echo Creating directory "complete"...
    mkdir ".\complete"
)

echo Cleaning complete folder...
:: Using >nul hides the "Could Not Find..." error if the folder is already empty
del /Q .\complete\* >nul 2>&1

echo Copying files...
copy .\project1\*.groovy .\complete\ >nul
copy .\project4\*.groovy .\complete\ >nul

echo Compiling...
groovyc -d .\complete .\complete\*.groovy

echo Running...
:: java -cp ".\complete;C:\apache-groovy-sdk-5.0.4\groovy-5.0.4\lib\*" JackCompiler %1
:: alternative java syntax: // java -cp ".\complete;C:\apache-groovy-sdk-5.0.4\groovy-5.0.4\lib\*" JackCompiler %1

groovy -cp ".\complete" -e "JackCompiler.main(args)" -- "C:\Users\user\Desktop\nand2tetris\projects\TestCompilerWhole\"

echo Done!