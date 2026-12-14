package opendoja.android;

import android.animation.Animator;
import android.animation.ObjectAnimator;
import android.animation.PropertyValuesHolder;
import android.animation.ValueAnimator;
import android.content.SharedPreferences;
import android.app.Activity;
import android.app.AlertDialog;
import android.content.BroadcastReceiver;
import android.content.Context;
import android.content.Intent;
import android.content.IntentFilter;
import android.net.wifi.WifiManager;
import android.opengl.GLSurfaceView;
import android.os.BatteryManager;
import android.os.Build;
import android.util.Log;
import android.view.Gravity;
import android.content.ContentResolver;
import android.content.res.AssetFileDescriptor;
import android.content.res.ColorStateList;
import android.database.Cursor;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.Canvas;
import android.graphics.Color;
import android.graphics.ColorFilter;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.Rect;
import android.graphics.RectF;
import android.graphics.Typeface;
import android.graphics.drawable.BitmapDrawable;
import android.graphics.drawable.ColorDrawable;
import android.graphics.drawable.Drawable;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.media.AudioAttributes;
import android.media.SoundPool;
import android.net.Uri;
import android.os.Bundle;
import android.provider.DocumentsContract;
import android.text.Editable;
import android.text.TextWatcher;
import android.widget.EditText;
import android.text.TextUtils;
import android.util.DisplayMetrics;
import android.view.Gravity;
import android.view.KeyEvent;
import android.view.View;
import android.view.animation.AccelerateDecelerateInterpolator;
import android.view.animation.OvershootInterpolator;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.PopupWindow;
import android.widget.FrameLayout;
import android.widget.TextView;
import android.widget.ScrollView;
import android.widget.Toast;
import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.io.InputStream;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Arrays;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Properties;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.zip.ZipEntry;
import java.util.zip.ZipFile;
import opendoja.host.JamMetadataResolver;
import opendoja.host.OpenDoJaLog;

/**
 * Edit mode of the library (the pencil): the visible boxes wobble, and a game
 * is moved by long-pressing and dropping it on another box, or by holding
 * Select and moving it with the D-pad. The new order stays in memory until
 * the user saves it; discarding rescans the saved order.
 */
final class LayoutEditor {
    private final HomeActivity home;

    LayoutEditor(HomeActivity home) {
        this.home = home;
    }

    boolean editOrderDirty = false;
    boolean pendingEditEntrance = false;
    final Map<String, Animator> wobbleAnimators = new LinkedHashMap<>();
    float lastTouchRawX = 0f;
    float lastTouchRawY = 0f;
    ImageView dragOverlay;
    int dragOverlaySizePx = 0;
    String dragGamePath;
    String dragHoverPath;
    View dragSourceView;
    boolean controllerDragging = false;
    boolean controllerDragMoved = false;
    String controllerDragPath;

    void onEditButtonClicked() {
        if (home.editMode) {
            requestExitEditMode();
        } else {
            enterEditMode();
        }
    }

    void enterEditMode() {
        if (home.currentGames.isEmpty() && home.searchQuery.isEmpty()) {
            return;
        }
        // A filtered list would save an incomplete order, so search is closed
        // before editing starts.
        if (home.searchBox != null && home.searchBox.getVisibility() == View.VISIBLE) {
            home.toggleSearch();
        }
        home.searchQuery = "";
        home.editMode = true;
        editOrderDirty = false;
        pendingEditEntrance = true;
        home.topBarFocusIndex = -1;
        home.updateTopBarFocus();
        home.updateEditButtonAppearance();
        home.updateGameHighlight();
        if (home.gridContainer != null) {
            home.gridContainer.requestFocus();
        }
        home.refreshGames(true);
        Toast.makeText(home, home.getString(R.string.edit_hint), Toast.LENGTH_LONG).show();
        home.playNavSound();
    }

    void requestExitEditMode() {
        if (!home.editMode) {
            return;
        }
        if (dragOverlay != null) {
            finishTouchDrag(null);
        }
        if (controllerDragging) {
            endControllerDrag();
        }
        if (!editOrderDirty) {
            exitEditMode();
            return;
        }
        // Let the tiles rest while the decision dialog is open.
        stopWobbleAnimations();
        new AlertDialog.Builder(home)
                .setTitle(R.string.save_changes_title)
                .setMessage(R.string.save_changes_message)
                .setPositiveButton(R.string.save_changes_save, (dialog, which) -> {
                    home.persistGameOrder();
                    exitEditMode();
                })
                .setNegativeButton(R.string.save_changes_discard, (dialog, which) -> exitEditMode())
                .setNeutralButton(android.R.string.cancel, null)
                .setOnDismissListener(dialog -> {
                    if (home.editMode) {
                        startWobbleAnimations();
                    }
                })
                .show();
    }

    void exitEditMode() {
        home.editMode = false;
        editOrderDirty = false;
        pendingEditEntrance = false;
        dragHoverPath = null;
        controllerDragging = false;
        controllerDragPath = null;
        controllerDragMoved = false;
        stopWobbleAnimations();
        home.updateEditButtonAppearance();
        home.updateTopBarFocus();
        home.updateGameHighlight();
        // Back to the tab and order the user chose (editing shows all games in
        // the custom order); the saved order, if any, is already on disk.
        home.refreshGames();
        if (home.gridContainer != null) {
            home.gridContainer.requestFocus();
        }
        home.playNavSound();
    }

    void applyEditModePresentation(List<HomeActivity.GameEntry> games) {
        if (!home.editMode) {
            return;
        }
        for (HomeActivity.GameEntry game : games) {
            View item = home.gameItemViews.get(game.jam.getAbsolutePath());
            if (item == null) {
                continue;
            }
            item.setOnLongClickListener(v -> {
                beginTouchDrag(game, item);
                return true;
            });
        }
        home.gridContainer.post(() -> {
            if (!home.editMode) {
                return;
            }
            home.bindVisibleGames();
            startWobbleAnimations();
            if (pendingEditEntrance) {
                pendingEditEntrance = false;
                animateEditEntrance();
            }
        });
        if (controllerDragging && controllerDragPath != null) {
            View lifted = home.gameItemViews.get(controllerDragPath);
            if (lifted != null) {
                lifted.setScaleX(1.06f);
                lifted.setScaleY(1.06f);
                lifted.setAlpha(0.94f);
                lifted.setElevation(home.dp(8));
            }
        }
    }

    void startWobbleAnimations() {
        cancelWobbleAnimations();
        if (!home.editMode) {
            return;
        }
        for (HomeActivity.BindUnit unit : home.boundUnits) {
            for (int k = 0; k < unit.shells.size(); k++) {
                wobble(unit.games.get(k).jam.getAbsolutePath(), unit.shells.get(k), unit.indices.get(k));
            }
        }
    }

    void wobble(String path, View item, int index) {
        if (wobbleAnimators.containsKey(path)) {
            return;
        }
        {
            View icon = findGameIconView(item);
            if (icon == null) {
                return;
            }
            PropertyValuesHolder rotation = PropertyValuesHolder.ofFloat(
                    View.ROTATION, -2.8f, 2.8f);
            PropertyValuesHolder scaleX = PropertyValuesHolder.ofFloat(
                    View.SCALE_X, 1f, 1.025f);
            PropertyValuesHolder scaleY = PropertyValuesHolder.ofFloat(
                    View.SCALE_Y, 1f, 1.025f);
            ObjectAnimator animator = ObjectAnimator.ofPropertyValuesHolder(
                    icon, rotation, scaleX, scaleY);
            animator.setDuration(210L + (index % 4) * 45L);
            animator.setStartDelay((index % 6) * 35L);
            animator.setRepeatCount(ValueAnimator.INFINITE);
            animator.setRepeatMode(ValueAnimator.REVERSE);
            animator.setInterpolator(new AccelerateDecelerateInterpolator());
            animator.start();
            wobbleAnimators.put(path, animator);
        }
    }

    void cancelWobbleAnimations() {
        for (Animator animator : wobbleAnimators.values()) {
            animator.cancel();
        }
        wobbleAnimators.clear();
    }

    void stopWobbleAnimations() {
        cancelWobbleAnimations();
        for (View item : home.gameItemViews.values()) {
            View icon = findGameIconView(item);
            if (icon != null) {
                icon.animate().cancel();
                icon.setRotation(0f);
                icon.setScaleX(1f);
                icon.setScaleY(1f);
            }
            item.animate().cancel();
            item.setAlpha(1f);
            item.setScaleX(1f);
            item.setScaleY(1f);
            item.setElevation(0f);
        }
    }

    View findGameIconView(View item) {
        if (item instanceof ImageView) {
            return item;
        }
        if (item instanceof android.view.ViewGroup) {
            android.view.ViewGroup group = (android.view.ViewGroup) item;
            for (int i = 0; i < group.getChildCount(); i++) {
                if (group.getChildAt(i) instanceof ImageView) {
                    return group.getChildAt(i);
                }
            }
        }
        return null;
    }

    void animateEditEntrance() {
        int index = 0;
        List<View> visible = new ArrayList<>();
        for (HomeActivity.BindUnit unit : home.boundUnits) {
            visible.addAll(unit.shells);
        }
        for (View item : visible) {
            item.animate().cancel();
            item.setAlpha(0.35f);
            item.setScaleX(0.92f);
            item.setScaleY(0.92f);
            item.animate()
                    .alpha(1f)
                    .scaleX(1f)
                    .scaleY(1f)
                    .setStartDelay(Math.min(index * 20L, 320L))
                    .setDuration(300L)
                    .setInterpolator(new OvershootInterpolator(2.2f))
                    .start();
            index++;
        }
    }

    void animateSettle(String path) {
        View item = home.gameItemViews.get(path);
        if (item == null) {
            return;
        }
        item.animate().cancel();
        item.setScaleX(0.9f);
        item.setScaleY(0.9f);
        item.animate()
                .scaleX(1f)
                .scaleY(1f)
                .alpha(1f)
                .setDuration(260L)
                .setInterpolator(new OvershootInterpolator(2.6f))
                .start();
    }

    // ---- Touch: long-press a wobbling tile and drop it on another ----

    void beginTouchDrag(HomeActivity.GameEntry game, View source) {
        if (!home.editMode || controllerDragging || game == null || source == null) {
            return;
        }
        removeDragOverlayNow();
        dragGamePath = game.jam.getAbsolutePath();
        dragSourceView = source;
        dragHoverPath = null;
        home.selectedGamePath = dragGamePath;
        source.setAlpha(0.25f);
        home.updateGameHighlight();
        ButtonHaptics.tick(home);
        home.playNavSound();
        createDragOverlay(game, lastTouchRawX, lastTouchRawY);
    }

    void createDragOverlay(HomeActivity.GameEntry game, float rawX, float rawY) {
        if (home.rootView == null) {
            return;
        }
        int size = Math.max(home.dp(56), Math.min(home.iconSizePx + home.dp(18), home.dp(96)));
        dragOverlaySizePx = size;
        ImageView bubble = new ImageView(home);
        bubble.setScaleType(ImageView.ScaleType.FIT_CENTER);
        bubble.setImageBitmap(home.icons.loadGameIcon(game.jam));
        GradientDrawable background = new GradientDrawable();
        background.setShape(GradientDrawable.OVAL);
        background.setColor(0xF2FFFFFF);
        background.setStroke(home.dp(2), 0xFFFFD600);
        bubble.setBackground(background);
        bubble.setPadding(home.dp(10), home.dp(10), home.dp(10), home.dp(10));
        bubble.setElevation(home.dp(12));
        bubble.setAlpha(0f);
        bubble.setScaleX(0.7f);
        bubble.setScaleY(0.7f);
        home.rootView.addView(bubble, new FrameLayout.LayoutParams(size, size));
        dragOverlay = bubble;
        positionDragOverlay(rawX, rawY);
        bubble.animate()
                .alpha(0.96f)
                .scaleX(1.06f)
                .scaleY(1.06f)
                .setDuration(140L)
                .setInterpolator(new OvershootInterpolator(2f))
                .start();
    }

    void positionDragOverlay(float rawX, float rawY) {
        if (dragOverlay == null || home.rootView == null) {
            return;
        }
        int[] location = new int[2];
        home.rootView.getLocationOnScreen(location);
        float half = dragOverlaySizePx / 2f;
        dragOverlay.setX(rawX - location[0] - half);
        dragOverlay.setY(rawY - location[1] - half);
    }

    boolean handleTouchDragEvent(android.view.MotionEvent event) {
        switch (event.getActionMasked()) {
            case android.view.MotionEvent.ACTION_MOVE:
                lastTouchRawX = event.getRawX();
                lastTouchRawY = event.getRawY();
                autoScrollDuringDrag(lastTouchRawY);
                positionDragOverlay(lastTouchRawX, lastTouchRawY);
                updateDragHover(findDropTarget(lastTouchRawX, lastTouchRawY));
                return true;
            case android.view.MotionEvent.ACTION_UP:
                lastTouchRawX = event.getRawX();
                lastTouchRawY = event.getRawY();
                finishTouchDrag(findDropTarget(lastTouchRawX, lastTouchRawY));
                return true;
            case android.view.MotionEvent.ACTION_CANCEL:
                finishTouchDrag(null);
                return true;
            default:
                return true;
        }
    }

    void updateDragHover(String targetPath) {
        if (TextUtils.equals(dragHoverPath, targetPath)) {
            return;
        }
        dragHoverPath = targetPath;
        home.updateGameHighlight();
        if (targetPath != null) {
            home.playNavSound();
        }
    }

    void autoScrollDuringDrag(float rawY) {
        if (home.gameScrollView == null) {
            return;
        }
        int[] location = new int[2];
        home.gameScrollView.getLocationOnScreen(location);
        int top = location[1] + home.topChromePx() + home.dp(8);
        int bottom = location[1] + home.gameScrollView.getHeight() - home.dp(8);
        int edge = home.dp(16);
        int step = home.dp(18);
        if (rawY < top + edge) {
            home.gameScrollView.scrollBy(0, -step);
        } else if (rawY > bottom - edge) {
            home.gameScrollView.scrollBy(0, step);
        }
    }

    String findDropTarget(float rawX, float rawY) {
        int[] location = new int[2];
        int padding = home.dp(6);
        for (Map.Entry<String, View> entry : home.gameItemViews.entrySet()) {
            View item = entry.getValue();
            if (item == null || item == dragSourceView) {
                continue;
            }
            item.getLocationOnScreen(location);
            int left = location[0] - padding;
            int top = location[1] - padding;
            int right = location[0] + item.getWidth() + padding;
            int bottom = location[1] + item.getHeight() + padding;
            if (rawX >= left && rawX <= right && rawY >= top && rawY <= bottom) {
                return entry.getKey();
            }
        }
        return null;
    }

    void finishTouchDrag(String targetPath) {
        String draggedPath = dragGamePath;
        View source = dragSourceView;
        if (source != null) {
            source.setAlpha(1f);
        }
        dragGamePath = null;
        dragSourceView = null;
        dragHoverPath = null;
        animateDragOverlayOut();
        if (draggedPath == null) {
            home.updateGameHighlight();
            return;
        }
        if (targetPath != null && !targetPath.equals(draggedPath)) {
            int targetIndex = home.indexOfGame(targetPath);
            if (targetIndex >= 0 && moveGameToIndex(draggedPath, targetIndex)) {
                editOrderDirty = true;
                home.selectedGamePath = draggedPath;
                home.populateGrid(new ArrayList<>(home.currentGames));
                animateSettle(draggedPath);
                home.ensureSelectedGameVisible();
                ButtonHaptics.tick(home);
                home.playNavSound();
                return;
            }
        }
        home.updateGameHighlight();
    }

    void animateDragOverlayOut() {
        final ImageView overlay = dragOverlay;
        if (overlay == null) {
            return;
        }
        dragOverlay = null;
        overlay.animate().cancel();
        overlay.animate()
                .alpha(0f)
                .scaleX(0.72f)
                .scaleY(0.72f)
                .setDuration(120L)
                .withEndAction(() -> {
                    if (overlay.getParent() instanceof android.view.ViewGroup) {
                        ((android.view.ViewGroup) overlay.getParent()).removeView(overlay);
                    }
                })
                .start();
    }

    void removeDragOverlayNow() {
        if (dragOverlay == null) {
            return;
        }
        ImageView overlay = dragOverlay;
        dragOverlay = null;
        overlay.animate().cancel();
        if (overlay.getParent() instanceof android.view.ViewGroup) {
            ((android.view.ViewGroup) overlay.getParent()).removeView(overlay);
        }
    }

    boolean moveGameToIndex(String path, int targetIndex) {
        int from = home.indexOfGame(path);
        if (from < 0 || targetIndex < 0 || targetIndex >= home.currentGames.size() || from == targetIndex) {
            return false;
        }
        HomeActivity.GameEntry game = home.currentGames.remove(from);
        home.currentGames.add(targetIndex, game);
        return true;
    }

    // ---- Controller: hold Select, move with the D-pad, release to settle ----

    void beginControllerDrag() {
        if (!home.editMode || controllerDragging || home.selectedGamePath == null) {
            return;
        }
        if (home.indexOfGame(home.selectedGamePath) < 0) {
            return;
        }
        controllerDragging = true;
        controllerDragPath = home.selectedGamePath;
        controllerDragMoved = false;
        home.navSelectPressed = true;
        home.navSelectLongPressed = false;
        ButtonHaptics.tick(home);
        home.playNavSound();
        View item = home.gameItemViews.get(controllerDragPath);
        if (item != null) {
            item.animate().cancel();
            item.animate()
                    .scaleX(1.06f)
                    .scaleY(1.06f)
                    .alpha(0.94f)
                    .setDuration(140L)
                    .start();
            item.setElevation(home.dp(8));
        }
    }

    void moveControllerDrag(int keyCode) {
        int index = home.indexOfGame(controllerDragPath);
        if (index < 0) {
            return;
        }
        int count = home.currentGames.size();
        int next = index;
        if (home.isGridView()) {
            int column = index % home.columns;
            if (keyCode == KeyEvent.KEYCODE_DPAD_LEFT) {
                if (column > 0) {
                    next = index - 1;
                }
            } else if (keyCode == KeyEvent.KEYCODE_DPAD_RIGHT) {
                if (column < home.columns - 1 && index + 1 < count) {
                    next = index + 1;
                }
            } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
                if (index - home.columns >= 0) {
                    next = index - home.columns;
                }
            } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
                if (index + home.columns < count) {
                    next = index + home.columns;
                }
            }
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_UP) {
            next = Math.max(0, index - 1);
        } else if (keyCode == KeyEvent.KEYCODE_DPAD_DOWN) {
            next = Math.min(count - 1, index + 1);
        }
        if (next == index) {
            return;
        }
        HomeActivity.GameEntry game = home.currentGames.remove(index);
        home.currentGames.add(next, game);
        controllerDragMoved = true;
        editOrderDirty = true;
        home.selectedGamePath = controllerDragPath;
        home.populateGrid(new ArrayList<>(home.currentGames));
        home.ensureSelectedGameVisible();
        home.playNavSound();
    }

    void endControllerDrag() {
        if (!controllerDragging) {
            return;
        }
        String path = controllerDragPath != null ? controllerDragPath : home.selectedGamePath;
        boolean moved = controllerDragMoved;
        controllerDragging = false;
        controllerDragPath = null;
        controllerDragMoved = false;
        View item = home.gameItemViews.get(path);
        if (item != null) {
            item.animate().cancel();
            item.animate()
                    .scaleX(1f)
                    .scaleY(1f)
                    .alpha(1f)
                    .setDuration(220L)
                    .setInterpolator(new OvershootInterpolator(2.5f))
                    .start();
            item.setElevation(0f);
        }
        home.updateGameHighlight();
        if (moved) {
            ButtonHaptics.tick(home);
        }
    }
}
