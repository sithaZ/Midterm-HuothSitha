package Task1;
public class SharedCounter {
    private int count = 0;
    private final int N;

    private boolean isThread1Turn = true;
    private boolean goingUp = true;
    private boolean finished = false;

    private final Object lock = new Object();

    public SharedCounter(int n) {
        this.N = n;
    }

    public void runTask(boolean isThread1) {
        try {
            while (true) {
                synchronized (lock) {

                    while ((isThread1 != isThread1Turn) && !finished) {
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

                    String name = isThread1 ? "Thread1" : "Thread2";
                    System.out.println(name + ": " + count);

                    if (!goingUp && count == 1) {
                        finished = true;
                        lock.notifyAll();
                        break;
                    }

                    isThread1Turn = !isThread1Turn;
                    lock.notifyAll();
                }
            }
        } catch (InterruptedException e) {
            Thread.currentThread().interrupt();
        }
    }
}