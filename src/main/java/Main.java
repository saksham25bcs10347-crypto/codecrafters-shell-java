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

            // Step 3: Check if the command is "exit 0" or "exit"
            if (input.equals("exit 0") || input.equals("exit")) {
                break; // Terminate the shell immediately
            }

            // Step 4: Handle invalid commands
            System.out.println(input + ": command not found");
        }
    }
}