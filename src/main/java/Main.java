import java.io.File;
import java.io.FileOutputStream;
import java.io.PrintStream;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Scanner;

public class Main {
    // Simple class to keep track of a background job
    private static class BackgroundJob {
        int id;
        long pid;
        String command;
        Process process;

        BackgroundJob(int id, long pid, String command, Process process) {
            this.id = id;
            this.pid = pid;
            this.command = command;
            this.process = process;
        }
    }

    // List to track active background jobs
    private static final List<BackgroundJob> activeJobs = new ArrayList<>();

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        String currentDirectory = System.getProperty("user.dir");

        while (true) {
            // 1. Automatic reaping before showing the next prompt
            int totalJobsBeforePrompt = activeJobs.size();
            Iterator<BackgroundJob> prepromptIterator = activeJobs.iterator();
            int preIndex = 0;
            
            while (prepromptIterator.hasNext()) {
                BackgroundJob job = prepromptIterator.next();
                String marker = " ";
                
                if (preIndex == totalJobsBeforePrompt - 1) {
                    marker = "+"; // Most recent job
                } else if (preIndex == totalJobsBeforePrompt - 2) {
                    marker = "-"; // Second most recent job
                }
                
                if (!job.process.isAlive()) {
                    // Process finished: print status "Done" and clean up trailing '&'
                    String statusField = String.format("%-24s", "Done");
                    String displayCmd = job.command;
                    if (displayCmd.endsWith(" &")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 2);
                    } else if (displayCmd.endsWith("&")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 1);
                    }
                    System.out.println("[" + job.id + "] " + marker + "  " + statusField + displayCmd);
                    prepromptIterator.remove(); // Reap the process so it doesn't show up again
                }
                preIndex++;
            }

            // 2. Display prompt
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

            // Check for redirection operators
            int redirIndex = -1;
            String redirType = "";
            for (int i = 0; i < argsList.size(); i++) {
                String token = argsList.get(i);
                if (token.equals(">") || token.equals("1>") || token.equals("2>") || 
                    token.equals(">>") || token.equals("1>>") || token.equals("2>>")) {
                    redirIndex = i;
                    redirType = token;
                    break;
                }
            }

            PrintStream outStream = System.out;
            PrintStream errStream = System.err;
            File outputFile = null;
            boolean isStdoutRedirected = false;
            boolean isStderrRedirected = false;
            boolean appendMode = redirType.equals(">>") || redirType.equals("1>>") || redirType.equals("2>>");
            List<String> commandArgs = argsList;

            if (redirIndex != -1 && redirIndex + 1 < argsList.size()) {
                String filePath = argsList.get(redirIndex + 1);
                outputFile = new File(filePath);
                if (!filePath.startsWith("/")) {
                    outputFile = new File(currentDirectory, filePath);
                }
                
                // Ensure parent directories exist
                File parent = outputFile.getParentFile();
                if (parent != null && !parent.exists()) {
                    parent.mkdirs();
                }

                if (redirType.equals(">") || redirType.equals("1>") || redirType.equals(">>") || redirType.equals("1>>")) {
                    outStream = new PrintStream(new FileOutputStream(outputFile, appendMode));
                    isStdoutRedirected = true;
                } else if (redirType.equals("2>") || redirType.equals("2>>")) {
                    errStream = new PrintStream(new FileOutputStream(outputFile, appendMode));
                    isStderrRedirected = true;
                }
                
                commandArgs = argsList.subList(0, redirIndex);
            }

            if (commandArgs.isEmpty()) {
                if (isStdoutRedirected) outStream.close();
                if (isStderrRedirected) errStream.close();
                continue;
            }

            // Check if the last token is an ampersand (&) indicating a background job
            boolean isBackground = false;
            List<String> finalArgs = new ArrayList<>(commandArgs);
            if (!finalArgs.isEmpty() && finalArgs.get(finalArgs.size() - 1).equals("&")) {
                isBackground = true;
                finalArgs.remove(finalArgs.size() - 1);
            }

            if (finalArgs.isEmpty()) {
                if (isStdoutRedirected) outStream.close();
                if (isStderrRedirected) errStream.close();
                continue;
            }

            String command = finalArgs.get(0);

            if (command.equals("exit")) {
                if (isStdoutRedirected) outStream.close();
                if (isStderrRedirected) errStream.close();
                break;
            } else if (command.equals("echo")) {
                List<String> echoArgs = finalArgs.subList(1, finalArgs.size());
                outStream.println(String.join(" ", echoArgs));
            } else if (command.equals("pwd")) {
                outStream.println(currentDirectory);
            } else if (command.equals("jobs")) {
                // List whatever remains active at this instant
                int totalJobs = activeJobs.size();
                for (int i = 0; i < totalJobs; i++) {
                    BackgroundJob job = activeJobs.get(i);
                    String marker = " ";
                    
                    if (i == totalJobs - 1) {
                        marker = "+"; // Most recent job
                    } else if (i == totalJobs - 2) {
                        marker = "-"; // Second most recent job
                    }
                    
                    String statusField = String.format("%-24s", "Running");
                    outStream.println("[" + job.id + "] " + marker + "  " + statusField + job.command);
                }
            } else if (command.equals("cd")) {
                if (finalArgs.size() > 1) {
                    String targetPath = finalArgs.get(1);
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
                if (finalArgs.size() < 2) {
                    if (isStdoutRedirected) outStream.close();
                    if (isStderrRedirected) errStream.close();
                    continue;
                }
                String arg = finalArgs.get(1);
                
                if (arg.equals("echo") || arg.equals("exit") || arg.equals("type") || 
                    arg.equals("pwd") || arg.equals("cd") || arg.equals("jobs")) {
                    outStream.println(arg + " is a shell builtin");
                } else {
                    String foundPath = getPath(arg);
                    if (foundPath != null) {
                        outStream.println(arg + " is " + foundPath);
                    } else {
                        outStream.println(arg + ": not found");
                    }
                }
            } else {
                String executablePath = getPath(command);
                if (executablePath != null) {
                    try {
                        ProcessBuilder pb = new ProcessBuilder(finalArgs);
                        pb.directory(new File(currentDirectory));
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        
                        if (isStdoutRedirected) {
                            if (appendMode) {
                                pb.redirectOutput(ProcessBuilder.Redirect.appendTo(outputFile));
                            } else {
                                pb.redirectOutput(ProcessBuilder.Redirect.to(outputFile));
                            }
                        } else {
                            pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        }
                        
                        if (isStderrRedirected) {
                            if (appendMode) {
                                pb.redirectError(ProcessBuilder.Redirect.appendTo(outputFile));
                            } else {
                                pb.redirectError(ProcessBuilder.Redirect.to(outputFile));
                            }
                        } else {
                            pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        }
                        
                        Process process = pb.start();
                        
                        if (isBackground) {
                            // Print background job info immediately to terminal stdout
                            System.out.println("[" + (activeJobs.size() + 1) + "] " + process.pid());
                            
                            // Track it using sequential job number IDs along with the live handle
                            activeJobs.add(new BackgroundJob(activeJobs.size() + 1, process.pid(), input, process));
                        } else {
                            // Wait only if it's a foreground job
                            process.waitFor();
                        }
                    } catch (Exception e) {
                        errStream.println(command + ": command not found");
                    }
                } else {
                    errStream.println(command + ": command not found");
                }
            }

            // Close streams if they were redirected
            if (isStdoutRedirected) {
                outStream.close();
            }
            if (isStderrRedirected) {
                errStream.close();
            }
        }
    }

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