// Modified by lavinhoque33, 2026-12-04
package app.morphe.extension.shared.settings.preference;

import android.content.Context;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.Drawable;

import app.morphe.extension.shared.utils.BaseThemeUtils;

/** A settings choice tile, at the glyph's usual size and on the active app background. */
public final class IconPreviewTile {
    private IconPreviewTile() { }

    public interface Content {
        void draw(Canvas canvas, int size);
    }

    public static Drawable render(Context context, Content content) {
        float density = context.getResources().getDisplayMetrics().density;
        int size = Math.round(48 * density);
        float radius = size * 0.22f;
        Bitmap bitmap = Bitmap.createBitmap(size, size, Bitmap.Config.ARGB_8888);
        Canvas canvas = new Canvas(bitmap);
        Paint paint = new Paint(Paint.ANTI_ALIAS_FLAG);
        paint.setColor(BaseThemeUtils.getAppBackgroundColor());
        canvas.drawRoundRect(0, 0, size, size, radius, radius, paint);
        content.draw(canvas, size);

        float inset = density / 2;
        paint.setStyle(Paint.Style.STROKE);
        paint.setStrokeWidth(density);
        paint.setColor((BaseThemeUtils.getAppForegroundColor() & 0x00FFFFFF) | 0x66000000);
        canvas.drawRoundRect(inset, inset, size - inset, size - inset, radius - inset, radius - inset, paint);
        return new BitmapDrawable(context.getResources(), bitmap);
    }
}
