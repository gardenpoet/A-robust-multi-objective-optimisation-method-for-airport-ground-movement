package qpptwfuzzy;

public class CpuCheck {
    public static void main(String[] args) {
        int cores = Runtime.getRuntime().availableProcessors();
        System.out.println("当前机器的 CPU 逻辑核心数为: " + cores);
    }
}