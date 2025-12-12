package Task1;
import java.util.Scanner;

public class Exercise1 {
    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {
            
            System.out.print("Enter the maximum count value: ");
            int N = 0;
            
            if (scanner.hasNextInt()) {
                N = scanner.nextInt();
            } else {
                System.out.println("Invalid input. Please enter an integer.");
                return;
            }

            
            if (N <= 1) {
                System.out.println("Error: N must be greater than 1.");
                return; 
            }
            

            
            SharedCounter sharedCounter = new SharedCounter(N);

           
            Runnable task1 = () -> sharedCounter.runTask(true);
            Runnable task2 = () -> sharedCounter.runTask(false);

            
            Thread t1 = Thread.ofVirtual().name("T1").start(task1);
            Thread t2 = Thread.ofVirtual().name("T2").start(task2);

           
            t1.join();
            t2.join();
            
        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}
