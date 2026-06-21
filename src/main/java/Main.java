import java.io.File;
import java.nio.file.Path;
import java.nio.file.Paths;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);
        
        // Track the current working directory manually for our shell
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

            // Split input by space to separate the command and its arguments
            String[] parts = input.split(" ");
            String command = parts[0];

            if (command.equals("exit")) {
                if (parts.length > 1 && parts[1].equals("0")) {
                    break;
                }
                break;
            } else if (command.equals("echo")) {
                String message = input.substring(5);
                System.out.println(message);
            } else if (command.equals("pwd")) {
                System.out.println(currentDirectory);
            } else if (command.equals("cd")) {
                if (parts.length > 1) {
                    String targetPath = input.substring(3).trim();
                    File targetDir;

                    // Handle the ~ shorthand for the user's home directory
                    if (targetPath.equals("~")) {
                        String homeDir = System.getenv("HOME");
                        if (homeDir == null) {
                            homeDir = System.getProperty("user.home");
                        }
                        targetDir = new File(homeDir);
                    } else if (targetPath.startsWith("/")) {
                        // Absolute path
                        targetDir = new File(targetPath);
                    } else {
                        // Relative path
                        targetDir = new File(currentDirectory, targetPath);
                    }
                    
                    // Normalize the path to clean up any '.' or '..' references safely
                    Path normalizedPath = Paths.get(targetDir.getAbsolutePath()).normalize();
                    File finalDir = normalizedPath.toFile();

                    // Check if the resolved directory actually exists
                    if (finalDir.exists() && finalDir.isDirectory()) {
                        currentDirectory = finalDir.getAbsolutePath();
                    } else {
                        System.out.println("cd: " + targetPath + ": No such file or directory");
                    }
                }
            } else if (command.equals("type")) {
                if (parts.length < 2) {
                    continue;
                }
                String arg = parts[1];
                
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
                        List<String> commandList = new ArrayList<>();
                        commandList.add(command); 
                        for (int i = 1; i < parts.length; i++) {
                            commandList.add(parts[i]);
                        }

                        ProcessBuilder pb = new ProcessBuilder(commandList);
                        pb.directory(new File(currentDirectory));
                        pb.redirectInput(ProcessBuilder.Redirect.INHERIT);
                        pb.redirectOutput(ProcessBuilder.Redirect.INHERIT);
                        pb.redirectError(ProcessBuilder.Redirect.INHERIT);
                        
                        Process process = pb.start();
                        process.waitFor();
                    } catch (Exception e) {
                        System.out.println(command + ": command not found");
                    }
                } else {
                    System.out.println(command + ": command not found");
                }
            }
        }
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