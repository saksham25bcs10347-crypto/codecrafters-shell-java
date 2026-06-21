import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        Scanner scanner = new Scanner(System.in);

        // Run an infinite loop to keep the REPL active
        while (true) {
            // Step 1: Print the prompt and flush the output
            System.out.print("$ ");
            System.out.flush();

            // Step 2: Read the user's input
            String input = scanner.nextLine().trim();

            if (input.isEmpty()) {
                continue;
            }

            // Step 3: Handle commands
            if (input.equals("exit 0") || input.equals("exit")) {
                break; // Terminate the shell immediately
            } else if (input.startsWith("echo ")) {
                // Extract and print everything after "echo "
                String message = input.substring(5);
                System.out.println(message);
            } else if (input.startsWith("type ")) {
                // Extract the command argument to check
                String arg = input.substring(5).trim();
                
                // Check if the argument is a known builtin
                if (arg.equals("echo") || arg.equals("exit") || arg.equals("type")) {
                    System.out.println(arg + " is a shell builtin");
                } else {
                    System.out.println(arg + ": not found");
                }
            } else {
                // Handle invalid commands
                System.out.println(input + ": command not found");
            }
        }
    }
}