package volatileDemo;

public class WithoutVolatileDemo {

    private static boolean running = true;

    public static void main(String[] args) throws InterruptedException {
        Thread reader = new Thread(() -> {
            long iterations = 0;
            while (running) {
                iterations++;
            }
            System.out.println("Читатель: увидел running = false и вышел из цикла, итераций: " + iterations);
        });
        reader.setDaemon(true);
        reader.start();

        Thread.sleep(1000);

        Thread writer = new Thread(() -> {
            System.out.println("Писатель: выставляю running = false");
            running = false;
        });
        writer.start();
        writer.join();

        reader.join(3000);

        if (reader.isAlive()) {
            System.out.println("ТАЙМАУТ: читатель всё ещё в while (running)");
            System.out.println("Запись running = false не стала видна потоку-читателю");
        } else {
            System.out.println("Читатель всё же завершился: чтение не было вынесено из цикла");
        }
    }
}
