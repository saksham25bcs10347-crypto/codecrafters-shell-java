import java.util.Scanner;

public class Main {
    public static void main(String[] args) throws Exception {
        // Unbuffered stdout is required for the prompt to appear correctly
        System.out.print("$ ");
        System.out.flush();

        // Wait for user input (required so the shell stays open for the test runner)
        Scanner scanner = new Scanner(System.in);
        scanner.nextLine();
    }
}