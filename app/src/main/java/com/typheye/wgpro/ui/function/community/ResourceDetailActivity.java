package com.typheye.wgpro.ui.function.community;

import android.os.Bundle;
import android.content.Intent;
import android.view.LayoutInflater;
import android.view.Menu;
import android.view.MenuItem;
import android.view.View;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.TextView;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;
import com.google.android.material.card.MaterialCardView;
import com.typheye.wgpro.R;
import com.typheye.wgpro.utils.tAccUtils;
import com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder;
import com.typheye.wgpro.ui.widget.WGProBottomSheetDialog;
import org.json.JSONArray;
import org.json.JSONObject;
import java.util.LinkedHashMap;
import java.util.Map;

public final class ResourceDetailActivity extends BaseSectionActivity {
    public static final String EXTRA_RESOURCE_JSON = "resource_json";
    private ResourceDetailFragment fragment;

    @Override protected String screenTitle() { return ""; }

    /** 资源详情：**保留**整页加载遮罩（原逻辑不变）。 */
    @Override protected boolean usesContentLoadingOverlay() { return true; }

    @Override protected Fragment createContent() {
        fragment = ResourceDetailFragment.newInstance(getIntent().getStringExtra(EXTRA_RESOURCE_JSON));
        return fragment;
    }

    @Override public boolean onCreateOptionsMenu(Menu menu) {
        MenuItem more = menu.add("更多").setIcon(R.drawable.ic_more_vertical_vector);
        more.setShowAsAction(MenuItem.SHOW_AS_ACTION_ALWAYS);
        return true;
    }

    @Override public boolean onOptionsItemSelected(MenuItem item) {
        if ("更多".contentEquals(item.getTitle())) { showActions(); return true; }
        return super.onOptionsItemSelected(item);
    }

    /** 右上角菜单：星标 / 分享 / 举报（星标从正文里挪到这里，与应用详情页一致）。 */
    private void showActions() {
        if (fragment == null) return;
        boolean starred = fragment.isStarred();
        CharSequence[] actions = new CharSequence[]{
                starred ? "移除星标" : "加入星标", "举报"};
        new WGProAlertDialogBuilder(this).setTitle("资源操作").setItems(actions, (dialog, which) -> {
            if (dialog instanceof WGProBottomSheetDialog) ((WGProBottomSheetDialog) dialog).dismissForReplacement();
            sectionToolbar().postDelayed(() -> {
                if (which == 0) fragment.toggleStar();
                else fragment.reportResource();
            }, 40L);
        }).show();
    }

    public static final class ResourceDetailFragment extends Fragment {
        private JSONObject resource = new JSONObject();
        private tAccUtils account;
        private MaterialCardView actionCard;
        /** 最近一次报价（决定底部按钮显示「获取」还是「图标+价格」） */
        private int quotedPrice = -1;
        private boolean quotedOwned = false;
        /** 云端已售罄：底部按钮直接显示「已售罄」 */
        private boolean quotedStockOut = false;
        /** 「保存到本机」针对已下载文件时，存着待复制的任务 */
        private com.typheye.wgpro.core.download.DownloadTask pendingSaveTask;
        private android.widget.ImageView actionIcon;
        /** 填充区域内的反色文字层 */
        private android.widget.TextView actionTextFill;
        private int lastFillWidth = -1;
        private CharSequence lastActionText = null;
        /** 段形胶囊状态：只在真正切换时重设形状（每个进度回调都重设背景会闪） */
        private boolean lastSplitState = false;
        private MaterialCardView actionDeleteCard;
        private View actionBar;
        private View actionFill;
        private TextView actionText;
        private android.widget.ImageView actionBlur;
        private androidx.activity.result.ActivityResultLauncher<Intent> saveLauncher;
        private volatile boolean starRequestPending;

        @Override public void onCreate(@Nullable Bundle state) {
            super.onCreate(state);
            saveLauncher = registerForActivityResult(
                    new androidx.activity.result.contract.ActivityResultContracts.StartActivityForResult(),
                    result -> {
                        if (result.getResultCode() != android.app.Activity.RESULT_OK
                                || result.getData() == null) return;
                        android.net.Uri uri = result.getData().getData();
                        if (uri == null) return;
                        if (pendingSaveTask != null) {      // 已下载 → 复制
                            copyToPicked(uri, pendingSaveTask);
                            pendingSaveTask = null;
                            return;
                        }
                        startDownload(com.typheye.wgpro.core.download.DownloadTask.DEST_LOCAL, uri);
                    });
        }

        static ResourceDetailFragment newInstance(String json) {
            ResourceDetailFragment f = new ResourceDetailFragment();
            Bundle b = new Bundle();
            b.putString("json", json == null ? "{}" : json);
            f.setArguments(b);
            return f;
        }

        @Nullable @Override public View onCreateView(@NonNull LayoutInflater inflater,
                                                     @Nullable android.view.ViewGroup parent, @Nullable Bundle state) {
            View root = inflater.inflate(R.layout.fragment_resource_detail, parent, false);
            BaseSectionActivity host = (BaseSectionActivity) requireActivity();
            host.showContentLoading();
            account = new tAccUtils(requireContext());
            JSONObject seed;
            try { seed = new JSONObject(requireArguments().getString("json", "{}")); }
            catch (Exception e) { seed = new JSONObject(); }
            String id = seed.optString("id", seed.optString("resource_id", seed.optString("target_key", "")));
            bind(root, seed);
            setupActionBar(root);
            if (id.matches("[a-fA-F0-9]{32}")) {
                Map<String, String> q = new LinkedHashMap<>(); q.put("resource_id", id);
                account.getV2Json("resource_detail2", q, false, new tAccUtils.JsonCallback() {
                    @Override public void onSuccess(@NonNull JSONObject json) {
                        if (!isAdded() || getActivity() == null) return;
                        requireActivity().runOnUiThread(() -> {
                            if (!isAdded()) return;
                            bind(root, json.optJSONObject("info"));
                            host.hideContentLoading();
                        });
                    }
                    @Override public void onError(int code, @NonNull String msg) {
                        if (!isAdded() || getActivity() == null) return;
                        requireActivity().runOnUiThread(host::hideContentLoading);
                    }
                });
                if (account.isLogin() && requireContext().getSharedPreferences("history_preferences",
                        android.content.Context.MODE_PRIVATE).getBoolean("enabled", true)) {
                    Map<String, String> h = new LinkedHashMap<>();
                    h.put("target_type", "resource"); h.put("target_key", id);
                    account.postV2Json("history_record2", h, new tAccUtils.JsonCallback() {
                        public void onSuccess(JSONObject j) { }
                        public void onError(int c, String m) { }
                    });
                }
            } else {
                host.hideContentLoading();
            }
            return root;
        }

        @Override public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
            super.onViewCreated(view, state);
            com.typheye.wgpro.core.download.DownloadManager.get().tasks()
                    .observe(getViewLifecycleOwner(), this::renderActionState);
            com.typheye.wgpro.core.state.ContentStatsStore.get().revision()
                    .observe(getViewLifecycleOwner(), revision -> {
                        String id = resource.optString("id");
                        if (!isAdded() || id.isEmpty() || getView() == null) return;
                        com.typheye.wgpro.core.state.ContentStatsStore.Stats stats =
                                com.typheye.wgpro.core.state.ContentStatsStore.get()
                                        .find(requireContext(),
                                                com.typheye.wgpro.core.state.ContentStatsStore.TYPE_RESOURCE,
                                                id);
                        if (stats == null) return;
                        try {
                            resource.put("download_count", stats.downloads);
                            resource.put("downloads", stats.downloads);
                            resource.put("collection_count", stats.stars);
                            resource.put("stars", stats.stars);
                            if (stats.collectedKnown) resource.put("is_collected", stats.collected);
                        } catch (Exception ignored) {
                        }
                        ((TextView) getView().findViewById(R.id.resource_detail_downloads))
                                .setText(formatCount(stats.downloads));
                        ((TextView) getView().findViewById(R.id.resource_detail_stars))
                                .setText(formatCount(stats.stars));
                    });
        }

        @Override
        public void onResume() {
            super.onResume();
            String id = resource.optString("id");
            if (!id.isEmpty()) {
                com.typheye.wgpro.core.state.ContentStatsStore.get().refresh(requireContext(),
                        com.typheye.wgpro.core.state.ContentStatsStore.TYPE_RESOURCE,
                        java.util.Collections.singletonList(id));
            }
        }

        private void bind(View root, JSONObject info) {
            if (info == null) return;
            resource = info;
            JSONArray stats = new JSONArray().put(resource);
            com.typheye.wgpro.core.state.ContentStatsStore.get().seed(requireContext(), stats);
            com.typheye.wgpro.core.state.ContentStatsStore.get().refresh(requireContext(),
                    com.typheye.wgpro.core.state.ContentStatsStore.TYPE_RESOURCE,
                    java.util.Collections.singletonList(resource.optString("id")));
            String title = info.optString("title", "未命名资源");
            TextView titleView = root.findViewById(R.id.resource_detail_title);
            TextView descriptionView = root.findViewById(R.id.resource_detail_description);
            titleView.setText(title);
            titleView.setOnClickListener(v -> com.typheye.wgpro.ui.widget.WGProHint.showInfo(
                    requireContext(), "资源名称", title));
            descriptionView.setText(info.optString("description", "暂无详细介绍")
                    .replaceAll("(?i)<br\\s*/?>", "\n"));
            com.typheye.wgpro.utils.AppUtils.longPressToCopy(descriptionView);

            // 发布者
            JSONObject author = info.optJSONObject("author");
            final String authorName = author == null ? "UID " + info.optString("uid", "--")
                    : author.optString("nick", "用户");
            TextView authorView = root.findViewById(R.id.resource_detail_author);
            authorView.setText(authorName);
            authorView.setOnClickListener(v -> com.typheye.wgpro.ui.widget.WGProHint.showInfo(
                    requireContext(), "发布者", "此资源由“" + authorName + "”发布。"));

            // 来源声明（服务端给，客户端兜底）
            String statement = info.optString("source_note", "").trim();
            if (statement.isEmpty()) {
                statement = info.optInt("uid", 0) == 10000 ? "资源来自互联网" : "资源由发布者创建";
            }
            TextView statementView = root.findViewById(R.id.resource_detail_statement);
            statementView.setText(statement);
            final String statementText = statement;
            statementView.setOnClickListener(v -> com.typheye.wgpro.ui.widget.WGProHint.showInfo(
                    requireContext(), "来源声明", statementDetail(statementText)));

            // 封面：有就显示（位置参考应用详情页的截图区），点击看大图
            // 旧直链已被 410 封禁，优先用 res 的签名封面；没有就异步解析后再补
            final String resourceKey = info.optString("id", resourceId());
            String coverUrl = ResourceCoverResolver.cover(resourceKey);
            if (coverUrl == null || coverUrl.isEmpty()) {
                coverUrl = info.optString("cover_url", info.optString("icon_url", "")).trim();
            }
            View coverScroll = root.findViewById(R.id.resource_detail_cover_scroll);
            com.google.android.material.imageview.ShapeableImageView coverView =
                    root.findViewById(R.id.resource_detail_cover);
            if (coverScroll != null && coverView != null) {
                if (coverUrl.isEmpty()) {
                    coverScroll.setVisibility(View.GONE);
                } else {
                    coverScroll.setVisibility(View.VISIBLE);
                    coverView.setShapeAppearanceModel(coverView.getShapeAppearanceModel().toBuilder()
                            .setAllCornerSizes(dp(16)).build());
                    final String coverUrlFinal = coverUrl;
                    com.typheye.wgpro.utils.ImageCache.loadBitmap(requireContext(), coverUrlFinal,
                            bitmap -> {
                                if (bitmap != null && isAdded()) coverView.setImageBitmap(bitmap);
                                else if (isAdded()) {
                                    // 加载失败（多半是旧直链）：等签名地址到货后补一次
                                    ResourceCoverResolver.fill(requireContext(), null, () -> {
                                        String fresh = ResourceCoverResolver.cover(resourceKey);
                                        if (fresh == null || fresh.isEmpty() || !isAdded()) return;
                                        com.typheye.wgpro.utils.ImageCache.loadBitmap(requireContext(), fresh,
                                                b2 -> { if (b2 != null && isAdded()) coverView.setImageBitmap(b2); });
                                    });
                                }
                            });
                    coverView.setOnClickListener(v -> viewCover());
                }
            }

            // 数据条：大小 / 下载 / 星标
            String size = humanSize(info.optLong("file_size", 0L));
            int downloads = info.optInt("download_count");
            int stars = info.optInt("collection_count");
            ((TextView) root.findViewById(R.id.resource_detail_size)).setText(size);
            ((TextView) root.findViewById(R.id.resource_detail_downloads)).setText(formatCount(downloads));
            ((TextView) root.findViewById(R.id.resource_detail_stars)).setText(formatCount(stars));
            tapMeta(root, R.id.resource_detail_cell_size, "大小",
                    "文件大小约 " + size + "，实际占用会因设备与解压方式略有差异。");
            tapMeta(root, R.id.resource_detail_cell_downloads, "下载",
                    "累计下载 " + formatCount(downloads) + " 次，统计的是通过腕管Pro发起的下载次数。");
            tapMeta(root, R.id.resource_detail_cell_stars, "星标",
                    "当前有 " + formatCount(stars) + " 位用户把此资源加入了星标。星标后可以在「我的 - 星标资源」里快速找到。");

            bindExtraInfo(root, info);
            bindMoreInfo(root, info);
        }

        /** 附加信息：读服务端 metadata（没有内容就整块隐藏）。 */
        private void bindExtraInfo(View root, JSONObject info) {
            View section = root.findViewById(R.id.resource_detail_extra_section);
            if (section == null) return;
            StringBuilder text = new StringBuilder();
            JSONObject metadata = info.optJSONObject("metadata");
            if (metadata != null) {
                java.util.Iterator<String> keys = metadata.keys();
                while (keys.hasNext()) {
                    String key = keys.next();
                    String value = metadata.optString(key, "").trim();
                    if (value.isEmpty()) continue;
                    if (text.length() > 0) text.append("\n");
                    text.append(key).append("：").append(value);
                }
            }
            if (text.length() == 0) {
                section.setVisibility(View.GONE);
                return;
            }
            section.setVisibility(View.VISIBLE);
            TextView body = root.findViewById(R.id.resource_detail_extra);
            body.setText(text.toString());
            com.typheye.wgpro.utils.AppUtils.longPressToCopy(body);
        }

        /** 更多：界面上还没展示过的字段。 */
        private void bindMoreInfo(View root, JSONObject info) {
            LinearLayout list = root.findViewById(R.id.resource_detail_info_list);
            if (list == null) return;
            list.removeAllViews();
            addInfoRow(list, "分类", categoryLabel(info.optString("category", "")));
            addInfoRow(list, "文件名", info.optString("file_name", ""));
            addInfoRow(list, "创建日期",
                    com.typheye.wgpro.utils.TimeLabels.shortTime(info.optString("created_at", "")));
            addInfoRow(list, "更新日期",
                    com.typheye.wgpro.utils.TimeLabels.shortTime(info.optString("updated_at", "")));
        }

        private void addInfoRow(LinearLayout list, String label, String value) {
            if (value == null || value.trim().isEmpty()) return;
            android.content.Context context = list.getContext();
            LinearLayout row = new LinearLayout(context);
            row.setOrientation(LinearLayout.HORIZONTAL);
            row.setGravity(android.view.Gravity.CENTER_VERTICAL);
            row.setPadding(0, dp(7), 0, dp(7));
            TextView labelView = new TextView(context);
            labelView.setText(label);
            labelView.setTextColor(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.text_secondary));
            labelView.setTextSize(15f);
            row.addView(labelView, new LinearLayout.LayoutParams(dp(84), -2));
            TextView valueView = new TextView(context);
            valueView.setText(value);
            valueView.setTextColor(com.typheye.wgpro.ui.widget.WGProColors.of(context, R.color.text_primary));
            valueView.setTextSize(15f);
            valueView.setSingleLine(true);
            valueView.setEllipsize(android.text.TextUtils.TruncateAt.END);
            row.addView(valueView, new LinearLayout.LayoutParams(0, -2, 1f));
            com.typheye.wgpro.utils.AppUtils.longPressToCopy(valueView);
            list.addView(row);
        }

        private void tapMeta(View root, int id, String title, String message) {
            View view = root.findViewById(id);
            if (view == null) return;
            view.setOnClickListener(v -> com.typheye.wgpro.ui.widget.WGProHint.showInfo(
                    requireContext(), title, message));
        }

        /** 字节数 → 人类可读（702.6 KB / 12.5 MB …）。 */
        private static String humanSize(long bytes) {
            if (bytes <= 0L) return "--";
            if (bytes < 1024L) return bytes + " B";
            double kb = bytes / 1024.0;
            if (kb < 1024.0) return String.format(java.util.Locale.US, "%.1f KB", kb);
            double mb = kb / 1024.0;
            if (mb < 1024.0) return String.format(java.util.Locale.US, "%.1f MB", mb);
            return String.format(java.util.Locale.US, "%.1f GB", mb / 1024.0);
        }

        private static String statementDetail(String statement) {
            if (statement != null && statement.contains("互联网")) {
                return "该资源由平台从互联网收集整理，版权归原作者所有；如有侵权请联系我们删除。";
            }
            return "该资源由发布者本人创建并发布，内容由发布者负责。";
        }

        private static String formatCount(int value) {
            return value >= 10000 ? (value / 10000) + "万" : String.valueOf(value);
        }

        private static String categoryLabel(String category) {
            String value = category == null ? "" : category.trim();
            switch (value) {
                case "app": return "应用";
                case "video": return "视频";
                case "music": return "音乐";
                case "share": return "文件";
                default: return value;
            }
        }

        private int dp(int value) {
            return Math.round(value * getResources().getDisplayMetrics().density);
        }

        /** 星标增删后立即刷新数据条上的星标数。 */
        private void updateStarCount() {
            View view = getView();
            if (view == null) return;
            int updated = Math.max(0, resource.optInt("collection_count"));
            ((TextView) view.findViewById(R.id.resource_detail_stars)).setText(formatCount(updated));
        }

        boolean isStarred() {
            com.typheye.wgpro.core.state.ContentStatsStore.Stats stats =
                    com.typheye.wgpro.core.state.ContentStatsStore.get().find(requireContext(),
                            com.typheye.wgpro.core.state.ContentStatsStore.TYPE_RESOURCE,
                            resource.optString("id"));
            if (stats != null && stats.collectedKnown) return stats.collected;
            return resource.optBoolean("is_collected");
        }

        /** 查看封面：用图片预览打开资源封面。 */
        void viewCover() {
            String cover = resource.optString("cover_url", resource.optString("icon_url", ""));
            if (cover.isEmpty()) { feedback("暂无封面", "该资源没有封面图"); return; }
            java.util.ArrayList<String> shots = new java.util.ArrayList<>();
            shots.add(cover);
            com.typheye.wgpro.ui.function.PreviewActivity.open(requireContext(), shots, 0);
        }

        void reportResource() {
            CommunityWeb.openReport(requireContext(), "resource",
                    resource.optString("id"), resource.optString("title", "资源"));
        }

        void toggleStar() {
            if (starRequestPending) return;
            if (!account.isLogin()) { feedback("请先登录", "登录后才能加入星标"); return; }
            starRequestPending = true;
            final String starAccountUid = account.getUid();
            final android.content.Context appContext = requireContext().getApplicationContext();
            final boolean before = isStarred();
            Map<String, String> f = new LinkedHashMap<>();
            f.put("target_type", "resource");
            f.put("target_key", resource.optString("id"));
            f.put("action", before ? "remove" : "add");
            WGProBottomSheetDialog progress = progress("正在更新星标...");
            long started = android.os.SystemClock.uptimeMillis();
            account.postV2Json("collection_action2", f, new tAccUtils.JsonCallback() {
                public void onSuccess(JSONObject j) {
                    if (!isAdded() || getActivity() == null) {
                        starRequestPending = false;
                        return;
                    }
                    if (!starAccountUid.equals(new tAccUtils(appContext).getUid())) {
                        starRequestPending = false;
                        return;
                    }
                    requireActivity().runOnUiThread(() -> {
                        View v = getView();
                        if (v == null || !isAdded()) {
                            starRequestPending = false;
                            return;
                        }
                        v.postDelayed(() -> {
                            starRequestPending = false;
                            progress.dismissForReplacement();
                            boolean collected = j.optBoolean("collected", !before);
                            int count = j.optInt("collection_count",
                                    resource.optInt("collection_count") + (collected ? 1 : -1));
                            try {
                                resource.put("is_collected", collected);
                                resource.put("collection_count", Math.max(0, count));
                                resource.put("stars", Math.max(0, count));
                            }
                            catch (Exception ignored) { }
                            updateStarCount();
                            com.typheye.wgpro.core.state.ContentStatsStore.get().collectionChanged(
                                    requireContext(),
                                    com.typheye.wgpro.core.state.ContentStatsStore.TYPE_RESOURCE,
                                    resource.optString("id"), collected, Math.max(0, count));
                            feedback("操作成功", resource.optBoolean("is_collected") ? "已加入星标" : "已移除星标");
                        }, delay(started));
                    });
                }
                public void onError(int c, String m) {
                    if (!isAdded() || getActivity() == null) {
                        starRequestPending = false;
                        return;
                    }
                    if (!starAccountUid.equals(new tAccUtils(appContext).getUid())) {
                        starRequestPending = false;
                        return;
                    }
                    requireActivity().runOnUiThread(() -> {
                        View v = getView();
                        if (v == null) {
                            starRequestPending = false;
                            return;
                        }
                        v.postDelayed(() -> {
                            starRequestPending = false;
                            progress.dismissForReplacement();
                            feedback("操作失败", m);
                        }, delay(started));
                    });
                }
            });
        }

        // ---- 底栏「获取」药丸（应用详情页同款逻辑） ----

        private void setupActionBar(View root) {
            actionCard = root.findViewById(R.id.resource_detail_action);
            actionIcon = root.findViewById(R.id.resource_detail_action_icon);
            actionTextFill = root.findViewById(R.id.resource_detail_action_text_fill);
            if (actionTextFill != null) actionTextFill.setTextColor(fillInkColor());
            actionDeleteCard = root.findViewById(R.id.resource_detail_action_delete);
            if (actionDeleteCard != null) {
                actionDeleteCard.setOnClickListener(v -> confirmDeleteDownload());
            }
            actionBar = root.findViewById(R.id.resource_detail_action_bar);
            actionFill = root.findViewById(R.id.resource_detail_action_fill);
            actionText = root.findViewById(R.id.resource_detail_action_text);
            actionBlur = root.findViewById(R.id.resource_detail_blur);
            com.typheye.wgpro.utils.BarBlurController.registerBar(requireContext(), actionBar);
            com.typheye.wgpro.utils.BarBlurController controller =
                    ((BaseSectionActivity) requireActivity()).blurController();
            View source = root.findViewById(R.id.resource_detail_content);
            if (controller != null) {
                controller.rebindSource(source);
                controller.addBackdrop(actionBlur);
            } else {
                com.typheye.wgpro.utils.BarBlurController.install(requireActivity(), source, actionBlur);
            }
            final int baseBottom = actionBar.getPaddingBottom();
            androidx.core.view.ViewCompat.setOnApplyWindowInsetsListener(root, (view, insets) -> {
                int inset = com.typheye.wgpro.utils.SystemBars.bottomInsetForView(view, insets);
                actionBar.setPadding(actionBar.getPaddingLeft(), actionBar.getPaddingTop(),
                        actionBar.getPaddingRight(), baseBottom + inset);
                return insets;
            });
            androidx.core.view.ViewCompat.requestApplyInsets(root);
            final View scroll = root.findViewById(R.id.resource_detail_scroll);
            root.getViewTreeObserver().addOnGlobalLayoutListener(() -> {
                int barHeight = actionBar.getHeight();
                if (barHeight > 0 && scroll instanceof androidx.core.widget.NestedScrollView) {
                    androidx.core.widget.NestedScrollView sv = (androidx.core.widget.NestedScrollView) scroll;
                    if (sv.getPaddingBottom() != barHeight) {
                        sv.setClipToPadding(false);
                        sv.setPadding(sv.getPaddingLeft(), sv.getPaddingTop(),
                                sv.getPaddingRight(), barHeight);
                    }
                }
            });
        }

        private void renderActionState(@Nullable java.util.List<com.typheye.wgpro.core.download.DownloadTask> tasks) {
            if (actionCard == null || actionText == null || !isAdded()) return;
            final String key = resourceId();
            com.typheye.wgpro.core.download.DownloadTask task = null;
            if (tasks != null) {
                for (com.typheye.wgpro.core.download.DownloadTask t : tasks) {
                    if (t.id.equals(key)) { task = t; break; }
                }
            }
            final com.typheye.wgpro.core.download.DownloadManager manager =
                    com.typheye.wgpro.core.download.DownloadManager.get();
            // 「未获得」是终态：先彻底清掉下载项（记录 + 已下文件），回到「获取」态再提示一次
            if (task != null
                    && task.status == com.typheye.wgpro.core.download.DownloadTask.STATUS_FAILED
                    && task.error != null && task.error.contains("未获得")) {
                manager.control(requireContext(), task.id,
                        com.typheye.wgpro.core.download.DownloadService.ACTION_REMOVE);
                manager.remove(task.id);
                task = null;
                quotedPrice = -1;
                if (isAdded()) {
                    new com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder(requireContext())
                            .setTitle("需要先获取")
                            .setMessage("该内容还没获取，请先用积分获取后再下载。")
                            .setNegativeButton("关闭", null)
                            .show();
                }
            }
            // 失败不静默：弹失败信息弹窗（带「重试」）
            final com.typheye.wgpro.core.download.DownloadTask failedTask = task;
            if (failedTask != null) {
                if (failedTask.status == com.typheye.wgpro.core.download.DownloadTask.STATUS_FAILED) {
                    com.typheye.wgpro.ui.widget.DownloadRetryFlow.notifyFailure(requireContext(), failedTask,
                            () -> com.typheye.wgpro.ui.widget.DownloadRetryFlow
                                    .retry(requireContext(), failedTask, null));
                } else {
                    com.typheye.wgpro.ui.widget.DownloadRetryFlow.resetNotification(failedTask);
                }
            }
            if (task == null) {
                if (actionDeleteCard != null) actionDeleteCard.setVisibility(View.GONE);
                applySplitPillShape(false);
                applyAcquireButton();
                actionCard.setEnabled(true);
                setActionFill(0);
                actionCard.setOnClickListener(v -> acquire());
                if (quotedPrice < 0) refreshQuoteForButton();
                return;
            }
            if (actionDeleteCard != null) actionDeleteCard.setVisibility(View.GONE);
            // 进度/等待/继续/重试/使用 状态：积分图标必须消失
            if (actionIcon != null) actionIcon.setVisibility(View.GONE);
            final com.typheye.wgpro.core.download.DownloadTask current = task;
            switch (task.status) {
                case com.typheye.wgpro.core.download.DownloadTask.STATUS_RUNNING:
                    setActionText(task.progress() + "%");
                    setActionFill(task.progress());
                    actionCard.setOnClickListener(v -> manager.control(requireContext(), current.id,
                            com.typheye.wgpro.core.download.DownloadService.ACTION_PAUSE));
                    break;
                case com.typheye.wgpro.core.download.DownloadTask.STATUS_QUEUED:
                    setActionText("等待中");
                    setActionFill(0);   // 排队中不显示半截进度
                    actionCard.setOnClickListener(v -> manager.control(requireContext(), current.id,
                            com.typheye.wgpro.core.download.DownloadService.ACTION_PAUSE));
                    break;
                case com.typheye.wgpro.core.download.DownloadTask.STATUS_PAUSED:
                    setActionText("继续");
                    setActionFill(task.progress());
                    actionCard.setOnClickListener(v -> manager.control(requireContext(), current.id,
                            com.typheye.wgpro.core.download.DownloadService.ACTION_RESUME));
                    break;
                case com.typheye.wgpro.core.download.DownloadTask.STATUS_FAILED:
                    setActionText("重试");
                    setActionFill(0);
                    // 重试 = 重新测速挑最快节点再下
                    actionCard.setOnClickListener(v -> com.typheye.wgpro.ui.widget.DownloadRetryFlow
                            .retry(requireContext(), current, null));
                    break;
                case com.typheye.wgpro.core.download.DownloadTask.STATUS_COMPLETED:
                    if (actionDeleteCard != null) actionDeleteCard.setVisibility(View.VISIBLE);
                    applySplitPillShape(true);
                    if (actionIcon != null) actionIcon.setVisibility(View.GONE);
                    setActionText("使用");
                    setActionFill(0);
                    actionCard.setOnClickListener(v -> showOperationSheet());
                    if (actionDeleteCard != null) {
                        actionDeleteCard.setOnClickListener(v -> confirmDeleteDownload());
                    }
                    break;
                default:
                    break;
            }
        }


    /** 填充区域反色文字的颜色：填充亮 → 深墨；填充深 → 白字（深浅模式都清楚）。 */
    private int fillInkColor() {
        int fill = com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder.resolveThemeColor(
                requireContext(), "colorPrimary", R.color.brand_primary);
        return androidx.core.graphics.ColorUtils.calculateLuminance(fill) > 0.5
                ? requireContext().getColor(R.color.text_on_fill)
                : requireContext().getColor(R.color.white);
    }

        /** 药丸文字：常规层 + 填充区域反色层同步。 */
        private void setActionText(CharSequence text) {
            if (text == null) text = "";
            if (android.text.TextUtils.equals(lastActionText, text)) return;
            lastActionText = text;
            if (actionText != null) actionText.setText(text);
            if (actionTextFill != null) actionTextFill.setText(text);
        }

        /** 反色层按填充宽度裁剪；填充为 0 时隐藏。 */
        private void clipActionTextFill(int fillWidth) {
            if (actionTextFill == null || actionCard == null) return;
            if (fillWidth <= 0) {
                if (actionTextFill.getVisibility() != View.INVISIBLE) {
                    actionTextFill.setVisibility(View.INVISIBLE);
                }
                return;
            }
            if (actionTextFill.getVisibility() != View.VISIBLE) {
                actionTextFill.setVisibility(View.VISIBLE);
            }
            int clipHeight = Math.max(actionTextFill.getHeight(), actionCard.getHeight());
            actionTextFill.setClipBounds(new android.graphics.Rect(0, 0, fillWidth, clipHeight));
        }

        private void setActionFill(int progress) {
            if (actionCard == null || actionFill == null) return;
            int width = actionCard.getWidth();
            if (width <= 0) {
                actionCard.post(() -> setActionFill(progress));
                return;
            }
            int desired = Math.max(0, Math.round(width * progress / 100f));
            if (desired == lastFillWidth) return;
            lastFillWidth = desired;
            android.view.ViewGroup.LayoutParams params = actionFill.getLayoutParams();
            if (params.width != desired) {
                params.width = desired;
                actionFill.setLayoutParams(params);
            }
            clipActionTextFill(desired);
        }

        /**
         * 「获取」入口：先问服务端报价——免费或已拥有 → 直接进入保存/下载；
         * 要扣积分 → 弹「获取」弹窗，交易成功后再进入保存/下载。
         */
        private void acquire() {
            // 已有任务就别重复走获取流程
            java.util.List<com.typheye.wgpro.core.download.DownloadTask> existingTasks =
                    com.typheye.wgpro.core.download.DownloadManager.get().tasks().getValue();
            if (existingTasks != null) {
                String key = resourceId();
                for (com.typheye.wgpro.core.download.DownloadTask t : existingTasks) {
                    if (!t.id.equals(key)) continue;
                    if (t.status == com.typheye.wgpro.core.download.DownloadTask.STATUS_COMPLETED) {
                        showOperationSheet();
                        return;
                    }
                    if (t.isActive()) return;
                }
            }
            final android.content.Context context = requireContext();
            final String key = resourceId();
            if (key == null || key.isEmpty()) { launchSavePicker(); return; }
            com.typheye.wgpro.ui.widget.Points.refresh(context, null);
            com.typheye.wgpro.utils.tPointsUtils.quote(context, "resource", key,
                    new com.typheye.wgpro.utils.tPointsUtils.JsonCallback() {
                        @Override
                        public void onSuccess(@NonNull org.json.JSONObject info) {
                            int price = info.optInt("price", 0);
                            boolean owned = info.optBoolean("owned", price <= 0);
                            if (!isAdded()) return;   // 异步回调可能在 detach 后回来
                            quotedPrice = price;
                            quotedOwned = owned;
                            quotedStockOut = "out_of_stock".equals(info.optString("stock_state", ""));
                            com.typheye.wgpro.utils.tPointsUtils.cachePrice(context, "resource", key, price, owned);
                            if (!quotedStockOut && (price <= 0 || owned)) {
                                applyAcquireButton();
                                launchSavePicker();
                            } else {
                                applyAcquireButton();
                                showDownloadSheet(price, info.optString("stock_label", "有库存"),
                                        info.optInt("total", 0), info.optString("stock_state", ""),
                                        info.optString("sold_out_note", ""),
                                        info.optBoolean("enough", true));
                            }
                        }

                        @Override
                        public void onError(int status, @NonNull String message,
                                            @Nullable org.json.JSONObject info) {
                            int cachedPrice = com.typheye.wgpro.utils.tPointsUtils.cachedPrice(context, "resource", key);
                            boolean cachedOwned = com.typheye.wgpro.utils.tPointsUtils.cachedOwned(context, "resource", key);
                            if (cachedPrice == 0 || cachedOwned) { launchSavePicker(); return; }
                            if (!isAdded()) return;
                            com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(),
                                    status == 401 ? "请先登录" : "获取失败",
                                    status == 401 ? "登录后才能获取该资源。" : message + "，请稍后再试。");
                        }
                    });
        }

        /** 「获取」弹窗：定价头部（库存 | 账户可用积分）+ 使用积分支付 / 使用兑换代码 / 找他人代付。 */
        private void showDownloadSheet(int price, String stockLabel, int availableTotal,
                                       String stockState, String soldOutNote, boolean enough) {
            if (!isAdded()) return;
            // 已售罄：同一张定价卡 + 分组（星标单项 + 分享资源链接）
            if ("out_of_stock".equals(stockState)) {
                showSoldOutSheet(price, stockLabel, availableTotal);
                return;
            }
            java.util.List<String> labels = new java.util.ArrayList<>();
            final java.util.List<Integer> codes = new java.util.ArrayList<>();
            if (enough) {   // 积分不足时不显示「使用积分支付」
                labels.add("使用积分支付");
                codes.add(0);
            }
            labels.add("使用兑换代码");
            codes.add(1);
            labels.add("找他人代付");
            codes.add(2);
            com.typheye.wgpro.ui.widget.GetSheet.show(requireContext(), price, stockLabel,
                    availableTotal, labels, (dialog, which) -> {
                        int code = codes.get(which);
                        if (code == 0) {
                            confirmAndPay(price, "balance", "");
                        } else if (code == 1) {
                            com.typheye.wgpro.ui.widget.GetSheet.showRedeem(requireContext(), price,
                                    redeemCode -> confirmAndPay(price, "redeem", redeemCode));
                        } else {
                            com.typheye.wgpro.ui.widget.WGProHint.showInfo(requireContext(), "找他人代付",
                                    "把该资源的分享链接发给好友，由对方为你获取。");
                        }
                    });
        }

        /** 「使用 | 删除」并排 = 分段胶囊（左只留左圆角、右只留右圆角）。 */
        private void applySplitPillShape(boolean split) {
            if (split == lastSplitState && actionCard != null) return;
            lastSplitState = split;
            final float radius = 25f * getResources().getDisplayMetrics().density;
            if (actionCard != null) {
                com.google.android.material.shape.ShapeAppearanceModel model = split
                        ? com.google.android.material.shape.ShapeAppearanceModel.builder()
                            .setTopLeftCorner(com.google.android.material.shape.CornerFamily.ROUNDED, radius)
                            .setBottomLeftCorner(com.google.android.material.shape.CornerFamily.ROUNDED, radius)
                            .setTopRightCorner(com.google.android.material.shape.CornerFamily.ROUNDED, 0f)
                            .setBottomRightCorner(com.google.android.material.shape.CornerFamily.ROUNDED, 0f)
                            .build()
                        : com.google.android.material.shape.ShapeAppearanceModel.builder()
                            .setAllCorners(com.google.android.material.shape.CornerFamily.ROUNDED, radius)
                            .build();
                actionCard.setShapeAppearanceModel(model);
            }
            if (actionDeleteCard != null) {
                actionDeleteCard.setShapeAppearanceModel(
                        com.google.android.material.shape.ShapeAppearanceModel.builder()
                                .setTopLeftCorner(com.google.android.material.shape.CornerFamily.ROUNDED, 0f)
                                .setBottomLeftCorner(com.google.android.material.shape.CornerFamily.ROUNDED, 0f)
                                .setTopRightCorner(com.google.android.material.shape.CornerFamily.ROUNDED, radius)
                                .setBottomRightCorner(com.google.android.material.shape.CornerFamily.ROUNDED, radius)
                                .build());
            }
        }

        /** 已售罄：定价卡 + 「加入/移出星标」单项 + 「分享资源链接」。 */
        private void showSoldOutSheet(int price, String stockLabel, int availableTotal) {
            final boolean starred = isStarred();
            java.util.List<String> labels = new java.util.ArrayList<>();
            final java.util.List<Integer> codes = new java.util.ArrayList<>();
            labels.add(starred ? "将该资源移出星标" : "将该资源加入星标");
            codes.add(0);
            labels.add("分享资源链接");
            codes.add(1);
            com.typheye.wgpro.ui.widget.GetSheet.show(requireContext(), price, stockLabel,
                    availableTotal, labels, (dialog, which) -> {
                        if (codes.get(which) == 0) toggleStarFromSheet(!starred);
                        else shareDownloadLink();
                    });
        }

        /** 售罄卡片里的星标切换（复用现成的 collection_action2 逻辑）。 */
        private void toggleStarFromSheet(boolean add) {
            if (!isAdded() || starRequestPending) return;
            final android.content.Context context = requireContext();
            final String starAccountUid = new tAccUtils(context).getUid();
            starRequestPending = true;
            java.util.Map<String, String> f = new java.util.LinkedHashMap<>();
            f.put("target_type", "resource");
            f.put("target_key", resource.optString("id"));
            f.put("action", add ? "add" : "remove");
            new com.typheye.wgpro.utils.tAccUtils(context).postV2Json("collection_action2", f,
                    new com.typheye.wgpro.utils.tAccUtils.JsonCallback() {
                        @Override
                        public void onSuccess(org.json.JSONObject j) {
                            starRequestPending = false;
                            if (!starAccountUid.equals(new tAccUtils(context).getUid())) return;
                            boolean collected = j.optBoolean("collected", add);
                            int count = j.optInt("collection_count",
                                    resource.optInt("collection_count") + (collected ? 1 : -1));
                            count = Math.max(0, count);
                            try {
                                resource.put("is_collected", collected);
                                resource.put("collection_count", count);
                                resource.put("stars", count);
                            }
                            catch (Exception ignored) { }
                            com.typheye.wgpro.core.state.ContentStatsStore.get().collectionChanged(
                                    context, com.typheye.wgpro.core.state.ContentStatsStore.TYPE_RESOURCE,
                                    resource.optString("id"), collected, count);
                            updateStarCount();
                            com.typheye.wgpro.ui.widget.WGProHint.show(context,
                                    collected ? "已加入星标" : "已移出星标");
                        }

                        @Override
                        public void onError(int c, @NonNull String m) {
                            starRequestPending = false;
                            if (!starAccountUid.equals(new tAccUtils(context).getUid())) return;
                            com.typheye.wgpro.ui.widget.WGProHint.showError(context, "操作失败", m);
                        }
                    });
        }

        /** 付费且未拥有 → 「积分图标 + 纯数字价格」。 */
        private void applyAcquireButton() {
            if (actionText == null) return;
            if (quotedStockOut) {
                setActionText("已售罄");
                if (actionIcon != null) actionIcon.setVisibility(View.GONE);
                return;
            }
            boolean paid = quotedPrice > 0 && !quotedOwned;
            if (paid) {
                setActionText(String.valueOf(quotedPrice));
                if (actionIcon != null) {
                    actionIcon.setVisibility(View.VISIBLE);
                    actionIcon.setColorFilter(actionText.getCurrentTextColor());
                }
            } else {
                setActionText("获取");
                if (actionIcon != null) actionIcon.setVisibility(View.GONE);
            }
        }

        /** 拉一次报价用于底部按钮（失败用本地缓存兜底）。 */
        private void refreshQuoteForButton() {
            final android.content.Context context = requireContext();
            final String key = resourceId();
            if (key == null || key.isEmpty()) return;
            com.typheye.wgpro.utils.tPointsUtils.quote(context, "resource", key,
                    new com.typheye.wgpro.utils.tPointsUtils.JsonCallback() {
                        @Override
                        public void onSuccess(@NonNull org.json.JSONObject info) {
                            quotedPrice = info.optInt("price", 0);
                            quotedOwned = info.optBoolean("owned", quotedPrice <= 0);
                            quotedStockOut = "out_of_stock".equals(info.optString("stock_state", ""));
                            com.typheye.wgpro.utils.tPointsUtils.cachePrice(context, "resource", key,
                                    quotedPrice, quotedOwned);
                            if (isAdded()) applyAcquireButton();
                        }

                        @Override
                        public void onError(int status, @NonNull String message,
                                            @Nullable org.json.JSONObject info) {
                            int cached = com.typheye.wgpro.utils.tPointsUtils.cachedPrice(context, "resource", key);
                            quotedPrice = Math.max(0, cached);
                            quotedOwned = com.typheye.wgpro.utils.tPointsUtils.cachedOwned(context, "resource", key);
                            if (isAdded()) applyAcquireButton();
                        }
                    });
        }

        /** 「删除」按钮：先二次确认，再清掉下载记录与已下文件。 */
        private void confirmDeleteDownload() {
            if (!isAdded()) return;
            com.typheye.wgpro.ui.widget.GetSheet.showDeleteConfirm(requireContext(),
                    resource.optString("title", resource.optString("name", "该资源")),
                    this::deleteCurrentDownload);
        }

        /** 清掉下载记录与已下文件。 */
        private void deleteCurrentDownload() {
            final String key = resourceId();
            if (key == null || key.isEmpty()) return;
            com.typheye.wgpro.core.download.DownloadManager.get().control(requireContext(), key,
                    com.typheye.wgpro.core.download.DownloadService.ACTION_REMOVE);
        }

        /** 二次确认 → 云端下发验证码 → 输入验证码完成交易 → 进入保存/下载。 */
        private void confirmAndPay(int price, String payMethod, String redeemCode) {
            final android.content.Context context = requireContext();
            final String key = resourceId();
            String name = resource.optString("title", resource.optString("name", "该资源"));
            com.typheye.wgpro.ui.widget.GetSheet.showConfirm(context, name, price, payMethod, () ->
                    // 请求验证码期间必须有进度（底部弹窗圆形进度 + 取消）
                    com.typheye.wgpro.ui.widget.WGProProgressRunner.run(this, "获取验证码",
                            "正在向你的邮箱发送验证码，请稍候…",
                            completion -> com.typheye.wgpro.utils.tPointsUtils.verifySend(
                                    context, "resource", key, payMethod, redeemCode,
                                    new com.typheye.wgpro.utils.tPointsUtils.JsonCallback() {
                                        @Override
                                        public void onSuccess(@NonNull org.json.JSONObject info) {
                                            completion.success(info);
                                        }

                                        @Override
                                        public void onError(int status, @NonNull String message,
                                                            @Nullable org.json.JSONObject info) {
                                            completion.error(status, message);
                                        }
                                    }),
                            new com.typheye.wgpro.ui.widget.WGProProgressRunner.Callback() {
                                @Override public void success(@NonNull org.json.JSONObject info) {
                                    if (!isAdded()) return;
                                    String txnNo = info.optString("txn_no", "");
                                    String debugCode = info.optString("debug_code", "");
                                    com.typheye.wgpro.ui.widget.GetSheet.showVerifyCode(
                                            requireContext(), txnNo,
                                            debugCode.isEmpty() ? null : debugCode,
                                            info.optInt("expires_in", 300),
                                            code -> completePurchase(txnNo, code));
                                }

                                @Override public void error(int status, @NonNull String message) {
                                    if (!isAdded()) return;
                                    showPayError(status, message);
                                }
                            }));
        }

        /** 凭验证码完成扣费。 */
        private void completePurchase(String txnNo, String code) {
            final android.content.Context context = requireContext();
            com.typheye.wgpro.utils.tPointsUtils.purchase(context, txnNo, code, null,
                    new com.typheye.wgpro.utils.tPointsUtils.JsonCallback() {
                        @Override
                        public void onSuccess(@NonNull org.json.JSONObject info) {
                            com.typheye.wgpro.ui.widget.Points.apply(
                                    info.optInt("balance", com.typheye.wgpro.ui.widget.Points.balance),
                                    info.optInt("gift", com.typheye.wgpro.ui.widget.Points.gift));
                            int charged = info.optInt("charged", 0);
                            if (charged > 0) {
                                com.typheye.wgpro.ui.widget.WGProHint.show(context,
                                        "已扣除 " + charged + " 积分");
                            }
                            if (!isAdded()) return;
                            launchSavePicker();
                        }

                        @Override
                        public void onError(int status, @NonNull String message,
                                            @Nullable org.json.JSONObject info) {
                            if (!isAdded()) return;
                            showPayError(status, message);
                        }
                    });
        }

        /** 交易失败的统一提示。 */
        private void showPayError(int status, String message) {
            if (status == 402) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(),
                        "积分不足", message + "，可以先兑换积分再获取。");
            } else if (status == 409) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "已售罄", message);
            } else if (status == 401) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(),
                        "请先登录", "登录后才能获取该资源。");
            } else {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "获取失败", message);
            }
        }

        /** 「使用」：已下载后的动作（保存到本机 / 用其他应用打开 / 分享资源链接）。 */
        private void showOperationSheet() {
            java.util.List<String> labels = new java.util.ArrayList<>();
            labels.add("保存到本机");
            labels.add("用其他应用打开");
            labels.add("分享资源链接");
            com.typheye.wgpro.ui.widget.GetSheet.showActions(requireContext(), "使用", labels,
                    (dialog, which) -> {
                        if (which == 0) saveExistingFile();
                        else if (which == 1) openDownloaded();
                        else shareDownloadLink();
                    });
        }

        /** 已下载文件在本地的位置（找不到返回 null）。 */
        @Nullable
        private java.io.File downloadFile(com.typheye.wgpro.core.download.DownloadTask task) {
            try {
                java.io.File managed = com.typheye.wgpro.core.download.DownloadFiles
                        .canonicalFile(requireContext(), task);
                if (managed != null) return managed;
                String path = task.localPath;
                if (path != null && !path.isEmpty() && !path.startsWith("content://")) {
                    java.io.File direct = new java.io.File(path);
                    if (direct.isFile() && task.targetUri != null
                            && task.targetUri.equals(path)) return direct;
                }
            } catch (Exception ignored) { }
            return null;
        }

        /** 当前资源对应的下载任务（没有则 null）。 */
        @Nullable
        private com.typheye.wgpro.core.download.DownloadTask currentTask() {
            java.util.List<com.typheye.wgpro.core.download.DownloadTask> tasks =
                    com.typheye.wgpro.core.download.DownloadManager.get().tasks().getValue();
            if (tasks == null) return null;
            String key = resourceId();
            for (com.typheye.wgpro.core.download.DownloadTask t : tasks) {
                if (t.id.equals(key)) return t;
            }
            return null;
        }

        /** 「保存到本机」：已下载 → 选位置后复制（不重新下载）。 */
        private void saveExistingFile() {
            com.typheye.wgpro.core.download.DownloadTask task = currentTask();
            if (task == null || downloadFile(task) == null) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "无法保存", "本地文件不存在，请重新下载");
                return;
            }
            pendingSaveTask = task;
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*")
                    .putExtra(Intent.EXTRA_TITLE, suggestedFileName());
            try {
                saveLauncher.launch(intent);
            } catch (Exception e) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "无法保存", "无法打开文件保存窗口");
            }
        }

        /** 把已下载文件复制到 SAF 选定的位置。 */
        private void copyToPicked(android.net.Uri target, com.typheye.wgpro.core.download.DownloadTask task) {
            java.io.File source = downloadFile(task);
            if (source == null) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "保存失败", "本地文件不存在");
                return;
            }
            try (java.io.InputStream in = new java.io.FileInputStream(source);
                 java.io.OutputStream out = requireContext().getContentResolver().openOutputStream(target)) {
                if (out == null) throw new java.io.IOException("无法写入所选位置");
                byte[] buffer = new byte[8192];
                int read;
                while ((read = in.read(buffer)) > 0) out.write(buffer, 0, read);
                com.typheye.wgpro.ui.widget.WGProHint.show(requireContext(), "已保存到所选位置");
            } catch (Exception e) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "保存失败",
                        e.getMessage() == null ? "写入失败" : e.getMessage());
            }
        }

        /** 「用其他应用打开」：用 FileProvider 把本地文件交给系统打开方式。 */
        private void openDownloaded() {
            com.typheye.wgpro.core.download.DownloadTask task = currentTask();
            java.io.File file = task == null ? null : downloadFile(task);
            if (file == null) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "无法打开", "本地文件不存在，请重新下载");
                return;
            }
            try {
                android.net.Uri uri = androidx.core.content.FileProvider.getUriForFile(requireContext(),
                        requireContext().getPackageName() + ".fileprovider", file);
                String mime = task.mimeType == null || task.mimeType.isEmpty()
                        ? "*/*" : task.mimeType;
                Intent intent = new Intent(Intent.ACTION_VIEW)
                        .setDataAndType(uri, mime)
                        .addFlags(Intent.FLAG_GRANT_READ_URI_PERMISSION);
                startActivity(Intent.createChooser(intent, "打开方式"));
            } catch (Exception e) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "无法打开",
                        e.getMessage() == null ? "没有可用的打开方式" : e.getMessage());
            }
        }

        /** 分享资源链接（优先分享详情页地址，其次文件地址）。 */
        private void shareDownloadLink() {
            String title = resource.optString("title", "资源");
            // 统一走资源分享页；原来会回退到签名直链（绑 uid、10 分钟过期）
            String link = com.typheye.wgpro.utils.WGProShareLinks.resourceUrl(resource);
            android.content.Intent share = new android.content.Intent(android.content.Intent.ACTION_SEND)
                    .setType("text/plain")
                    .putExtra(android.content.Intent.EXTRA_TEXT,
                            com.typheye.wgpro.utils.WGProShareLinks.shareText(title, link));
            try {
                startActivity(android.content.Intent.createChooser(share, "分享给好友"));
            } catch (Exception e) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "分享失败", "没有可用的分享应用");
            }
        }

        private void launchSavePicker() {
            Intent intent = new Intent(Intent.ACTION_CREATE_DOCUMENT)
                    .addCategory(Intent.CATEGORY_OPENABLE)
                    .setType("*/*")
                    .putExtra(Intent.EXTRA_TITLE, suggestedFileName());
            try {
                saveLauncher.launch(intent);
            } catch (Exception e) {
                com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), "无法保存", "无法打开文件保存窗口");
            }
        }

        private String suggestedFileName() {
            String name = resource.optString("title", "resource");
            String clean = name.replaceAll("[\\\\/:*?\"<>|]", "_").trim();
            if (clean.isEmpty()) clean = "resource";
            String url = resource.optString("file_url", resource.optString("download_url", ""));
            int dot = url.lastIndexOf('.');
            int slash = url.lastIndexOf('/');
            if (dot > slash && dot >= 0) {
                String ext = url.substring(dot);
                if (ext.length() <= 6) return clean + ext;
            }
            return clean;
        }

        private void startDownload(int destination) {
            startDownload(destination, null);
        }

        private void startDownload(int destination, @Nullable android.net.Uri targetUri) {
            final String resourceId = resourceId();
            final String direct = resource.optString("file_url", resource.optString("download_url", ""));
            if (!account.isLogin() || !resourceId.matches("[a-fA-F0-9]{32}")) {
                enqueue(direct, destination, targetUri);
                return;
            }
            Map<String, String> f = new LinkedHashMap<>();
            f.put("resource_id", resourceId);
            WGProBottomSheetDialog progress = progress("正在准备下载...");
            long started = android.os.SystemClock.uptimeMillis();
            account.postV2Json("resource_download2", f, new tAccUtils.JsonCallback() {
                public void onSuccess(JSONObject j) {
                    if (!isAdded() || getActivity() == null) return;
                    final String url = j.optString("download_url", direct);
                    final int downloads = j.optInt("download_count", -1);
                    requireActivity().runOnUiThread(() -> {
                        View v = getView();
                        if (v == null) return;
                        v.postDelayed(() -> {
                            progress.dismissForReplacement();
                            if (downloads >= 0) {
                                try {
                                    resource.put("download_count", downloads);
                                    resource.put("downloads", downloads);
                                } catch (Exception ignored) {
                                }
                                com.typheye.wgpro.core.state.ContentStatsStore.get().downloadChanged(
                                        requireContext(),
                                        com.typheye.wgpro.core.state.ContentStatsStore.TYPE_RESOURCE,
                                        resourceId, downloads);
                                ((TextView) v.findViewById(R.id.resource_detail_downloads))
                                        .setText(formatCount(downloads));
                            }
                            enqueue(url, destination, targetUri);
                        }, delay(started));
                    });
                }
                public void onError(int c, String m) {
                    if (!isAdded() || getActivity() == null) return;
                    requireActivity().runOnUiThread(() -> {
                        View v = getView();
                        if (v == null) return;
                        v.postDelayed(() -> { progress.dismissForReplacement(); feedback("下载失败", m); }, delay(started));
                    });
                }
            });
        }

        private void enqueue(String url, int destination) {
            enqueue(url, destination, null);
        }

        /** 拿到下载权限后：先弹「下载测速」底部弹窗（进度条 + 取消），再真正入队。 */
        private void enqueue(String url, int destination, @Nullable android.net.Uri targetUri) {
            if (url == null || url.isEmpty()) { feedback("下载失败", "无法获取下载地址"); return; }
            if (!isAdded()) return;
            com.typheye.wgpro.ui.widget.DownloadProbeSheet.start(requireContext(),
                    resource.optString("title", "资源"), url,
                    resource.optJSONArray("download_mirrors"),
                    new com.typheye.wgpro.ui.widget.DownloadProbeSheet.Callback() {
                        @Override
                        public void onReady(@NonNull String chosen) {
                            if (!isAdded()) return;
                            enqueueNow(chosen, url, destination, targetUri);
                        }

                        @Override
                        public void onCancelled() {
                            // 用户取消：本次不下载（权限/已购不受影响）
                        }
                    });
        }

        private void enqueueNow(String url, String authoritativeUrl, int destination,
                                @Nullable android.net.Uri targetUri) {
            com.typheye.wgpro.core.download.DownloadTask task =
                    new com.typheye.wgpro.core.download.DownloadTask(
                            resourceId(), resource.optString("title", "未命名资源"),
                            resource.optString("cover_url", resource.optString("icon_url", "")),
                            url, resource.optString("size", ""), destination,
                            "resource", resource.toString());
            task.mimeType = com.typheye.wgpro.core.download.DownloadFiles.mimeTypeFor(
                    resource.optString("file_name", ""), "application/octet-stream");
            if (targetUri != null) task.targetUri = targetUri.toString();
            task.fallbackUrl = authoritativeUrl;   // 镜像失败回退权威地址
            com.typheye.wgpro.core.download.DownloadManager.get().enqueue(requireContext(), task);
        }

        private String resourceId() {
            return resource.optString("id", resource.optString("resource_id", ""));
        }

        private WGProBottomSheetDialog progress(String message) {
            View v = View.inflate(requireContext(), R.layout.progress_dialog, null);
            ((TextView) v.findViewById(android.R.id.message)).setText(message);
            WGProBottomSheetDialog d = new WGProAlertDialogBuilder(requireContext())
                    .setTitle("处理中").setView(v).setCancelable(false).create();
            d.show();
            return d;
        }

        private long delay(long started) {
            return Math.max(0, 300L - (android.os.SystemClock.uptimeMillis() - started));
        }

        private void feedback(String title, String message) {
            new WGProAlertDialogBuilder(requireContext()).setTitle(title)
                    .setMessage(message == null || message.isEmpty() ? "请稍后重试" : message)
                    .setNegativeButton("关闭", null).show();
        }
    }
}
