import java.io.File;
import java.io.BufferedReader;
import java.io.InputStreamReader;
import java.util.ArrayList;
import java.util.List;
import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        while (true) {
            System.out.print("$ ");
            System.out.flush();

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
                // Reconstruct the message after "echo "
                String message = input.substring(5);
                System.out.println(message);
            } else if (command.equals("type")) {
                if (parts.length < 2) {
                    continue;
                }
                String arg = parts[1];
                
                if (arg.equals("echo") || arg.equals("exit") || arg.equals("type")) {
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
                // If it's not a builtin, check if it's an executable in the PATH
                String executablePath = getPath(command);
                if (executablePath != null) {
                    try {
                        // Prepare the command list for ProcessBuilder
                        List<String> commandList = new ArrayList<>();
                        // Per CodeCrafters instructions, run using the command name directly
                        commandList.add(command); 
                        for (int i = 1; i < parts.length; i++) {
                            commandList.add(parts[i]);
                        }

                        // Run the external process and inherit its I/O streams
                        ProcessBuilder pb = new ProcessBuilder(commandList);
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

    // Helper method to look up a command executable in the PATH environment variable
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