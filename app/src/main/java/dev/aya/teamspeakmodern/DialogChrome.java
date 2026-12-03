package dev.aya.teamspeakmodern;

import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.PixelFormat;
import android.graphics.Rect;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.InsetDrawable;
import android.graphics.drawable.LayerDrawable;
import android.graphics.drawable.RippleDrawable;
import android.text.TextUtils;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.Spinner;
import android.widget.TextView;

import static dev.aya.teamspeakmodern.TeamSpeakStyle.dp;
import static dev.aya.teamspeakmodern.TeamSpeakStyle.shape;

final class DialogChrome {
    private DialogChrome() {}

    static Rect paddingOf(Drawable original) {
        Rect padding = new Rect();
        if (original != null) {
            original.getPadding(padding);
        }
        return padding;
    }

    static Drawable panel(View view, ThemePalette palette, Rect insets, boolean floating) {
        GradientDrawable panel = shape(view, palette.dialog, floating ? palette.radius + 4 : 0);
        if (floating) {
            panel.setStroke(dp(view, 1), palette.dialogOutline);
        }
        if (insets.left != 0 || insets.top != 0 || insets.right != 0 || insets.bottom != 0) {
            return new InsetDrawable(panel, insets.left, insets.top, insets.right, insets.bottom);
        }
        return panel;
    }

    static boolean isContainer(int id) {
        switch (id) {
            case android.R.id.content:
            case Target.ALERT_CONTAINER:
            case Target.ALERT_HEADER:
            case Target.ALERT_CONTENT:
            case Target.ALERT_CUSTOM:
            case Target.ALERT_BUTTONS:
            case Target.CUSTOM_ALERT_CONTENT:
            case Target.CUSTOM_ALERT_BUTTONS:
                return true;
            default:
                return false;
        }
    }

    static void styleSpinner(Spinner spinner, ThemePalette palette) {
        int radius = Math.max(8, palette.radius - 8);
        GradientDrawable field = shape(spinner, palette.light ? palette.card : palette.background, radius);
        field.setStroke(dp(spinner, 1), palette.dialogOutline);
        Drawable arrow = new Chevron(palette.secondary, dp(spinner, 2));
        LayerDrawable layers = new LayerDrawable(new Drawable[]{field, arrow});
        layers.setLayerSize(1, dp(spinner, 16), dp(spinner, 16));
        layers.setLayerGravity(1, Gravity.END | Gravity.CENTER_VERTICAL);
        layers.setLayerInsetRelative(1, 0, 0, dp(spinner, 11), 0);
        spinner.setBackgroundTintList(null);
        spinner.setBackground(new RippleDrawable(palette.ripple, layers,
                shape(spinner, Color.WHITE, radius)));
        spinner.setPaddingRelative(dp(spinner, 12), dp(spinner, 6), dp(spinner, 34), dp(spinner, 6));
        spinner.setMinimumHeight(dp(spinner, 48));
        spinner.setGravity(Gravity.START | Gravity.CENTER_VERTICAL);
    }

    static void styleSelection(TextView selection) {
        selection.setTextSize(15);
        selection.setSingleLine(false);
        selection.setMaxLines(2);
        selection.setEllipsize(TextUtils.TruncateAt.END);
        selection.setPaddingRelative(0, selection.getPaddingTop(), 0, selection.getPaddingBottom());
    }

    static void styleAudioBody(ScrollView root) {
        View column = root.getChildAt(0);
        ViewGroup.MarginLayoutParams size = (ViewGroup.MarginLayoutParams) column.getLayoutParams();
        int margin = dp(root, 20);
        if (size.getMarginStart() != margin || size.getMarginEnd() != margin) {
            size.setMarginStart(margin);
            size.setMarginEnd(margin);
            column.setLayoutParams(size);
        }
    }

    static void styleAudioRow(LinearLayout row) {
        ViewGroup.LayoutParams rowSize = row.getLayoutParams();
        if (rowSize.height != ViewGroup.LayoutParams.WRAP_CONTENT) {
            rowSize.height = ViewGroup.LayoutParams.WRAP_CONTENT;
            row.setLayoutParams(rowSize);
        }
        int id = row.getId();
        boolean labels = id == Target.AUDIO_ROWS_FIRST + 1 || id == Target.AUDIO_ROWS_FIRST + 3;
        row.setPaddingRelative(0, dp(row, labels ? 10 : 4), 0, dp(row, labels ? 0 : 5));
        for (int i = 0; i < row.getChildCount(); i++) {
            View cell = row.getChildAt(i);
            LinearLayout.LayoutParams size = (LinearLayout.LayoutParams) cell.getLayoutParams();
            int start = i == 0 ? 0 : dp(row, 10);
            if (size.width != 0 || size.height != ViewGroup.LayoutParams.WRAP_CONTENT
                    || size.weight != 1 || size.getMarginStart() != start) {
                size.width = 0;
                size.height = ViewGroup.LayoutParams.WRAP_CONTENT;
                size.weight = 1;
                size.setMarginStart(start);
                cell.setLayoutParams(size);
            }
        }
    }

    static void spaceAction(View view) {
        if (!(view.getParent() instanceof ViewGroup)
                || !(view.getLayoutParams() instanceof ViewGroup.MarginLayoutParams)) {
            return;
        }
        ViewGroup parent = (ViewGroup) view.getParent();
        int id = parent.getId();
        if (id != Target.ALERT_BUTTONS && id != Target.CUSTOM_ALERT_BUTTONS) {
            return;
        }
        ViewGroup.MarginLayoutParams layout = (ViewGroup.MarginLayoutParams) view.getLayoutParams();
        int margin = dp(view, 8);
        if (layout.getMarginStart() < margin) {
            layout.setMarginStart(margin);
            view.setLayoutParams(layout);
        }
    }

    private static final class Chevron extends Drawable {
        private final Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        private final Path path = new Path();

        Chevron(int color, int stroke) {
            paint.setColor(color);
            paint.setStyle(Paint.Style.STROKE);
            paint.setStrokeWidth(stroke);
            paint.setStrokeCap(Paint.Cap.ROUND);
            paint.setStrokeJoin(Paint.Join.ROUND);
        }

        @Override
        protected void onBoundsChange(Rect bounds) {
            float x = bounds.exactCenterX();
            float y = bounds.exactCenterY();
            float half = bounds.width() * 0.28f;
            path.reset();
            path.moveTo(x - half, y - half * 0.4f);
            path.lineTo(x, y + half * 0.6f);
            path.lineTo(x + half, y - half * 0.4f);
        }

        @Override
        public void draw(Canvas canvas) {
            canvas.drawPath(path, paint);
        }

        @Override
        public void setAlpha(int alpha) {
            paint.setAlpha(alpha);
        }

        @Override
        public void setColorFilter(ColorFilter filter) {
            paint.setColorFilter(filter);
        }

        @Override
        public int getOpacity() {
            return PixelFormat.TRANSLUCENT;
        }
    }
}
