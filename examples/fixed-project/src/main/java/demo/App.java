package demo;

public class App {
    public static void main(String[] args) {
        Calculator calculator = new Calculator();
        int r1 = calculator.add3(1, 2, 3);
        int r2 = calculator.max3(4, 7, 5);
        String s = calculator.join3("a", "b", "c");

        if (r1 > 0 && r2 > 0) {
            System.out.println(s + " => " + r1 + "," + r2);
        }

        printStats(calculator, r1, r2, s);
    }

    private static void printStats(Calculator calculator, int r1, int r2, String s) {
        int total = calculator.add3(r1, r2, s.length());
        String msg = calculator.join3("total", String.valueOf(total), "done");
        System.out.println(msg);
    }
}
