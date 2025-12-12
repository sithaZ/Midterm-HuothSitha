package Task2;

import java.util.Scanner;

public class Exercise2 {
    public static void main(String[] args) {
        try (Scanner scanner = new Scanner(System.in)) {

            System.out.print("Enter maximum count: ");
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

            Runnable task1 = () -> sharedCounter.runTask(1);
            Runnable task2 = () -> sharedCounter.runTask(2);
            Runnable task3 = () -> sharedCounter.runTask(3);

            Thread t1 = Thread.ofVirtual().name("Thread-1").start(task1);
            Thread t2 = Thread.ofVirtual().name("Thread-2").start(task2);
            Thread t3 = Thread.ofVirtual().name("Thread-3").start(task3);

            t1.join();
            t2.join();
            t3.join();

        } catch (InterruptedException e) {
            e.printStackTrace();
        }
    }
}