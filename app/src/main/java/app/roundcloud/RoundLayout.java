package app.roundcloud;

import android.content.Context;
import android.graphics.Color;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.ImageButton;
import android.widget.ImageView;
import android.widget.TextView;

/** Places the page in the circle and the buttons around its edge. */
final class RoundLayout extends ViewGroup {
    private final View page;
    private final ImageButton[] buttons = new ImageButton[Geometry.BUTTONS];
    private final TextView message;
    private int mode = Geometry.BROWSE;
    private float pan;

    RoundLayout(Context context, View page) {
        super(context);
        this.page = page;
        setBackgroundColor(Color.BLACK);
        addView(page);

        int[] icons = {R.drawable.ic_mode, R.drawable.ic_home, R.drawable.ic_back, R.drawable.ic_reload};
        int[] labels = {R.string.view_mode, R.string.home, R.string.back, R.string.reload};
        for (int i = 0; i < buttons.length; i++) {
            ImageButton b = new ImageButton(context);
            b.setImageResource(icons[i]);
            b.setBackgroundResource(R.drawable.button_bg);
            b.setContentDescription(context.getString(labels[i]));
            b.setScaleType(ImageView.ScaleType.FIT_CENTER);
            // Keep keyboard focus on the page when a button is tapped.
            b.setFocusable(false);
            buttons[i] = b;
            addView(b);
        }

        message = new TextView(context);
        message.setTextColor(Color.WHITE);
        message.setBackgroundColor(Color.BLACK);
        message.setGravity(Gravity.CENTER);
        addView(message);
    }

    void onButton(int which, Runnable action) {
        buttons[which].setOnClickListener(v -> action.run());
    }

    int mode() {
        return mode;
    }

    void setMode(int newMode) {
        mode = newMode;
        pan = 0;
        for (int i = 0; i < buttons.length; i++) {
            boolean shown = Geometry.button(mode, i, 100, 100) != null;
            buttons[i].setVisibility(shown ? VISIBLE : GONE);
        }
        // In fill view the button sits on top of the game, so make it faint.
        buttons[Geometry.MODE].setAlpha(mode == Geometry.FILL ? 0.4f : 1f);
        requestLayout();
    }

    void panBy(float amount) {
        pan = Geometry.clamp(pan + amount);
        requestLayout();
    }

    void showMessage(int text) {
        message.setText(text);
        message.setVisibility(VISIBLE);
    }

    void hideMessage() {
        message.setVisibility(GONE);
    }

    @Override
    protected void onMeasure(int widthSpec, int heightSpec) {
        int w = MeasureSpec.getSize(widthSpec);
        int h = MeasureSpec.getSize(heightSpec);
        setMeasuredDimension(w, h);
        measureTo(page, Geometry.page(mode, w, h, pan));
        measureTo(message, Geometry.page(Geometry.FIT, w, h, 0));
        for (int i = 0; i < buttons.length; i++) {
            int[] box = Geometry.button(mode, i, w, h);
            if (box != null) measureTo(buttons[i], box);
        }
    }

    @Override
    protected void onLayout(boolean changed, int l, int t, int r, int b) {
        int w = r - l;
        int h = b - t;
        place(page, Geometry.page(mode, w, h, pan));
        place(message, Geometry.page(Geometry.FIT, w, h, 0));
        for (int i = 0; i < buttons.length; i++) {
            int[] box = Geometry.button(mode, i, w, h);
            if (box == null) continue;
            int pad = (box[2] - box[0]) / 4;
            buttons[i].setPadding(pad, pad, pad, pad);
            place(buttons[i], box);
        }
    }

    private static void measureTo(View v, int[] box) {
        v.measure(
                MeasureSpec.makeMeasureSpec(box[2] - box[0], MeasureSpec.EXACTLY),
                MeasureSpec.makeMeasureSpec(box[3] - box[1], MeasureSpec.EXACTLY));
    }

    private static void place(View v, int[] box) {
        v.layout(box[0], box[1], box[2], box[3]);
    }
}