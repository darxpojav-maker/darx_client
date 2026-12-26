package dev.darx;

public class Setting {
    enum Type { BOOL, NUMBER, TEXT }
    final String name;
    final Type type;
    double min, max, step;
    volatile String value;

    private Setting(String name, Type type, String value) {
        this.name = name; this.type = type; this.value = value;
    }
    static Setting bool(String n, boolean v) { return new Setting(n, Type.BOOL, Boolean.toString(v)); }
    static Setting text(String n, String v) { return new Setting(n, Type.TEXT, v); }
    static Setting number(String n, double v, double min, double max, double step) {
        Setting s = new Setting(n, Type.NUMBER, Double.toString(v));
        s.min = min; s.max = max; s.step = step;
        return s;
    }
    boolean on() { return Boolean.parseBoolean(value); }
    double num() {
        try { return Math.max(min, Math.min(max, Double.parseDouble(value))); }
        catch (NumberFormatException e) { return min; }
    }
    int integer() { return (int) Math.round(num()); }
    void set(double v) {
        double snapped = Math.round(v / step) * step;
        value = Double.toString(Math.max(min, Math.min(max, snapped)));
    }
}
