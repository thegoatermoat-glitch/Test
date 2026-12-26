package app.roundcloud;

/** Works out where everything goes on a round screen. Plain Java, so it can be tested anywhere. */
final class Geometry {
    /** Square page for menus and signing in. */
    static final int BROWSE = 0;
    /** Whole 16:9 game visible, touching the edge of the circle. */
    static final int FIT = 1;
    /** Game fills the circle. The sides are cut off; the crown pans across. */
    static final int FILL = 2;

    static final int MODE = 0, HOME = 1, BACK = 2, RELOAD = 3, BUTTONS = 4;

    static final float ASPECT = 16f / 9f;
    /** Page width in browse view, in CSS pixels. Lower = bigger text. */
    static final float BROWSE_CSS_WIDTH = 360f;

    private static final double BROWSE_SIDE = 0.68;

    private Geometry() {}

    /** Page box as {left, top, right, bottom}. pan runs from -1 (left end) to 1 (right end). */
    static int[] page(int mode, int w, int h, float pan) {
        double d = Math.min(w, h);
        double pw;
        double ph;
        double shift = 0;
        if (mode == BROWSE) {
            pw = ph = d * BROWSE_SIDE;
        } else if (mode == FIT) {
            ph = d / Math.sqrt(1 + ASPECT * ASPECT);
            pw = ph * ASPECT;
        } else {
            ph = d;
            pw = d * ASPECT;
            shift = -clamp(pan) * (pw - d) / 2;
        }
        // Round down so corners never cross the edge.
        int iw = (int) pw;
        int ih = (int) ph;
        int left = (int) Math.round((w - iw) / 2.0 + shift);
        int top = (h - ih) / 2;
        return new int[] {left, top, left + iw, top + ih};
    }

    /** Button box, or null when that button is hidden in this view. */
    static int[] button(int mode, int which, int w, int h) {
        double d = Math.min(w, h);
        double angle; // degrees clockwise from 12 o'clock
        double radius;
        double size;
        if (mode == BROWSE) {
            angle = new double[] {0, 180, 270, 90}[which];
            size = d * 0.145;
            radius = d * 0.42;
        } else if (mode == FIT) {
            angle = new double[] {20, 160, 340, 200}[which];
            size = d * 0.16;
            radius = d * 0.37;
        } else {
            if (which != MODE) return null;
            angle = 180;
            size = d * 0.13;
            radius = d * 0.42;
        }
        double a = Math.toRadians(angle);
        double cx = w / 2.0 + radius * Math.sin(a);
        double cy = h / 2.0 - radius * Math.cos(a);
        int s = (int) size;
        int left = (int) Math.round(cx - s / 2.0);
        int top = (int) Math.round(cy - s / 2.0);
        return new int[] {left, top, left + s, top + s};
    }

    /** Device pixels per CSS pixel, so the site sees a phone-sized page on any watch. */
    static float density(int w, int h) {
        return (float) (Math.min(w, h) * BROWSE_SIDE / BROWSE_CSS_WIDTH);
    }

    static float clamp(float pan) {
        return Math.max(-1f, Math.min(1f, pan));
    }
}