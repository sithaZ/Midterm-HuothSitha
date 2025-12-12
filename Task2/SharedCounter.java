package Task2;

public class SharedCounter {
    private int count = 0;
    private final int N;

    private int turn = 1;

    private boolean goingUp = true;
    private boolean finished = false;

    private final Object lock = new Object();

    public SharedCounter(int n) {
        this.N = n;
    }

    /**
     * @param threadId
     */
    public void runTask(int threadId) {
        try {
            while (true) {
                synchronized (lock) {

                    while (turn != threadId && !finished) {
                        lock.wait();
                    }

                    if (finished)
                        break;

                    if (goingUp) {
                        count++;
                        if (count == N)
                            goingUp = false;
                    } else {
                        count--;
                    }

                    System.out.println("Thread-" + threadId + ": " + count);

                    if (!goingUp && count == 1) {
                        finished = true;
                        lock.notifyAll();
                        break;
                    }

                    turn++;
                    if (turn > 3)
                        turn = 1;

                    lock.notifyAll();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}