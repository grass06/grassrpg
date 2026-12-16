package dev.minigame.world;

import java.util.Random;

/** Smooth random numbers: Perlin noise in two and three dimensions, roughly -1 to 1. Safe to share between threads. */
final class Noise {

    private final byte[] perm = new byte[512];

    Noise(long seed) {
        Random rng = new Random(seed * 0x9E3779B97F4A7C15L + 0x632BE5ABL);
        byte[] p = new byte[256];
        for (int i = 0; i < 256; i++) {
            p[i] = (byte) i;
        }
        for (int i = 255; i > 0; i--) {
            int j = rng.nextInt(i + 1);
            byte t = p[i];
            p[i] = p[j];
            p[j] = t;
        }
        for (int i = 0; i < 512; i++) {
            perm[i] = p[i & 255];
        }
    }

    private int at(int i) {
        return perm[i & 511] & 255;
    }

    private static double fade(double t) {
        return t * t * t * (t * (t * 6 - 15) + 10);
    }

    private static double lerp(double t, double a, double b) {
        return a + t * (b - a);
    }

    private static double grad(int hash, double x, double y) {
        return switch (hash & 7) {
            case 0 -> x + y;
            case 1 -> x - y;
            case 2 -> -x + y;
            case 3 -> -x - y;
            case 4 -> x * 1.414;
            case 5 -> -x * 1.414;
            case 6 -> y * 1.414;
            default -> -y * 1.414;
        };
    }

    double at(double x, double y) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        double xf = x - xi;
        double yf = y - yi;
        int a = at((xi & 255)) + (yi & 255);
        int b = at((xi & 255) + 1) + (yi & 255);
        double u = fade(xf);
        double v = fade(yf);
        return lerp(v, lerp(u, grad(at(a), xf, yf), grad(at(b), xf - 1, yf)),
                lerp(u, grad(at(a + 1), xf, yf - 1), grad(at(b + 1), xf - 1, yf - 1)));
    }

    /** Several layers of ever finer noise. */
    double layered(double x, double y, int layers) {
        double sum = 0;
        double size = 1;
        double total = 0;
        for (int i = 0; i < layers; i++) {
            sum += at(x + i * 37.3, y - i * 91.7) * size;
            total += size;
            size /= 2;
            x *= 2;
            y *= 2;
        }
        return sum / total * 1.3;
    }

    private static double grad(int hash, double x, double y, double z) {
        int h = hash & 15;
        double u = h < 8 ? x : y;
        double v = h < 4 ? y : h == 12 || h == 14 ? x : z;
        return ((h & 1) == 0 ? u : -u) + ((h & 2) == 0 ? v : -v);
    }

    double at(double x, double y, double z) {
        int xi = (int) Math.floor(x);
        int yi = (int) Math.floor(y);
        int zi = (int) Math.floor(z);
        double xf = x - xi;
        double yf = y - yi;
        double zf = z - zi;
        xi &= 255;
        yi &= 255;
        zi &= 255;
        double u = fade(xf);
        double v = fade(yf);
        double w = fade(zf);
        int a = at(xi) + yi;
        int aa = at(a) + zi;
        int ab = at(a + 1) + zi;
        int b = at(xi + 1) + yi;
        int ba = at(b) + zi;
        int bb = at(b + 1) + zi;
        return lerp(w,
                lerp(v, lerp(u, grad(at(aa), xf, yf, zf), grad(at(ba), xf - 1, yf, zf)),
                        lerp(u, grad(at(ab), xf, yf - 1, zf), grad(at(bb), xf - 1, yf - 1, zf))),
                lerp(v, lerp(u, grad(at(aa + 1), xf, yf, zf - 1), grad(at(ba + 1), xf - 1, yf, zf - 1)),
                        lerp(u, grad(at(ab + 1), xf, yf - 1, zf - 1), grad(at(bb + 1), xf - 1, yf - 1, zf - 1))));
    }
}
