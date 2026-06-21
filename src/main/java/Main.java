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
            String input = scanner.nextLine();

            // Step 3: Handle commands
            if (input.equals("exit 0") || input.equals("exit")) {
                break; // Terminate the shell immediately
            } else if (input.startsWith("echo ")) {
                // Extract and print everything after "echo "
                String message = input.substring(5);
                System.out.println(message);
            } else {
                // Handle invalid commands
                System.out.println(input + ": command not found");
            }
        }
    }
}