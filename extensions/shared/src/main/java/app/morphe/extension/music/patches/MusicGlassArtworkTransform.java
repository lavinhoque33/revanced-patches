/*
 * Copyright (C) 2026 lavinhoque33
 * Licensed under the GNU General Public License v3.0.
 * Modified by lavin33, 2026-12-04.
 * Written by lavinhoque33, 2026-12-30.
 */

package app.morphe.extension.music.patches;

import android.graphics.Rect;
import android.graphics.RectF;
import android.view.View;
import android.view.ViewGroup;

import androidx.annotation.Nullable;

/** Tracks the glass correction separately from the transforms Music writes during a drag. */
final class MusicGlassArtworkTransform {
    private final MusicGlassTranslationShift x = new MusicGlassTranslationShift();
    private final MusicGlassTranslationShift y = new MusicGlassTranslationShift();
    private final MusicGlassTranslationShift scaleX = new MusicGlassTranslationShift();
    private final MusicGlassTranslationShift scaleY = new MusicGlassTranslationShift();
    private final MusicGlassTranslationShift rotation = new MusicGlassTranslationShift();
    /**
     * The part of the artwork that shows, in its own coordinates, as of the last {@link #fit}.
     */
    final Rect shown = new Rect();
    private final RectF rest = new RectF();
    private final RectF laidOut = new RectF();

    /**
     * @return The view of an artwork which turns while it spins: its content, so that what cuts the artwork
     *         stays level.
     */
    static View spun(View artwork) {
        return artwork instanceof ViewGroup group && group.getChildCount() == 1 ? group.getChildAt(0) : artwork;
    }

    /**
     * Places the artwork between its place in the card and its place in the open player, as far as the player
     * is dragged. That is how Music grows it itself, but from the card, and without the frames in which Music
     * has it laid out for something else. A solid card keeps it from moving down in the player page and ends
     * it at its bottom, and lets go of both as it fades further.
     *
     * @param weight  1 turns a spun artwork as it is in the card, 0 turns it upright.
     * @param page    The player page in the window.
     * @param handoff How far the drag is and where the open player has the artwork, or null for an artwork
     *                which stays in the card.
     */
    void fit(View artwork, int[] card, int[] parent, int cardWidth, int cardHeight, int inset,
             int imageSize, boolean rtl, float weight, Rect page, @Nullable Handoff handoff) {
        // A spun artwork turns upright the shorter way as it leaves the card.
        final View spun = spun(artwork);
        final float angle = rotation.restore(spun.getRotation());
        spun.setRotation(rotation.shift(angle, ((angle > 180 ? 360 : 0) - angle) * (1 - weight)));

        final int width = artwork.getWidth();
        final int height = artwork.getHeight();
        final float pivotX = artwork.getPivotX();
        final float pivotY = artwork.getPivotY();
        // From the pivot to the middle of the container.
        float offX = width / 2f - pivotX;
        float offY = height / 2f - pivotY;

        // A pivot supplied by Music need not follow the center as the spinning container grows.
        if (artwork.getRotation() != 0 && (offX != 0 || offY != 0)) {
            double radians = Math.toRadians(artwork.getRotation());
            double cos = Math.cos(radians);
            double sin = Math.sin(radians);
            float rotatedX = (float) (offX * cos - offY * sin);
            offY = (float) (offX * sin + offY * cos);
            offX = rotatedX;
        }

        final float nativeScaleX = scaleX.restore(artwork.getScaleX());
        final float nativeScaleY = scaleY.restore(artwork.getScaleY());
        final float nativeX = x.restore(artwork.getTranslationX());
        final float nativeY = y.restore(artwork.getTranslationY());

        // What shows, in the player page: the square in the card, to begin with.
        final float slot = Math.min(imageSize, cardHeight);
        final float slotLeft = card[0] - page.left + (rtl ? cardWidth - inset - slot : inset);
        final float slotTop = card[1] - page.top + (cardHeight - slot) / 2f;
        rest.set(slotLeft, slotTop, slotLeft + slot, slotTop + slot);
        float boxX = rest.centerX();
        float boxY = rest.centerY();
        float boxWidth = slot;
        float boxHeight = slot;
        // How much of the bottom of the box the card covers up.
        float hidden = 0;

        if (handoff != null) {
            final float nativeWidth = width * nativeScaleX;
            final float nativeHeight = height * nativeScaleY;
            final float nativeLeft = parent[0] - page.left + artwork.getLeft() + nativeX + pivotX
                    + offX * nativeScaleX - nativeWidth / 2f;
            final float nativeTop = parent[1] - page.top + artwork.getTop() + nativeY + pivotY
                    + offY * nativeScaleY - nativeHeight / 2f;
            laidOut.set(nativeLeft, nativeTop, nativeLeft + nativeWidth, nativeTop + nativeHeight);

            // The app keeps the artwork where it has it in the page while the card moves in it to fade.
            rest.offset(0, -handoff.cardDrift());
            final RectF open = handoff.heading(laidOut, rest, page.width(), page.height());
            final RectF box = handoff.follow(rest, open);
            boxX = box.centerX();
            boxY = box.centerY();
            boxWidth = box.width();
            boxHeight = box.height();
            // While the card is solid, the top stays as high as in the card and the artwork ends at the bottom of
            // the card, where the player page is cut too. Both let go only from where that cut is lifted, as the
            // card fades further, so what shows has no step there, and only grows, also where the open artwork is
            // lower in the page than the card.
            final float hold = handoff.cardHold();
            boxY -= Math.max(0, boxY - boxHeight / 2 - slotTop) * hold;
            final float below = boxY + boxHeight / 2 - (card[1] - page.top + cardHeight);
            hidden = Math.max(0, below) * hold;
        }

        // Scaled to cover the box, and cut to it where the container has another shape.
        final float scale = Math.max(boxWidth / width, boxHeight / height);
        // Rounded as a whole, so what shows changes by single pixels.
        final int cutX = Math.max(0, Math.round(width - boxWidth / scale));
        final int cutY = Math.max(0, Math.round(height - boxHeight / scale));
        shown.set(cutX / 2, cutY / 2, width - (cutX - cutX / 2),
                cutY / 2 + Math.round((boxHeight - hidden) / scale));

        final float newX = page.left + boxX - parent[0] - artwork.getLeft() - pivotX - offX * scale;
        final float newY = page.top + boxY - parent[1] - artwork.getTop() - pivotY - offY * scale;
        artwork.setScaleX(scaleX.shift(nativeScaleX, scale - nativeScaleX));
        artwork.setScaleY(scaleY.shift(nativeScaleY, scale - nativeScaleY));
        artwork.setTranslationX(x.shift(nativeX, newX - nativeX));
        artwork.setTranslationY(y.shift(nativeY, newY - nativeY));
    }

    /**
     * How much of its place in the card the artwork has, and how far it is on the way to the open player, from
     * how far the player page is dragged up from where the collapsed player is. It follows where the player is,
     * so a drag that turns back brings the artwork back, whatever the card does with its visibility meanwhile.
     */
    static final class Handoff {
        /**
         * The drag that hands the artwork over to the app, in heights of the card.
         */
        private static final float RELEASE_HEIGHTS = 2f;
        /**
         * How near the top of the screen, in heights of the card, the player page is fully open.
         */
        private static final float OPEN_HEIGHTS = 2f;
        /**
         * How far grown the artwork has to be before where it is heading can be read off a frame.
         */
        private static final float READ_GROWTH = 0.03f;
        /**
         * How far apart in growth two frames have to be for their agreeing to mean something.
         */
        private static final float APART_GROWTH = 0.005f;
        /**
         * Less grown than this, the player is at rest.
         */
        private static final float REST_GROWTH = 0.005f;
        /**
         * The pixels the app and two readings of it can differ by, from rounding.
         */
        private static final float ROUNDING = 4f;

        /**
         * The top of the card below the top of the player page, as last seen on the way to rest.
         * The app lays out a collapsed card at the top of the page.
         */
        private int cardInPage;
        /**
         * The same while the card showed fully. The app moves the card in the page as it fades it, which must
         * not move where the page rests.
         */
        private int restCardInPage;
        /**
         * The height and the bottom margin of the floating card as the app last laid it out collapsed, or 0.
         * The app takes the margin away while the player is open, so this outlives the card.
         */
        private int floatingRoom;
        private float growth = 1;
        /**
         * The height of the card and how much it holds the artwork, as of the last {@link #weight}.
         */
        private int cardHeight;
        private float cardHold;
        /**
         * If the card is the one pinned at the top of the open player, which the app lays the artwork out for.
         */
        private boolean pinned;
        /**
         * The artwork in the player page as the app has it in the collapsed player, and in the open player, empty
         * until seen. The open one differs with the version of the app and with the song or video.
         */
        private final RectF collapsedArtwork = new RectF();
        private final RectF openArtwork = new RectF();
        /**
         * If the open artwork was seen since the player last rested. The song can change while it rests.
         */
        private boolean confirmed;
        /**
         * Where the last frame of a drag which could be one had the artwork heading, at which growth.
         */
        private final RectF reading = new RectF();
        private float readingGrowth;
        private float readingWidth;
        private final RectF estimate = new RectF();
        /**
         * Where the open artwork is taken to be while nothing tells.
         */
        private final RectF untold = new RectF();
        /**
         * The artwork and its place in the card as {@link #follow} last had them, and how far grown.
         */
        private final RectF trail = new RectF();
        private final RectF trailSlot = new RectF();
        private float trailGrowth;
        private final RectF followed = new RectF();

        void reset() {
            cardInPage = 0;
            restCardInPage = 0;
            trail.setEmpty();
            trailSlot.setEmpty();
            trailGrowth = 0;
            collapsedArtwork.setEmpty();
            openArtwork.setEmpty();
            reading.setEmpty();
            confirmed = false;
        }

        /**
         * @return How far the artwork is grown from the card toward the open player, as of the last
         *         {@link #weight}: 0 at rest, 1 once open. Eased out over the drag, as Music grows it.
         */
        float growth() {
            return growth;
        }

        /**
         * @return How far the card is moved down in the page from where it rests, as of the last {@link #weight}.
         */
        int cardDrift() {
            return pinned ? 0 : cardInPage - restCardInPage;
        }

        /**
         * @return How much the card holds the artwork, as of the last {@link #weight}: 1 while it is solid
         *         enough to be the collapsed player, which has the player page cut at its bottom, then as much
         *         as is left of it.
         */
        float cardHold() {
            return cardHold;
        }

        /**
         * Music grows the artwork in a straight line from where it has it collapsed to where it has it open, by
         * {@link #growth()}. So any frame of that tells where the open player has it, before it was ever open.
         * A frame is believed once another one further along the drag, with the artwork grown since, says the
         * same, so a frame in which the app has the artwork laid out for something else changes nothing.
         * Until then the artwork follows the frames, and what an earlier drag saw only stands in for frames
         * which cannot be one of this drag.
         *
         * @param laidOut Where the app has the artwork in the player page in this frame.
         * @param slot    Where the artwork is in the card.
         * @return Where the open player has the artwork. While nothing tells, as wide as the page is narrow.
         */
        RectF heading(RectF laidOut, RectF slot, int pageWidth, int pageHeight) {
            if (!pinned) {
                if (growth < REST_GROWTH) {
                    confirmed = false;
                    reading.setEmpty();
                }
                if (growth <= 0) {
                    if (laidOut.width() <= cardHeight && laidOut.height() <= cardHeight) {
                        collapsedArtwork.set(laidOut);
                    }
                } else {
                    final RectF from = collapsedArtwork.isEmpty() ? slot : collapsedArtwork;
                    if (canBe(laidOut, from, growth, pageWidth, pageHeight)) {
                        estimate.set(
                                from.left + (laidOut.left - from.left) / growth,
                                from.top + (laidOut.top - from.top) / growth,
                                from.right + (laidOut.right - from.right) / growth,
                                from.bottom + (laidOut.bottom - from.bottom) / growth);
                        // The reading stays until a slow drag has come far enough to compare with it.
                        if (growth >= READ_GROWTH
                                && (reading.isEmpty() || Math.abs(growth - readingGrowth) >= APART_GROWTH)) {
                            if (!reading.isEmpty()
                                    && (laidOut.width() - readingWidth) * (growth - readingGrowth) > 0
                                    && agree(estimate, reading, Math.min(growth, readingGrowth))) {
                                openArtwork.set(estimate);
                                confirmed = true;
                            }
                            reading.set(estimate);
                            readingGrowth = growth;
                            readingWidth = laidOut.width();
                        }
                        if (!confirmed) return estimate;
                    }
                }
            }
            if (!confirmed && !reading.isEmpty()) return reading;
            if (!openArtwork.isEmpty()) return openArtwork;
            final float side = Math.min(pageWidth, pageHeight);
            untold.set((pageWidth - side) / 2f, slot.top, (pageWidth + side) / 2f, slot.top + side);
            return untold;
        }

        /**
         * The artwork is on the straight way from the card to the open player, as far as grown. What tells where
         * that ends can change during the drag, so the artwork goes on from where the last frame had it, and the
         * difference closes toward the end of the way it is dragged to. It does not shrink while dragged up, nor
         * grow while dragged down.
         *
         * @param slot Where the artwork is in the card.
         * @param open Where the open player has the artwork.
         * @return Where the artwork is.
         */
        RectF follow(RectF slot, RectF open) {
            final float left = growth == trailGrowth ? 1 : growth > trailGrowth
                    ? (1 - growth) / (1 - trailGrowth) : growth / trailGrowth;
            followed.set(
                    followEdge(slot.left, open.left, trail.left, trailSlot.left, left),
                    followEdge(slot.top, open.top, trail.top, trailSlot.top, left),
                    followEdge(slot.right, open.right, trail.right, trailSlot.right, left),
                    followEdge(slot.bottom, open.bottom, trail.bottom, trailSlot.bottom, left));
            if (growth != trailGrowth) {
                final boolean up = growth > trailGrowth;
                final float width = up
                        ? Math.max(followed.width(), Math.min(trail.width(), open.width()))
                        : Math.min(followed.width(), Math.max(trail.width(), slot.width()));
                final float height = up
                        ? Math.max(followed.height(), Math.min(trail.height(), open.height()))
                        : Math.min(followed.height(), Math.max(trail.height(), slot.height()));
                followed.inset((followed.width() - width) / 2, (followed.height() - height) / 2);
            }
            trail.set(followed);
            trailSlot.set(slot);
            trailGrowth = growth;
            return followed;
        }

        /**
         * @param left How much of the last difference from the straight way is still left.
         */
        private float followEdge(float slot, float open, float last, float lastSlot, float left) {
            return blend(slot, open, growth) + (last - blend(lastSlot, open, trailGrowth)) * left;
        }

        /**
         * Remembers the artwork of the open player, while the app has it as it lays it out.
         */
        void opened(View artwork, View page) {
            if (artwork.getParent() != page) return;

            final float width = artwork.getWidth() * artwork.getScaleX();
            final float height = artwork.getHeight() * artwork.getScaleY();
            final float centerX = artwork.getX() + artwork.getPivotX()
                    + (artwork.getWidth() / 2f - artwork.getPivotX()) * artwork.getScaleX();
            final float centerY = artwork.getY() + artwork.getPivotY()
                    + (artwork.getHeight() / 2f - artwork.getPivotY()) * artwork.getScaleY();
            estimate.set(centerX - width / 2f, centerY - height / 2f,
                    centerX + width / 2f, centerY + height / 2f);
            if (canBe(estimate, estimate, 1, page.getWidth(), page.getHeight())) {
                openArtwork.set(estimate);
                confirmed = true;
                trail.set(estimate);
                trailSlot.set(estimate);
                trailGrowth = 1;
            }
        }

        /**
         * @return If the app can have the artwork there this far into a drag: on the way to a place in the
         *         page, and grown at least as on the way to an artwork as wide as the card is tall.
         */
        private boolean canBe(RectF laidOut, RectF from, float growth, int pageWidth, int pageHeight) {
            return laidOut.width() >= blend(from.width(), cardHeight, growth) - ROUNDING
                    && laidOut.left >= blend(from.left, 0, growth) - ROUNDING
                    && laidOut.top >= blend(from.top, 0, growth) - ROUNDING
                    && laidOut.right <= blend(from.right, pageWidth, growth) + ROUNDING
                    && laidOut.bottom <= blend(from.bottom, pageHeight, growth) + ROUNDING;
        }

        /**
         * @return If two readings are the same, as far as the rounding of frames at that growth allows.
         */
        private static boolean agree(RectF first, RectF second, float growth) {
            final float apart = ROUNDING / growth;
            return Math.abs(first.left - second.left) <= apart && Math.abs(first.top - second.top) <= apart
                    && Math.abs(first.right - second.right) <= apart
                    && Math.abs(first.bottom - second.bottom) <= apart;
        }

        /**
         * @param card         The place of the card in the window. Moved with the player while the card is hidden.
         * @param containerTop The top of what the player page slides in.
         * @param floating     The height and the bottom margin the card is laid out floating with, or 0 if it
         *                     has no margin now.
         * @param alpha        How visible the card is, 0 if it is not shown.
         * @param dockShift    How far the card is moved down onto the navigation bar.
         * @param barTop       The top of the navigation bar as laid out, or 0 if there is none.
         * @param windowBottom The bottom of the window above the system navigation.
         */
        float weight(int[] card, int pageTop, int containerTop, int height, int floating, float alpha,
                     float dockShift, int barTop, int windowBottom) {
            if (floating > 0) floatingRoom = floating;
            final int shift = Math.round(dockShift);
            pinned = false;
            cardHeight = height;
            cardHold = Math.min(1, alpha / MusicGlassMergedDockGeometry.MIN_MINIPLAYER_ALPHA);
            if (alpha > 0) {
                // With the player fully open, a card shown is the one pinned above the lyrics or the queue,
                // which is not where the card is in the page on the way to rest.
                if (pageTop - containerTop < OPEN_HEIGHTS * height) {
                    pinned = true;
                    growth = 1 - ease(alpha);
                    return ease(alpha);
                }
                cardInPage = card[1] - shift - pageTop;
                if (alpha >= 1) restCardInPage = cardInPage;
            } else {
                // Music can stop laying out the hidden row while the player page continues up.
                card[1] = pageTop + cardInPage + shift;
            }
            if (height <= 0) {
                growth = alpha > 0 ? 0 : 1;
                return alpha > 0 ? 1f : 0f;
            }

            // A collapsed card rests on the bar, a floating one above it by its margin. A frame of a drag is never
            // taken for it, so it is also known right after the card was replaced or the window resized.
            final int restPageTop = (barTop > 0 ? barTop : windowBottom) - restCardInPage
                    - (floatingRoom > 0 ? floatingRoom : height);
            final float left = restPageTop > containerTop ? Math.max(0f, Math.min(1f,
                    (pageTop - containerTop) / (float) (restPageTop - containerTop))) : 0;
            growth = 1 - left * left;
            return ease(1f - (restPageTop - pageTop) / (RELEASE_HEIGHTS * height));
        }

        private static float ease(float fraction) {
            final float clamped = Math.max(0f, Math.min(1f, fraction));
            return clamped * clamped * (3f - 2f * clamped);
        }
    }

    private static float blend(float nativeValue, float target, float weight) {
        return nativeValue + (target - nativeValue) * weight;
    }

    void restore(View artwork) {
        final View spun = spun(artwork);
        spun.setRotation(rotation.restore(spun.getRotation()));
        artwork.setScaleX(scaleX.restore(artwork.getScaleX()));
        artwork.setScaleY(scaleY.restore(artwork.getScaleY()));
        artwork.setTranslationX(x.restore(artwork.getTranslationX()));
        artwork.setTranslationY(y.restore(artwork.getTranslationY()));
    }
}
