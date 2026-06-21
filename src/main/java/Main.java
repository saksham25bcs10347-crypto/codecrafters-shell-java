import java.io.File;
import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        String currentDirectory = System.getProperty("user.dir");

        while (true) {
            System.out.print("$ ");
            System.out.flush();

            if (!scanner.hasNextLine()) {
                break;
            }
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            // Parse arguments handling single quotes, double quotes, and backslashes everywhere
            List<String> argsList = parseArguments(input);
            if (argsList.isEmpty()) {
                continue;
            }

            // Check for standard error redirection (2>)
            int redirIndex = -1;
            for (int i = 0; i < argsList.size(); i++) {
                if (argsList.get(i).equals("2>")) {
                    redirIndex = i;
                    break;
                }
            }

            PrintStream errStream = System.err;
            File errorFile = null;
            boolean isErrRedirected = false;
            List<String> commandArgs = argsList;

            if (redirIndex != -1 && redirIndex + 1 < argsList.size()) {
                String errFilePath = argsList.get(redirIndex + 1);
                errorFile = new File(errFilePath);
                if (!errFilePath.startsWith("/")) {
                    errorFile = new File(currentDirectory, errFilePath);
                }
                
                // Ensure parent directories exist
                File parent = errorFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }

                errStream = new PrintStream(errorFile);
                isErrRedirected = true;
                commandArgs = argsList.subList(0, redirIndex);
            }

            if (commandArgs.isEmpty()) {
                if (isErrRedirected) errStream.close();
                continue;
            }

            String command = commandArgs.get(0);

            if (command.equals("exit")) {
                if (isErrRedirected) errStream.close();
                break;
            } else if (command.equals("echo")) {
                List<String> echoArgs = commandArgs.subList(1, commandArgs.size());
                System.out.println(String.join(" ", echoArgs));
            } else if (command.equals("pwd")) {
                System.out.println(currentDirectory);
            } else if (command.equals("cd")) {
                if (commandArgs.size() > 1) {
                    String targetPath = commandArgs.get(1);
                    File targetDir;

                    if (targetPath.equals("~")) {
                        String homeDir = System.getenv("HOME");
                        if (homeDir == null) {
                            homeDir = System.getProperty("user.home");
                        }
                        targetDir = new File(homeDir);
                    } else if (targetPath.startsWith("/")) {
                        targetDir = new File(targetPath);
                    } else {
                        targetDir = new File(currentDirectory, targetPath);
                    }
                    
                    Path normalizedPath = Paths.get(targetDir.getAbsolutePath()).normalize();
                    File finalDir = normalizedPath.toFile();

                    if (finalDir.exists() && finalDir.isDirectory()) {
                        currentDirectory = finalDir.getAbsolutePath();
                    } else {
                        errStream.println("cd: " + targetPath + ": No such file or directory");
                    }
                }
            } else if (command.equals("type")) {
                if (commandArgs.size() < 2) {
                    if (isErrRedirected) errStream.close();
                    continue;
                }
                String arg = commandArgs.get(1);
                
                if (arg.equals("echo") || arg.equals("exit") || arg.equals("type") || arg.equals("pwd") || arg.equals("cd")) {
                    System.out.println(arg + " is a shell builtin");
                } else {
                    String foundPath = getPath(arg);
                    if (foundPath != null) {
                        System.out.println(arg + " is " + foundPath);
                    } else {
                        System.out.println(arg + ": not found");
                    }
                }
            } else {
                String executablePath = getPath(command);
                if (executablePath != null) {
                    try {
                        ProcessBuilder pb = new ProcessBuilder(commandArgs);
                        pb.directory(new File(currentDirectory));
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT); // Keep standard output on terminal
                        
                        if (isErrRedirected) {
                            pb.redirectError(ProcessBuilder.Redirect.to(errorFile));
                        } else {
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }
                        
                        Process process = pb.start();
                        process.waitFor();
                    } catch (Exception e) {
                        errStream.println(command + ": command not found");
                    }
                } else {
                    errStream.println(command + ": command not found");
                }
            }

            // Close the stream if we opened an error file redirect
            if (isErrRedirected) {
                errStream.close();
            }
        }
    }

    /**
     * Parses a command line string into arguments.
     * Correctly evaluates backslashes outside quotes and selectively evaluates them inside double quotes.
     */
    private static List<String> parseArguments(String input) {
        List<String> tokens = new ArrayList<>();
        StringBuilder currentToken = new StringBuilder();
        boolean inSingleQuotes = false;
        boolean inDoubleQuotes = false;
        boolean escaped = false; 
        boolean hasContent = false; 

        for (int i = 0; i < input.length(); i++) {
            char c = input.charAt(i);

            if (escaped) {
                currentToken.append(c);
                hasContent = true;
                escaped = false;
            } else if (c == '\\' && !inSingleQuotes) {
                if (inDoubleQuotes) {
                    if (i + 1 < input.length()) {
                        char nextChar = input.charAt(i + 1);
                        if (nextChar == '"' || nextChar == '\\' || nextChar == '$' || nextChar == '`') {
                            currentToken.append(nextChar);
                            hasContent = true;
                            i++; 
                        } else {
                            currentToken.append(c);
                            hasContent = true;
                        }
                    } else {
                        currentToken.append(c);
                        hasContent = true;
                    }
                } else {
                    escaped = true;
                }
            } else if (c == '\'' && !inDoubleQuotes) {
                inSingleQuotes = !inSingleQuotes;
                hasContent = true; 
            } else if (c == '"' && !inSingleQuotes) {
                inDoubleQuotes = !inDoubleQuotes;
                hasContent = true;
            } else if (c == ' ' && !inSingleQuotes && !inDoubleQuotes) {
                if (hasContent || currentToken.length() > 0) {
                    tokens.add(currentToken.toString());
                    currentToken.setLength(0);
                    hasContent = false;
                }
            } else {
                currentToken.append(c);
                hasContent = true;
            }
        }

        if (hasContent || currentToken.length() > 0) {
            tokens.add(currentToken.toString());
        }

        return tokens;
    }

    private static String getPath(String command) {
        String pathEnv = System.getenv("PATH");
        if (pathEnv != null) {
            String[] directories = pathEnv.split(File.pathSeparator);
            for (String dir : directories) {
                File file = new File(dir, command);
                if (file.exists() && file.canExecute()) {
                    return file.getAbsolutePath();
                }
            }
        }
        return null;
    }
}