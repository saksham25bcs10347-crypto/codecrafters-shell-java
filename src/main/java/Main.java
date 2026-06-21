import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        // Step 1: Print the prompt and flush the output
        System.out.print("$ ");
        System.out.flush();

        // Step 2: Read the user's input
        Scanner scanner = new Scanner(System.in);
        String input = scanner.nextLine();

        // Step 3: Print the error message for the invalid command
        System.out.println(input + ": command not found");
    }
}