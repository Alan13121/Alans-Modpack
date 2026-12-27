package dev.alan.cultivation.talisman;

import java.util.ArrayList;
import java.util.List;

/** One line drawn without lifting the brush, in units of the paper ({@link #WIDTH} by {@link #HEIGHT}, y grows downwards). */
public record Stroke(List<Point> points) {
    public static final int WIDTH = 110, HEIGHT = 184;

    public record Point(double x, double y) {
        public double to(Point other) { return Math.hypot(other.x - x, other.y - y); }
        Point towards(Point other, double share) { return new Point(x + (other.x - x) * share, y + (other.y - y) * share); }
    }

    public Stroke { points = List.copyOf(points); }

    /** Straight from corner to corner: x, y, x, y and so on. */
    static Stroke line(double... at) {
        var points = new ArrayList<Point>();
        for (int i = 0; i < at.length; i += 2) points.add(new Point(at[i], at[i + 1]));
        return new Stroke(points);
    }

    /** Smoothly through all of these. */
    static Stroke curve(double... at) {
        var knots = line(at).points;
        var points = new ArrayList<Point>();
        int last = knots.size() - 1;
        for (int i = 0; i < last; i++) {
            Point a = knots.get(Math.max(0, i - 1)), b = knots.get(i), c = knots.get(i + 1), d = knots.get(Math.min(last, i + 2));
            for (int step = 0; step < 12; step++) {
                double t = step / 12.0;
                points.add(new Point(spline(a.x, b.x, c.x, d.x, t), spline(a.y, b.y, c.y, d.y, t)));
            }
        }
        points.add(knots.get(last));
        return new Stroke(points);
    }

    private static double spline(double a, double b, double c, double d, double t) {
        return 0.5 * (2 * b + (c - a) * t + (2 * a - 5 * b + 4 * c - d) * t * t + (3 * b - a - 3 * c + d) * t * t * t);
    }

    /** From the middle outwards. */
    static Stroke spiral(double x, double y, double inner, double outer, double turns) {
        var points = new ArrayList<Point>();
        int steps = (int) (turns * 28);
        for (int i = 0; i <= steps; i++) {
            double share = i / (double) steps, r = inner + (outer - inner) * share, angle = share * turns * Math.PI * 2;
            points.add(new Point(x + Math.cos(angle) * r, y + Math.sin(angle) * r));
        }
        return new Stroke(points);
    }

    public double length() {
        double sum = 0;
        for (int i = 1; i < points.size(); i++) sum += points.get(i - 1).to(points.get(i));
        return sum;
    }

    /** The place this share of the way along, 0 to 1. */
    public Point at(double share) {
        double left = Math.clamp(share, 0, 1) * length();
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1), b = points.get(i);
            double step = a.to(b);
            if (left <= step && step > 0) return a.towards(b, left / step);
            left -= step;
        }
        return points.getLast();
    }

    /** Places at even distances of about this much, so that it does not matter how fast the hand was. */
    List<Point> even(double gap) {
        double length = length();
        int steps = Math.max(1, (int) Math.ceil(length / gap));
        var all = new ArrayList<Point>(steps + 1);
        all.add(points.getFirst());
        // Walks along once instead of asking at() for every place.
        double done = 0;
        int next = 1;
        for (int i = 1; i < points.size() && next < steps; i++) {
            Point a = points.get(i - 1), b = points.get(i);
            double step = a.to(b);
            while (next < steps && step > 0 && done + step >= length * next / steps) all.add(a.towards(b, (length * next++ / steps - done) / step));
            done += step;
        }
        all.add(points.getLast());
        return all;
    }

    /** How far this place is from the nearest part of the line. */
    double distance(Point p) {
        double best = p.to(points.getFirst());
        for (int i = 1; i < points.size(); i++) {
            Point a = points.get(i - 1), b = points.get(i);
            double dx = b.x - a.x, dy = b.y - a.y, square = dx * dx + dy * dy;
            if (square > 0) best = Math.min(best, p.to(a.towards(b, Math.clamp(((p.x - a.x) * dx + (p.y - a.y) * dy) / square, 0, 1))));
        }
        return best;
    }
}
