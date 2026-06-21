import java.io.*;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.Iterator;
import java.util.List;
import java.util.Scanner;

public class Main {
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

    private static final List<BackgroundJob> activeJobs = new ArrayList<>();
    private static String currentDirectory = System.getProperty("user.dir");

    private static int getNextAvailableJobId() {
        int candidate = 1;
        while (true) {
            boolean occupied = false;
            for (BackgroundJob job : activeJobs) {
                if (job.id == candidate) {
                    occupied = true;
                    break;
                }
            }
            if (!occupied) {
                return candidate;
            }
            candidate++;
        }
    }

    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            // 1. Pre-prompt automatic reaping
            Iterator<BackgroundJob> prepromptIterator = activeJobs.iterator();
            int preIndex = 0;
            int totalJobsBeforePrompt = activeJobs.size();
            
            while (prepromptIterator.hasNext()) {
                BackgroundJob job = prepromptIterator.next();
                if (!job.process.isAlive()) {
                    String marker = " ";
                    if (preIndex == totalJobsBeforePrompt - 1) {
                        marker = "+";
                    } else if (preIndex == totalJobsBeforePrompt - 2) {
                        marker = "-";
                    }
                    
                    String statusField = String.format("%-24s", "Done");
                    String displayCmd = job.command;
                    if (displayCmd.endsWith(" &")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 2);
                    } else if (displayCmd.endsWith("&")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 1);
                    }
                    System.out.println("[" + job.id + "] " + marker + "  " + statusField + displayCmd);
                    prepromptIterator.remove();
                }
                preIndex++;
            }

            // 2. Prompt display
            System.out.print("$ ");
            System.out.flush();

            if (!scanner.hasNextLine()) {
                break;
            }
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            List<String> argsList = parseArguments(input);
            if (argsList.isEmpty()) {
                continue;
            }

            // Check if a pipeline operator '|' is present
            if (argsList.contains("|")) {
                executePipeline(argsList);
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

            executeSingleCommand(finalArgs, System.in, outStream, errStream, isBackground, input, outputFile, appendMode, isStdoutRedirected, isStderrRedirected);

            if (isStdoutRedirected) {
                outStream.close();
            }
            if (isStderrRedirected) {
                errStream.close();
            }
        }
    }

    private static boolean isBuiltin(String command) {
        return command.equals("exit") || command.equals("echo") || command.equals("pwd") ||
               command.equals("jobs") || command.equals("cd") || command.equals("type");
    }

    private static void executeSingleCommand(List<String> finalArgs, InputStream inStream, PrintStream outStream, PrintStream errStream, 
                                             boolean isBackground, String originalInput, File outputFile, boolean appendMode, 
                                             boolean isStdoutRedirected, boolean isStderrRedirected) {
        String command = finalArgs.get(0);

        if (command.equals("exit")) {
            System.exit(0);
        } else if (command.equals("echo")) {
            List<String> echoArgs = finalArgs.subList(1, finalArgs.size());
            outStream.println(String.join(" ", echoArgs));
        } else if (command.equals("pwd")) {
            outStream.println(currentDirectory);
        } else if (command.equals("jobs")) {
            int totalJobs = activeJobs.size();
            Iterator<BackgroundJob> jobsIterator = activeJobs.iterator();
            int idx = 0;
            
            while (jobsIterator.hasNext()) {
                BackgroundJob job = jobsIterator.next();
                String marker = " ";
                if (idx == totalJobs - 1) {
                    marker = "+";
                } else if (idx == totalJobs - 2) {
                    marker = "-";
                }

                if (!job.process.isAlive()) {
                    String statusField = String.format("%-24s", "Done");
                    String displayCmd = job.command;
                    if (displayCmd.endsWith(" &")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 2);
                    } else if (displayCmd.endsWith("&")) {
                        displayCmd = displayCmd.substring(0, displayCmd.length() - 1);
                    }
                    outStream.println("[" + job.id + "] " + marker + "  " + statusField + displayCmd);
                    jobsIterator.remove();
                } else {
                    String statusField = String.format("%-24s", "Running");
                    outStream.println("[" + job.id + "] " + marker + "  " + statusField + job.command);
                }
                idx++;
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
            if (finalArgs.size() < 2) return;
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
                    
                    if (inStream == System.in) {
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                    }
                    if (outStream == System.out) {
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                    } else if (isStdoutRedirected && outputFile != null) {
                        if (appendMode) pb.redirectOutput(ProcessBuilder.Redirect.appendTo(outputFile));
                        else pb.redirectOutput(ProcessBuilder.Redirect.to(outputFile));
                    }
                    if (errStream == System.err) {
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                    } else if (isStderrRedirected && outputFile != null) {
                        if (appendMode) pb.redirectError(ProcessBuilder.Redirect.appendTo(outputFile));
                        else pb.redirectError(ProcessBuilder.Redirect.to(outputFile));
                    }
                    
                    Process process = pb.start();
                    
                    Thread inputThread = null;
                    if (inStream != System.in) {
                        inputThread = new Thread(() -> {
                            try (OutputStream os = process.getOutputStream()) {
                                inStream.transferTo(os);
                            } catch (IOException e) {}
                        });
                        inputThread.start();
                    }

                    Thread outputThread = null;
                    if (outStream != System.out && !isStdoutRedirected) {
                        outputThread = new Thread(() -> {
                            try (InputStream is = process.getInputStream()) {
                                is.transferTo(outStream);
                                outStream.flush();
                            } catch (IOException e) {}
                        });
                        outputThread.start();
                    }

                    if (isBackground) {
                        int nextJobId = getNextAvailableJobId();
                        System.out.println("[" + nextJobId + "] " + process.pid());
                        activeJobs.add(new BackgroundJob(nextJobId, process.pid(), originalInput, process));
                    } else {
                        process.waitFor();
                        if (inputThread != null) inputThread.join();
                        if (outputThread != null) outputThread.join();
                    }
                } catch (Exception e) {
                    errStream.println(command + ": command not found");
                }
            } else {
                errStream.println(command + ": command not found");
            }
        }
    }

    private static void executePipeline(List<String> argsList) {
        List<List<String>> commands = new ArrayList<>();
        List<String> currentCmd = new ArrayList<>();
        
        for (String arg : argsList) {
            if (arg.equals("|")) {
                commands.add(currentCmd);
                currentCmd = new ArrayList<>();
            } else {
                currentCmd.add(arg);
            }
        }
        commands.add(currentCmd);

        // Optimization optimization shortcut: If it's only external binaries, let ProcessBuilder stream natively
        boolean allExternal = true;
        for (List<String> cmd : commands) {
            if (!cmd.isEmpty() && isBuiltin(cmd.get(0))) {
                allExternal = false;
                break;
            }
        }

        if (allExternal) {
            try {
                List<ProcessBuilder> builders = new ArrayList<>();
                for (List<String> cmd : commands) {
                    ProcessBuilder pb = new ProcessBuilder(cmd);
                    pb.directory(new File(currentDirectory));
                    builders.add(pb);
                }
                builders.get(0).redirectInput(ProcessBuilder.Redirect.INHERIT);
                builders.get(builders.size() - 1).redirectOutput(ProcessBuilder.Redirect.INHERIT);
                
                List<Process> pipeline = ProcessBuilder.startPipeline(builders);
                pipeline.get(pipeline.size() - 1).waitFor();
                return;
            } catch (Exception e) {
                System.err.println("Pipeline execution failed");
                return;
            }
        }

        // Fallback buffer cascade for commands involving mixed built-ins
        InputStream currentIn = System.in;
        for (int i = 0; i < commands.size(); i++) {
            List<String> cmdArgs = commands.get(i);
            boolean isLast = (i == commands.size() - 1);

            try {
                if (isLast) {
                    executeSingleCommand(cmdArgs, currentIn, System.out, System.err, false, "", null, false, false, false);
                } else {
                    ByteArrayOutputStream pipeOut = new ByteArrayOutputStream();
                    PrintStream pStream = new PrintStream(pipeOut);
                    
                    executeSingleCommand(cmdArgs, currentIn, pStream, System.err, false, "", null, false, false, false);
                    pStream.flush();
                    
                    currentIn = new ByteArrayInputStream(pipeOut.toByteArray());
                }
            } catch (Exception e) {
                System.err.println("Pipeline error");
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