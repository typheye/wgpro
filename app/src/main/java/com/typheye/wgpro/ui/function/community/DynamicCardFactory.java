package com.typheye.wgpro.ui.function.community;

import android.content.Context;
import android.content.Intent;
import android.content.DialogInterface;
import android.content.res.ColorStateList;
import android.graphics.Bitmap;
import android.graphics.BitmapFactory;
import android.graphics.drawable.GradientDrawable;
import android.graphics.Typeface;
import android.view.Gravity;
import android.view.View;
import android.widget.FrameLayout;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.card.MaterialCardView;
import com.google.android.material.imageview.ShapeableImageView;
import com.google.android.material.shape.RelativeCornerSize;
import com.typheye.wgpro.R;
import com.typheye.wgpro.ui.function.account.UserDetailActivity;
import com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder;
import com.typheye.wgpro.ui.widget.BadgeFactory;
import com.typheye.wgpro.utils.ImageCache;
import com.typheye.wgpro.utils.TimeLabels;
import com.typheye.wgpro.utils.tAccUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.io.File;
import java.io.FileOutputStream;
import java.io.IOException;
import java.util.LinkedHashMap;
import java.util.Map;

import okhttp3.Call;
import okhttp3.Callback;
import okhttp3.Request;
import okhttp3.Response;

public final class DynamicCardFactory {
    private DynamicCardFactory() { }

    public static void bindAvatar(Context context, String uid, String url, ImageView avatar, View initial) {
        initial.setVisibility(View.VISIBLE);
        avatar.setVisibility(View.GONE);
        loadImage(context, url, avatar, initial,
                uid == null || uid.isEmpty() ? null : new File(context.getFilesDir(), "avatar_" + uid + ".jpg"));
    }

    public static void bindImage(Context context, String url, ImageView target) {
        loadImage(context, url, target, null, null);
    }

    /** 动态附带的图片列表（优先原图，其次缩略图），用于点击预览。 */
    @NonNull
    public static java.util.List<String> mediaUrls(@Nullable JSONObject item) {
        java.util.ArrayList<String> urls = new java.util.ArrayList<>();
        if (item == null) return urls;
        JSONArray media = item.optJSONArray("media");
        if (media == null) return urls;
        for (int i = 0; i < media.length(); i++) {
            JSONObject one = media.optJSONObject(i);
            if (one == null) continue;
            String url = one.optString("original_url", "").trim();
            if (url.isEmpty()) url = one.optString("thumbnail_url", "").trim();
            if (!url.isEmpty()) urls.add(url);
        }
        return urls;
    }

    public static View create(Context context, JSONObject item, @Nullable View.OnClickListener click) {
        return create(context, item, click, null, null);
    }

    /**
     * @param onChanged 操作（如删除动态）成功后的回调：宿主列表用它重新加载/重绘。
     *                  不传时退化为把卡片隐藏（老行为，会留下空白占位）。
     */
    public static View create(Context context, JSONObject item, @Nullable View.OnClickListener click,
                              @Nullable Runnable onChanged) {
        return create(context, item, click, onChanged, null);
    }

    /**
     * @param moreAction 右上角「更多」的替代动作。浏览历史这类场景用它打开“删除记录”菜单，
     *                   而不是内容的删除/举报菜单（历史记录与内容本身是两回事）。
     */
    public static View create(Context context, JSONObject item, @Nullable View.OnClickListener click,
                              @Nullable Runnable onChanged, @Nullable View.OnClickListener moreAction) {
        int pad = dp(context, 14);
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.surface_secondary));
        card.setClickable(true); card.setFocusable(true);
        card.setRippleColor(android.content.res.ColorStateList.valueOf(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.brand_soft)));
        card.setCardElevation(0); card.setStrokeWidth(0); card.setRadius(dp(context, 8));
        card.setClickable(click != null); card.setFocusable(click != null);
        card.setRippleColor(ColorStateList.valueOf(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.brand_soft)));
        if (click != null) card.setOnClickListener(click);

        LinearLayout body = new LinearLayout(context);
        body.setOrientation(LinearLayout.VERTICAL); body.setPadding(pad, pad, pad, dp(context, 8));
        LinearLayout header = new LinearLayout(context); header.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout avatarBox = new FrameLayout(context);
        TextView initial = text(context, first(item.optString("nick", "用")), 16, true, R.color.brand_on_soft);
        initial.setGravity(Gravity.CENTER); initial.setVisibility(View.VISIBLE);
        initial.setBackground(circle(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.brand_soft)));
        avatarBox.addView(initial, new FrameLayout.LayoutParams(-1, -1));
        ShapeableImageView avatar = new ShapeableImageView(context); avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setVisibility(View.GONE); avatar.setShapeAppearanceModel(avatar.getShapeAppearanceModel()
                .toBuilder().setAllCornerSizes(new RelativeCornerSize(0.5f)).build());
        avatarBox.addView(avatar, new FrameLayout.LayoutParams(-1, -1));
        header.addView(avatarBox, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)));
        BadgeFactory.bind(context, item, avatarBox);

        LinearLayout identity = new LinearLayout(context); identity.setOrientation(LinearLayout.VERTICAL);
        TextView nickView = text(context, item.optString("nick", "Typheye 用户"), 15, true, R.color.text_primary);
        nickView.setSingleLine(true);
        nickView.setEllipsize(android.text.TextUtils.TruncateAt.END);
        identity.addView(nickView);
        identity.addView(text(context, "发布于 " + relativeTime(item.optString("created_at", "")),
                12, false, R.color.text_secondary));
        LinearLayout.LayoutParams identityParams = new LinearLayout.LayoutParams(0, -2, 1f);
        identityParams.setMarginStart(dp(context, 10)); header.addView(identity, identityParams);
        body.addView(header);

        String uid = item.optString("uid", "");
        if (!uid.isEmpty()) {
            // 只有点头像才进用户主页；昵称/时间区域不再是热区（和卡片其它区域一样走卡片点击）
            avatarBox.setOnClickListener(v -> context.startActivity(new Intent(context,
                    UserDetailActivity.class).putExtra(UserDetailActivity.EXTRA_TARGET_UID, uid)));
        }
        // 不再放右上角「三个竖点」：长按卡片弹出操作菜单。
        card.setOnLongClickListener(v -> {
            if (moreAction != null) moreAction.onClick(v);
            else showActions(context, item, card, null, null, onChanged);
            return true;
        });
        bindAvatar(context, uid, item.optString("avatar_url", ""), avatar, initial);

        String content = item.optString("content", "");
        if (!content.isEmpty()) {
            TextView value = text(context, content, 16, false, R.color.text_primary);
            value.setLineSpacing(0f, 1.12f);
            value.setMaxLines(3);
            value.setEllipsize(android.text.TextUtils.TruncateAt.END);
            SearchHighlight.applyFromItem(context, value, content, item);
            LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, -2); p.topMargin = dp(context, 10);
            body.addView(value, p);
        }
        JSONArray media = item.optJSONArray("media");
        JSONObject firstMedia = media == null ? null : media.optJSONObject(0);
        if (firstMedia != null) {
            // 服务端对未生成缩略图的动态返回 thumbnail_url: ""，optString 的默认值不会命中空串，
            // 必须显式回退到 original_url；否则卡片只留一块空白图位，详情页却能正常显示。
            String coverUrl = firstMedia.optString("thumbnail_url", "").trim();
            if (coverUrl.isEmpty()) coverUrl = firstMedia.optString("original_url", "").trim();
            if (!coverUrl.isEmpty()) {
                ImageView image = new ImageView(context); image.setScaleType(ImageView.ScaleType.CENTER_CROP);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-1, dp(context, 190));
                p.topMargin = dp(context, 12); body.addView(image, p);
                // 列表卡只有 190dp 高，且服务端没有缩略图时会回退到原图；
                // 按显示高度采样解码，避免一屏多张原图把内存撑爆（详情页仍按原尺寸加载）。
                ImageCache.loadSized(context, coverUrl, image, dp(context, 190),
                        () -> image.setVisibility(View.VISIBLE));
            }
        }

        LinearLayout actions = new LinearLayout(context); actions.setGravity(Gravity.CENTER_VERTICAL);
        ActionView like = action(context, R.drawable.ic_like_vector, item.optInt("like_count"));
        ActionView comment = action(context, R.drawable.ic_comment_vector, item.optInt("comment_count"));
        ActionView favorite = action(context, R.drawable.ic_bookmark_vector,
                item.optInt("collection_count", item.optBoolean("is_favorited") ? 1 : 0));
        actions.addView(like.root, weighted(context)); actions.addView(comment.root, weighted(context));
        actions.addView(favorite.root, weighted(context));
        boolean liked = item.optBoolean("is_liked"); boolean favorited = item.optBoolean("is_favorited");
        setActionState(context, like, liked); setActionState(context, favorite, favorited);
        like.root.setOnClickListener(v -> toggleReaction(context, item, like));
        favorite.root.setOnClickListener(v -> toggleCollection(context, item, favorite));
        comment.root.setOnClickListener(v -> openDetail(context, item, true));
        LinearLayout.LayoutParams actionParams = new LinearLayout.LayoutParams(-1, dp(context, 42));
        actionParams.topMargin = dp(context, 8); body.addView(actions, actionParams);
        card.addView(body);
        return card;
    }

    public static View createUnavailable(Context context, JSONObject item, @Nullable View.OnClickListener remove) {
        MaterialCardView card = new MaterialCardView(context);
        card.setCardBackgroundColor(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.surface_secondary));
        card.setCardElevation(0); card.setStrokeWidth(0); card.setRadius(dp(context, 8));
        LinearLayout body = new LinearLayout(context); body.setOrientation(LinearLayout.VERTICAL);
        body.setPadding(dp(context, 14), dp(context, 14), dp(context, 14), dp(context, 12));
        LinearLayout header = new LinearLayout(context); header.setGravity(Gravity.CENTER_VERTICAL);
        FrameLayout avatarBox = new FrameLayout(context);
        TextView initial = text(context, first(item.optString("nick", "用")), 16, true, R.color.brand_on_soft);
        initial.setGravity(Gravity.CENTER); initial.setBackground(circle(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.brand_soft)));
        avatarBox.addView(initial, new FrameLayout.LayoutParams(-1, -1));
        ShapeableImageView avatar = new ShapeableImageView(context); avatar.setScaleType(ImageView.ScaleType.CENTER_CROP);
        avatar.setVisibility(View.GONE); avatar.setShapeAppearanceModel(avatar.getShapeAppearanceModel().toBuilder()
                .setAllCornerSizes(new RelativeCornerSize(0.5f)).build());
        avatarBox.addView(avatar, new FrameLayout.LayoutParams(-1, -1));
        header.addView(avatarBox, new LinearLayout.LayoutParams(dp(context, 40), dp(context, 40)));
        BadgeFactory.bind(context, item, avatarBox);
        LinearLayout identity = new LinearLayout(context); identity.setOrientation(LinearLayout.VERTICAL);
        identity.addView(text(context, item.optString("nick", "用户"), 15, true, R.color.text_primary));
        String unavailableUid = item.optString("uid", item.optString("target_uid", ""));
        String published = "发布于 " + relativeTime(item.optString("created_at", ""));
        identity.addView(text(context, published, 12, false, R.color.text_secondary));
        LinearLayout.LayoutParams identityParams = new LinearLayout.LayoutParams(0, -2, 1f);
        identityParams.setMarginStart(dp(context, 10)); header.addView(identity, identityParams);
        body.addView(header);
        TextView unavailable = text(context, "动态已不可见", 15, false, R.color.text_secondary);
        LinearLayout.LayoutParams unavailableParams = new LinearLayout.LayoutParams(-1, -2); unavailableParams.topMargin = dp(context, 12);
        body.addView(unavailable, unavailableParams); card.addView(body);
        bindAvatar(context, item.optString("uid", ""), item.optString("avatar_url", ""), avatar, initial);
        // 不再放竖点：长按弹操作菜单，点击看「已失效」提示。
        card.setOnLongClickListener(v -> { if (remove != null) remove.onClick(card); return true; });
        card.setOnClickListener(v -> new com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder(context)
                .setTitle("动态已失效").setMessage("该动态已不可见").setNegativeButton("关闭", null).show());
        LinearLayout.LayoutParams cardParams = new LinearLayout.LayoutParams(-1, -2);
        cardParams.bottomMargin = dp(context, 12); card.setLayoutParams(cardParams);
        return card;
    }

    private static ActionView action(Context context, int iconRes, int count) {
        LinearLayout action = new LinearLayout(context); action.setGravity(Gravity.CENTER);
        action.setClickable(true); action.setFocusable(true);
        action.setBackgroundResource(R.drawable.bg_list_item_ripple);
        ImageView icon = new ImageView(context); icon.setImageResource(iconRes);
        action.addView(icon, new LinearLayout.LayoutParams(dp(context, 20), dp(context, 20)));
        TextView number = text(context, String.valueOf(Math.max(0, count)), 12, false, R.color.text_secondary);
        LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(-2, -2); p.setMarginStart(dp(context, 6));
        action.addView(number, p); return new ActionView(action, icon, number, Math.max(0, count));
    }

    private static void openDetail(Context context, JSONObject item) {
        openDetail(context, item, false);
    }

    /** @param openComment 进详情页后是否主动弹出评论输入弹窗（卡片「评论」按钮用）。 */
    private static void openDetail(Context context, JSONObject item, boolean openComment) {
        context.startActivity(new Intent(context, DynamicDetailActivity.class)
                .putExtra(DynamicDetailActivity.EXTRA_DYNAMIC_ID, item.optString("id"))
                .putExtra(DynamicDetailActivity.EXTRA_OPEN_COMMENT, openComment));
    }

    private static void toggleReaction(Context context, JSONObject item, ActionView view) {
        boolean before = item.optBoolean("is_liked");
        setOptimistic(context, view, item, "is_liked", !before);
        Map<String, String> fields = new LinkedHashMap<>(); fields.put("dynamic_id", item.optString("id"));
        fields.put("action", before ? "unlike" : "like");
        new tAccUtils(context.getApplicationContext()).postV2Json("dynamic_reaction2", fields, new tAccUtils.JsonCallback() {
            @Override public void onSuccess(JSONObject json) { view.root.post(() -> {
                boolean active = json.optBoolean("liked", !before); putBoolean(item, "is_liked", active);
                view.count = json.optInt("like_count", view.count); view.number.setText(String.valueOf(view.count));
                view.root.setEnabled(true); setActionState(context, view, active);
            }); }
            @Override public void onError(int code, String message) { view.root.post(() -> {
                view.root.setEnabled(true); setOptimistic(context, view, item, "is_liked", before); error(context, message);
            }); }
        });
        view.root.setEnabled(false);
    }

    private static void toggleCollection(Context context, JSONObject item, ActionView view) {
        boolean before = item.optBoolean("is_favorited");
        setOptimistic(context, view, item, "is_favorited", !before);
        Map<String, String> fields = new LinkedHashMap<>(); fields.put("target_type", "dynamic");
        fields.put("target_key", item.optString("id")); fields.put("action", before ? "remove" : "add");
        new tAccUtils(context.getApplicationContext()).postV2Json("collection_action2", fields, new tAccUtils.JsonCallback() {
            @Override public void onSuccess(JSONObject json) { view.root.post(() -> {
                boolean active = json.optBoolean("collected", !before); putBoolean(item, "is_favorited", active);
                view.root.setEnabled(true); setActionState(context, view, active);
            }); }
            @Override public void onError(int code, String message) { view.root.post(() -> {
                view.root.setEnabled(true); setOptimistic(context, view, item, "is_favorited", before); error(context, message);
            }); }
        });
        view.root.setEnabled(false);
    }

    private static void setOptimistic(Context context, ActionView view, JSONObject item, String key, boolean active) {
        boolean old = item.optBoolean(key); putBoolean(item, key, active);
        if (old != active) view.count = Math.max(0, view.count + (active ? 1 : -1));
        view.number.setText(String.valueOf(view.count)); setActionState(context, view, active);
    }

    private static void putBoolean(JSONObject item, String key, boolean value) {
        try { item.put(key, value); } catch (Exception ignored) { }
    }

    private static void setActionState(Context context, ActionView view, boolean active) {
        int color = com.typheye.wgpro.ui.widget.WGProColors.of(context, active ? R.color.brand_primary : R.color.text_secondary);
        view.icon.setColorFilter(color); view.number.setTextColor(color);
    }

    private static GradientDrawable circle(int color) {
        GradientDrawable drawable = new GradientDrawable(); drawable.setShape(GradientDrawable.OVAL);
        drawable.setColor(color); return drawable;
    }

    private static final class ActionView {
        final LinearLayout root; final ImageView icon; final TextView number; int count;
        ActionView(LinearLayout root, ImageView icon, TextView number, int count) {
            this.root = root; this.icon = icon; this.number = number; this.count = count;
        }
    }

    private static LinearLayout.LayoutParams weighted(Context context) {
        return new LinearLayout.LayoutParams(0, dp(context, 42), 1f);
    }

    private static TextView text(Context context, String value, int size, boolean bold, int color) {
        TextView text = new TextView(context); text.setText(value); text.setTextSize(size);
        text.setTextColor(com.typheye.wgpro.ui.widget.WGProColors.of(context, color));
        text.setTypeface(Typeface.DEFAULT, bold ? Typeface.BOLD : Typeface.NORMAL); return text;
    }

    private static String first(String value) {
        String clean = value == null ? "" : value.trim(); return clean.isEmpty() ? "用" : clean.substring(0, 1).toUpperCase();
    }

    public static String relativeTime(String raw) {
        if (raw == null || raw.trim().isEmpty()) return "未知时间";
        // 统一走 TimeLabels：除 yyyy-MM-dd HH:mm:ss 外还能解析 ISO8601 / 秒级时间戳，
        // 超出短时间范围时按「今天/昨天/M月d日」显示，避免详情里渗出原始时间戳。
        return TimeLabels.shortTime(raw);
    }

    public static void showActions(Context context, JSONObject item, View card) {
        showActions(context, item, card, null, null, null);
    }

    public static void showActions(Context context, JSONObject item, View card,
                                   @Nullable CharSequence prependLabel,
                                   @Nullable Runnable prependAction) {
        showActions(context, item, card, prependLabel, prependAction, null);
    }

    public static void showActions(Context context, JSONObject item, View card,
                                   @Nullable CharSequence prependLabel,
                                   @Nullable Runnable prependAction,
                                   @Nullable Runnable onChanged) {
        tAccUtils account = new tAccUtils(context.getApplicationContext());
        boolean self = item.optBoolean("is_self") || account.getUid().equals(item.optString("uid"));
        java.util.ArrayList<CharSequence> menu = new java.util.ArrayList<>();
        if (prependLabel != null) menu.add(prependLabel);
        if (self) {
            menu.add("删除");
            menu.add("分享");
        } else {
            menu.add("屏蔽");
            menu.add("举报");
            menu.add("分享");
        }
        CharSequence[] actions = menu.toArray(new CharSequence[0]);
        new WGProAlertDialogBuilder(context).setTitle("动态操作").setItems(actions, (dialog, which) -> {
            String action = actions[which].toString();
            if (prependLabel != null && prependLabel.toString().equals(action)) {
                if (prependAction != null) prependAction.run();
                return;
            }
            if ("分享".equals(action)) { share(context, account, item); return; }
            if ("删除".equals(action)) { confirmDelete(context, account, item, card, onChanged); return; }
            if ("屏蔽".equals(action)) {
                Map<String, String> fields = new LinkedHashMap<>(); fields.put("target_uid", item.optString("uid"));
                fields.put("action", "block"); postFeedback(context, account, "block_action2", fields, "已屏蔽该用户");
                return;
            }
            CommunityWeb.openReport(context, "dynamic", item.optString("id"),
                    item.optString("content", item.optString("nick", "动态")));
        }).show();
    }

    private static void confirmDelete(Context context, tAccUtils account, JSONObject item, View card,
                                      @Nullable Runnable onChanged) {
        new WGProAlertDialogBuilder(context).setTitle("删除动态")
                .setMessage("删除后无法恢复。").setNegativeButton("取消", null)
                .setPositiveButton("删除", (dialog, which) -> {
                    Map<String, String> fields = new LinkedHashMap<>(); fields.put("dynamic_id", item.optString("id"));
                    account.postV2Json("dynamic_delete2", fields, new tAccUtils.JsonCallback() {
                        @Override public void onSuccess(JSONObject json) { card.post(() -> {
                            if (context instanceof DynamicDetailActivity) ((DynamicDetailActivity) context).finish();
                            else if (onChanged != null) onChanged.run();
                            else card.setVisibility(View.GONE);
                        }); }
                        @Override public void onError(int code, String message) { card.post(() -> error(context, message)); }
                    });
                }).show();
    }

    private static void share(Context context, tAccUtils account, JSONObject item) {
        Intent send = new Intent(Intent.ACTION_SEND).setType("text/plain")
                .putExtra(Intent.EXTRA_TEXT, item.optString("content"));
        context.startActivity(Intent.createChooser(send, "分享动态"));
        Map<String, String> fields = new LinkedHashMap<>(); fields.put("dynamic_id", item.optString("id"));
        fields.put("channel", "system"); account.postV2Json("dynamic_share2", fields, new tAccUtils.JsonCallback() {
            @Override public void onSuccess(JSONObject json) { }
            @Override public void onError(int code, String message) { }
        });
    }

    private static void postFeedback(Context context, tAccUtils account, String action,
                                     Map<String, String> fields, String success) {
        long started = android.os.SystemClock.uptimeMillis();
        account.postV2Json(action, fields, new tAccUtils.JsonCallback() {
            @Override public void onSuccess(JSONObject json) { new android.os.Handler(context.getMainLooper())
                    .postDelayed(() -> new WGProAlertDialogBuilder(context).setTitle("操作成功").setMessage(success)
                            .setNegativeButton("关闭", null).show(), Math.max(0, 300 - (android.os.SystemClock.uptimeMillis() - started))); }
            @Override public void onError(int code, String message) { new android.os.Handler(context.getMainLooper())
                    .postDelayed(() -> error(context, message), Math.max(0, 300 - (android.os.SystemClock.uptimeMillis() - started))); }
        });
    }

    private static void error(Context context, String message) {
        new WGProAlertDialogBuilder(context).setTitle("操作失败").setMessage(message)
                .setNegativeButton("关闭", null).show();
    }

    private static void loadImage(Context context, String url, ImageView target,
                                  @Nullable View placeholder, @Nullable File cache) {
        if (cache != null && cache.isFile()) {
            Bitmap bitmap = BitmapFactory.decodeFile(cache.getAbsolutePath());
            if (bitmap != null) { target.setImageBitmap(bitmap); target.setVisibility(View.VISIBLE);
                if (placeholder != null) placeholder.setVisibility(View.GONE); }
        }
        if (url == null || url.isEmpty()) return;
        ImageCache.load(context, url, target, () -> {
            target.setVisibility(View.VISIBLE);
            if (placeholder != null) placeholder.setVisibility(View.GONE);
        });
    }

    private static int dp(Context context, int value) {
        return Math.round(value * context.getResources().getDisplayMetrics().density);
    }
}
