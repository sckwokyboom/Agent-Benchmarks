package demo;

public class Calculator {
    public int add3(int a, int b, int c) {
        return a + b + c;
    }

    public String join3(String a, String b, String c) {
        return a + ":" + b + ":" + c;
    }

    public int max3(int a, int b, int c) {
        return Math.max(a, Math.max(b, c));
    }
}
