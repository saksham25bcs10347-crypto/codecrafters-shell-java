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

            // Step 3: Print the error message for the command
            System.out.println(input + ": command not found");
        }
    }
}