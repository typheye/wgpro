package com.typheye.wgpro.ui.main.mainFragments;

import android.content.Intent;
import android.content.Context;
import android.database.Cursor;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.text.InputFilter;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;
import androidx.recyclerview.widget.RecyclerView;
import androidx.viewpager2.widget.ViewPager2;
import androidx.swiperefreshlayout.widget.SwipeRefreshLayout;
import androidx.core.widget.NestedScrollView;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.typheye.wgpro.R;
import com.typheye.wgpro.core.xms.UIParams;
import com.typheye.wgpro.data.DeviceDatabase;
import com.typheye.wgpro.ui.function.WebActivity;
import com.typheye.wgpro.ui.function.device.AddDeviceActivity;
import com.typheye.wgpro.ui.main.MainActivity;
import com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder;
import com.typheye.wgpro.ui.widget.WGProBottomSheetDialog;
import com.typheye.wgpro.ui.widget.WGProProgressRunner;
import com.typheye.wgpro.utils.tAccUtils;

import org.json.JSONArray;
import org.json.JSONObject;

import java.util.Arrays;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;

public class DeviceFragment extends Fragment {

    /** 当前可见实例（主内容是 ViewPager2，外面拿不到，自己登记一下给右上角 + 分流用）。 */
    private static java.lang.ref.WeakReference<DeviceFragment> sCurrent;

    @Nullable
    public static DeviceFragment current() {
        return sCurrent == null ? null : sCurrent.get();
    }
    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private LinearLayout wearable;
    private LinearLayout other;
    private View wearableEmpty;
    private View otherEmpty;
    private View detected;
    private boolean wearableLoaded;
    private String wearableSignature = "";
    private boolean otherLoaded;
    private String otherSignature = "";
    private SwipeRefreshLayout wearableRefresh;
    private SwipeRefreshLayout otherRefresh;
    private static final int TCAR_ACTION_ENTER = 1;
    private static final int TCAR_ACTION_CONTROL_PANEL = 2;
    private static final int REQUEST_TCAR_CONTROL_PANEL = 0x7C01;
    private boolean tcarFlowActive;
    private int tcarFlowAction;
    private String tcarFlowDeviceId;
    private String tcarFlowSsid;
    private android.net.Network tcarFlowNetwork;
    private String tcarFlowCoreHost;
    private String tcarAttemptUsername;
    private String tcarAttemptPassword;
    private com.typheye.tcar.TCarWifiConnector tcarFlowConnector;
    private WGProBottomSheetDialog tcarFlowDialog;

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
                             @Nullable Bundle state) {
        View root = inflater.inflate(R.layout.fragment_device, parent, false);
        wearable = root.findViewById(R.id.container_wearable_devices);
        other = root.findViewById(R.id.container_other_devices);
        wearableEmpty = root.findViewById(R.id.card_wearable_empty);
        otherEmpty = root.findViewById(R.id.card_other_empty);
        ((TextView) wearableEmpty.findViewById(R.id.stream_empty_title)).setText("还没有穿戴设备");
        ((TextView) wearableEmpty.findViewById(R.id.stream_empty_description))
                .setText("连接小米手表或手环后，可在这里添加并集中管理。");
        // 「其他设备」：只展示设备库里显式标记为 type='other' 的设备
        ((TextView) otherEmpty.findViewById(R.id.stream_empty_title)).setText("暂无其他设备");
        ((TextView) otherEmpty.findViewById(R.id.stream_empty_description))
                .setText("标记为「其他设备」的设备会显示在这里。");
        detected = root.findViewById(R.id.card_detected_device);
        wearableRefresh = root.findViewById(R.id.device_page_wearable);
        otherRefresh = root.findViewById(R.id.device_page_other);
        wearableRefresh.setEnabled(true);
        otherRefresh.setEnabled(true);
        NestedScrollView wearableScroll = root.findViewById(R.id.device_wearable_scroll);
        NestedScrollView otherScroll = root.findViewById(R.id.device_other_scroll);
        wearableRefresh.setOnChildScrollUpCallback((layout, child) -> wearableScroll.getScrollY() > 0);
        otherRefresh.setOnChildScrollUpCallback((layout, child) -> otherScroll.getScrollY() > 0);
        wearableRefresh.setOnRefreshListener(() -> {
            wearableLoaded = true;
            refreshWearable();
        });
        otherRefresh.setOnRefreshListener(this::refresh);
        wearableRefresh.post(() -> wearableRefresh.setRefreshing(true));
        otherRefresh.post(() -> otherRefresh.setRefreshing(true));
        mainHandler.postDelayed(() -> {
            if (!isAdded()) return;
            wearableLoaded = true;
            refreshWearable();
        }, 400L);
        View dismissDetected = root.findViewById(R.id.button_dismiss_detected);
        detected.setOnClickListener(v ->
                startActivity(new Intent(requireContext(), AddDeviceActivity.class)));
        dismissDetected.setOnClickListener(v -> {
            UIParams params = MainActivity.current_params;
            if (params != null && params.connected_device_id != null) {
                requireContext().getSharedPreferences("device_preferences", Context.MODE_PRIVATE)
                        .edit().putString("dismissed_detected_device_id", params.connected_device_id).apply();
            }
            detected.setVisibility(View.GONE);
        });
        setupPages(root);
        return root;
    }

    /** 当前是否停在「其他设备」页（供右上角 + 分流）。 */
    public boolean isOtherPage() {
        View root = getView();
        if (root == null) {
            return false;
        }
        androidx.viewpager2.widget.ViewPager2 pager = root.findViewById(R.id.device_pager);
        return pager != null && pager.getCurrentItem() == 1;
    }

    private void setupPages(View root) {
        ViewPager2 pager = root.findViewById(R.id.device_pager);
        FrameLayout pool = root.findViewById(R.id.device_page_pool);
        List<View> pages = Arrays.asList(root.findViewById(R.id.device_page_wearable),
                root.findViewById(R.id.device_page_other));
        for (View page : pages) pool.removeView(page);
        pager.setAdapter(new LocalPageAdapter(pages));
        pager.setOffscreenPageLimit(1);
    }

    @Override public void onResume() {
        super.onResume();
        sCurrent = new java.lang.ref.WeakReference<>(this);
        // Typheye Car 的 connected 状态只存在于当前进程；冷启动先纠正遗留值
        com.typheye.tcar.TCarManager.resetStaleOnce(requireContext());
        refresh();
        // 历史遗留设备名修正：独立于 refresh()，每进程一次，改完自己补一次刷新
        repairLegacyVirtualNamesOnce();
        // 实时刷新：模拟设备的运行态由引擎进程决定，页面可见时每秒对齐一次，
        // 避免"从模拟设备画面返回后卡片还显示已停止/运行中"的旧值问题。
        mainHandler.removeCallbacks(statusTicker);
        mainHandler.postDelayed(statusTicker, STATUS_TICK_MS);
        // 运行态一变（引擎启动/停止/退出）立刻刷，不必等下一拍 ticker
        com.typheye.wgpro.core.emu.VelaEmulatorManager.get().addStateListener(engineStateListener);
        com.typheye.tcar.TCarManager.addListener(tcarStateListener);
    }

    /** 车机会话变化（连接/断开/移除）→ 立刻刷新卡片，不再等 ticker。 */
    private final Runnable tcarStateListener =
            () -> mainHandler.post(() -> {
                if (isAdded()) refresh();
            });

    /** 引擎运行态变化 → 立刻刷新卡片（回调可能在任意线程，切回主线程）。 */
    private final com.typheye.wgpro.core.emu.VelaEmulatorManager.StateListener engineStateListener =
            () -> mainHandler.post(() -> {
                if (isAdded()) {
                    refresh();
                }
            });

    /** 每秒对齐一次设备状态。 */
    private static final long STATUS_TICK_MS = 1000L;
    private final Runnable statusTicker = new Runnable() {
        @Override
        public void run() {
            if (!isAdded()) {
                return;
            }
            refresh();
            mainHandler.postDelayed(this, STATUS_TICK_MS);
        }
    };

    @Override public void onPause() {
        mainHandler.removeCallbacks(statusTicker);
        com.typheye.wgpro.core.emu.VelaEmulatorManager.get()
                .removeStateListener(engineStateListener);
        com.typheye.tcar.TCarManager.removeListener(tcarStateListener);
        if (sCurrent != null && sCurrent.get() == this) {
            sCurrent = null;
        }
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        dismissTCarFlowDialog();
        releaseTCarFlow();
        super.onDestroyView();
    }

    @Override
    public void onActivityResult(int requestCode, int resultCode, @Nullable Intent data) {
        if (requestCode == REQUEST_TCAR_CONTROL_PANEL) {
            dismissTCarFlowDialog();
            releaseTCarFlow();
            return;
        }
        super.onActivityResult(requestCode, resultCode, data);
    }

    public void updateUI(UIParams ignored) { refresh(); }

    private static final String PREFS_UI_STATE = "main_ui_state";
    private static final String KEY_DEVICE_COUNT = "last_device_count";
    /** 最近一次统计到的设备数量：切页那一瞬卡片还没挂上时先用它，避免标题停在「共 0 台」。 */
    private static int sLastDeviceCount = -1;

    /** 当前已挂到页面上的设备数量（穿戴设备 + 其他设备）；容器还没建立时退回上次缓存。 */
    public int deviceCount() {
        int mounted = 0;
        if (wearable != null) mounted += wearable.getChildCount();
        if (other != null) mounted += other.getChildCount();
        if (wearable == null && other == null && sLastDeviceCount >= 0) return sLastDeviceCount;
        return mounted;
    }

    /** 上次统计到的设备数量（进程内缓存优先，其次上次运行落盘的值）。 */
    public static int lastKnownDeviceCount(Context context) {
        if (sLastDeviceCount >= 0) return sLastDeviceCount;
        try {
            return context.getSharedPreferences(PREFS_UI_STATE, Context.MODE_PRIVATE)
                    .getInt(KEY_DEVICE_COUNT, 0);
        } catch (Exception error) {
            return 0;
        }
    }

    /** 记录本次统计（进程内 + 落盘），供下次切页/冷启动立即显示。 */
    private void cacheDeviceCount(int count) {
        sLastDeviceCount = count;
        try {
            requireContext().getSharedPreferences(PREFS_UI_STATE, Context.MODE_PRIVATE)
                    .edit().putInt(KEY_DEVICE_COUNT, count).apply();
        } catch (Exception ignored) {
        }
    }

    /** 设备列表刷新完通知宿主更新应用栏标题。 */
    private void notifyDeviceCountChanged() {
        if (getActivity() instanceof com.typheye.wgpro.ui.main.MainActivity) {
            ((com.typheye.wgpro.ui.main.MainActivity) getActivity()).refreshDeviceTitle();
        }
    }

    private void refreshWearable() {
        try {
            refresh();
        } catch (Throwable ignored) {
            // XMS SDK 或数据库异常不能让下拉刷新的指示器一直挂起。
        }
        mainHandler.postDelayed(() -> {
            if (!isAdded()) return;
            if (wearableRefresh != null) wearableRefresh.setRefreshing(false);
        }, 250L);
    }

    private void refresh() {
        if (!isAdded() || wearable == null || other == null) return;
        // 穿戴设备组 = 小米真机 + 其余已配对真机（非 Xiaomi 的继续并入）+ 模拟设备
        StringBuilder wearableKey = new StringBuilder();
        LinearLayout newWearable = new LinearLayout(requireContext());
        newWearable.setOrientation(LinearLayout.VERTICAL);
        collectDevices("xiaomi", wearableKey, newWearable);
        // 排除上面已加的小米设备，以及下面单独成组的模拟设备与「其他设备」
        collectDevicesExceptAny(wearableKey, newWearable,
                "xiaomi", com.typheye.wgpro.data.DeviceDatabase.TYPE_VIRTUAL,
                com.typheye.wgpro.data.DeviceDatabase.TYPE_OTHER);
        collectVirtual(wearableKey, newWearable);
        String nextWearable = wearableKey.toString();
        if (!nextWearable.equals(wearableSignature)) {
            wearable.removeAllViews();
            while (newWearable.getChildCount() > 0) {
                View child = newWearable.getChildAt(0);
                newWearable.removeView(child);
                wearable.addView(child);
            }
            wearableSignature = nextWearable;
        }
        // 判断"有没有卡片"必须看**已经挂到页面上**的容器：上面交换时已把暂存容器搬空，
        // 用 newWearable.getChildCount() 会恒为 0，导致有设备时空态与列表同时显示。
        wearableEmpty.setVisibility(wearableLoaded && wearable.getChildCount() == 0
                ? View.VISIBLE : View.GONE);
        // 「其他设备」页 = 设备库里的 type='other'（模拟设备已归入穿戴设备页）
        StringBuilder otherKey = new StringBuilder();
        LinearLayout newOther = new LinearLayout(requireContext());
        newOther.setOrientation(LinearLayout.VERTICAL);
        collectOther(otherKey, newOther);
        String nextOther = otherKey.toString();
        if (!nextOther.equals(otherSignature)) {
            other.removeAllViews();
            while (newOther.getChildCount() > 0) {
                View child = newOther.getChildAt(0);
                newOther.removeView(child);
                other.addView(child);
            }
            otherSignature = nextOther;
        }
        otherEmpty.setVisibility(otherLoaded && other.getChildCount() == 0
                ? View.VISIBLE : View.GONE);
        // 修掉其他设备页下拉刷新一直转圈（原来只停了穿戴页的）
        if (otherRefresh != null) otherRefresh.setRefreshing(false);
        // 记录数量并同步应用栏标题
        cacheDeviceCount((wearable == null ? 0 : wearable.getChildCount())
                + (other == null ? 0 : other.getChildCount()));
        notifyDeviceCountChanged();
    }

    /** 模拟设备：type='virtual'，卡片归入穿戴设备页。 */
    private void collectVirtual(StringBuilder key, LinearLayout target) {
        try (DeviceDatabase db = new DeviceDatabase(requireContext());
             Cursor cursor = db.all(com.typheye.wgpro.data.DeviceDatabase.TYPE_VIRTUAL)) {
            appendDeviceCards(cursor, key, target);
        }
    }

    /** 其他设备：只取 type='other'。 */
    private void collectOther(StringBuilder key, LinearLayout target) {
        try (DeviceDatabase db = new DeviceDatabase(requireContext());
             Cursor cursor = db.all(com.typheye.wgpro.data.DeviceDatabase.TYPE_OTHER)) {
            appendDeviceCards(cursor, key, target);
            otherLoaded = true;
        }
    }

    /** 云端机型「设备名称」缓存（id → name），供卡片即时兜底显示。 */
    private static java.util.Map<String, String> sCloudNames;
    /** 历史遗留补名：**每个进程只做一次**（必须在 refresh() 之外触发，避免嵌套 refresh 卡死）。 */
    private static boolean sLegacyNamesChecked;

    /**
     * 修历史数据：早期版本把 {@code model} 列写成了机型标识（如 vela-test），
     * 这里用云端「设备名称」+ 4 位随机改写掉。整个过程在后台线程完成，改完**只补一次刷新**。
     */
    private void repairLegacyVirtualNamesOnce() {
        if (sLegacyNamesChecked) {
            return;
        }
        sLegacyNamesChecked = true;
        final java.util.List<String[]> bad = new java.util.ArrayList<>();
        try (DeviceDatabase db = new DeviceDatabase(requireContext());
             Cursor cursor = db.all(com.typheye.wgpro.data.DeviceDatabase.TYPE_VIRTUAL)) {
            while (cursor.moveToNext()) {
                String id = cursor.getString(cursor.getColumnIndexOrThrow("id"));
                String model = cursor.getString(cursor.getColumnIndexOrThrow("model"));
                String avd = com.typheye.wgpro.core.emu.VelaProvision.modelIdOf(id);
                if (avd.isEmpty()) {
                    continue;
                }
                if (model == null || model.trim().isEmpty() || model.trim().equals(avd)) {
                    bad.add(new String[]{id, avd});
                }
            }
        } catch (Exception error) {
            return;
        }
        if (bad.isEmpty()) {
            return;
        }
        final android.content.Context app = requireContext().getApplicationContext();
        new Thread(() -> {
            java.util.Map<String, String> names = new java.util.HashMap<>();
            try (okhttp3.Response response = new okhttp3.OkHttpClient().newCall(
                    new okhttp3.Request.Builder()
                            .url("https://service.typheye.cn/api.php?type=vela_devices")
                            .build()).execute()) {
                if (response.body() != null) {
                    com.google.gson.JsonObject root = com.google.gson.JsonParser
                            .parseString(response.body().string()).getAsJsonObject();
                    for (com.google.gson.JsonElement element : root.getAsJsonArray("devices")) {
                        com.google.gson.JsonObject item = element.getAsJsonObject();
                        names.put(item.get("id").getAsString(), item.get("name").getAsString());
                    }
                }
            } catch (Exception error) {
                android.util.Log.w("DeviceFragment", "拉取机型名称失败", error);
            }
            sCloudNames = names;
            if (names.isEmpty()) {
                return;
            }
            boolean changed = false;
            try (DeviceDatabase db = new DeviceDatabase(app)) {
                for (String[] row : bad) {
                    String cloud = names.get(row[1]);
                    if (cloud == null || cloud.trim().isEmpty()) {
                        continue;
                    }
                    db.updateModel(row[0], cloud.trim() + " "
                            + com.typheye.wgpro.core.emu.VelaProvision.randomSuffix());
                    changed = true;
                }
            } catch (Exception ignored) {
            }
            if (changed) {
                mainHandler.post(() -> {
                    if (isAdded()) {
                        refresh();
                    }
                });
            }
        }, "vela-names").start();
    }

    /** 把某一类已配对设备追加到目标组（卡片顺序按 last_seen 倒序）。 */
    private void collectDevices(String type, StringBuilder key, LinearLayout target) {
        try (DeviceDatabase db = new DeviceDatabase(requireContext()); Cursor cursor = db.all(type)) {
            appendDeviceCards(cursor, key, target);
        }
    }

    /** 把「不属于给定任一类型」的已配对设备追加到目标组（卡片顺序按 last_seen 倒序）。 */
    private void collectDevicesExceptAny(StringBuilder key, LinearLayout target, String... types) {
        try (DeviceDatabase db = new DeviceDatabase(requireContext());
             Cursor cursor = db.allExceptAny(types)) {
            appendDeviceCards(cursor, key, target);
        }
    }

    private void appendDeviceCards(Cursor cursor, StringBuilder key, LinearLayout target) {
        int classIndex = cursor.getColumnIndex("class");
        while (cursor.moveToNext()) {
            key.append(cursor.getString(cursor.getColumnIndexOrThrow("id"))).append('|')
                    .append(cursor.getString(cursor.getColumnIndexOrThrow("note"))).append('|')
                    .append(classIndex < 0 ? "" : cursor.getString(classIndex)).append('|')
                    .append(cursor.getInt(cursor.getColumnIndexOrThrow("connected"))).append(';');
            addCard(cursor, target);
        }
    }

    private void addCard(Cursor cursor, LinearLayout parent) {
        String id = cursor.getString(cursor.getColumnIndexOrThrow("id"));
        String model = cursor.getString(cursor.getColumnIndexOrThrow("model"));
        String type = cursor.getString(cursor.getColumnIndexOrThrow("type"));
        int classIndex = cursor.getColumnIndex("class");
        String cls = classIndex < 0 ? null : cursor.getString(classIndex);
        String note = cursor.getString(cursor.getColumnIndexOrThrow("note"));
        boolean connected = cursor.getInt(cursor.getColumnIndexOrThrow("connected")) != 0;
        boolean tcar = com.typheye.wgpro.data.DeviceDatabase.TYPE_OTHER.equals(type)
                && com.typheye.wgpro.data.DeviceDatabase.CLASS_TCAR.equals(cls);
        View card = getLayoutInflater().inflate(R.layout.item_device, parent, false);
        // 模拟设备的**机型标识只从设备 id 解析**（model 列存的是设备显示名，不一定是机型）
        final String avd = com.typheye.wgpro.core.emu.VelaProvision.modelIdOf(id);
        String displayName = note == null ? "" : note.trim();
        if (displayName.isEmpty()) {
            displayName = model == null ? "" : model.trim();
        }
        // 万一是历史遗留（model 列被写成了机型标识）→ 用云端「设备名称」兜底，绝不显示标识
        if (com.typheye.wgpro.data.DeviceDatabase.TYPE_VIRTUAL.equals(type)
                && displayName.equals(avd) && sCloudNames != null) {
            String cloud = sCloudNames.get(avd);
            if (cloud != null && !cloud.trim().isEmpty()) {
                displayName = cloud.trim();
            }
        }
        ((TextView) card.findViewById(R.id.text_device_initial))
                .setText(firstCharacter(displayName));
        ((TextView) card.findViewById(R.id.text_device_model))
                .setText(displayName);
        String version = cursor.getString(cursor.getColumnIndexOrThrow("version"));
        String versionLabel;
        if (tcar) {
            versionLabel = "Typheye Car";
        } else if (com.typheye.wgpro.data.DeviceDatabase.TYPE_VIRTUAL.equals(type)) {
            versionLabel = "模拟设备";   // 模拟设备不显示系统版本
        } else if ("xiaomi".equals(type)) {
            versionLabel = "小米运动健康";
        } else {
            versionLabel = version == null ? "" : version;
        }
        TextView versionView = card.findViewById(R.id.text_device_version);
        if (versionView != null) {
            // 视图已隐藏（第二行不再展示），但字段仍然写下去，保持数据链路完整
            versionView.setText(versionLabel);
        }
        boolean virtual = com.typheye.wgpro.data.DeviceDatabase.TYPE_VIRTUAL.equals(type);
        if (virtual) {
            connected = com.typheye.wgpro.core.emu.VelaEmulatorManager.get().isRunning(id);
        } else if (tcar) {
            // 车机 WiFi 连接随车况页存活，以进程内会话为准，不读旧数据库值。
            connected = com.typheye.tcar.TCarManager.isConnected(id);
        }
        TextView status = card.findViewById(R.id.text_device_status);
        status.setText(virtual ? (connected ? "运行中" : "已停止") : (connected ? "已连接" : "已断开"));
        status.setBackgroundResource(connected ? R.drawable.bg_device_status_connected
                : R.drawable.bg_device_status_disconnected);
        String stateColumn = connected ? "connected_at" : "disconnected_at";
        int stateIndex = cursor.getColumnIndex(stateColumn);
        long stateTime = stateIndex < 0 ? 0L : cursor.getLong(stateIndex);
        if (stateTime <= 0L) {
            // 状态列还没写过（例如模拟设备首次运行）→ 回退最后活跃时间，别显示"未知时间"
            stateTime = cursor.getLong(cursor.getColumnIndexOrThrow("last_seen"));
        }
        TextView sinceView = card.findViewById(R.id.text_device_since);
        if (sinceView != null) {
            sinceView.setVisibility(View.VISIBLE);
            sinceView.setText((connected ? "连接于 " : "断开于 ") + relativeTime(stateTime));
        }
        final String sheetName = displayName;
        card.setOnClickListener(v -> {
            if (tcar) {
                showTCarDeviceDetail(id);
            } else if (com.typheye.wgpro.data.DeviceDatabase.TYPE_VIRTUAL.equals(type)) {
                // 与真机一致：先弹「设备详情」，再进模拟页面（机型标识用解析出来的 avd）
                showVirtualDeviceDetail(id, avd, sheetName, note);
            } else {
                showDeviceDetail(id);
            }
        });
        // 不再放竖点：长按卡片弹设备管理菜单。
        card.setOnLongClickListener(v -> {
            showMenu(id, note, com.typheye.wgpro.data.DeviceDatabase.TYPE_OTHER.equals(type)
                    ? otherRefresh : wearableRefresh, tcar);
            return true;
        });
        parent.addView(card);
    }

    private static String firstCharacter(String value) {
        String trimmed = value == null ? "" : value.trim();
        if (trimmed.isEmpty()) return "?";
        return trimmed.substring(0, 1).toUpperCase();
    }

    private static String relativeTime(long timestamp) {
        if (timestamp <= 0L) return "未知时间";
        long seconds = Math.max(0L, (System.currentTimeMillis() - timestamp) / 1000L);
        if (seconds < 60) return "刚刚";
        if (seconds < 3600) return seconds / 60 + " 分钟前";
        if (seconds < 86400) return seconds / 3600 + " 小时前";
        if (seconds < 2592000L) return seconds / 86400 + " 天前";
        return new java.text.SimpleDateFormat("yyyy-MM-dd", java.util.Locale.getDefault())
                .format(new java.util.Date(timestamp));
    }

    /** 模拟设备的「设备详情」：复用同款 sheet，行文案换成模拟语义。 */
    private void showVirtualDeviceDetail(String id, String avd, String displayName, String note) {
        boolean running = com.typheye.wgpro.core.emu.VelaEmulatorManager.get().isRunning(id);
        View content = getLayoutInflater().inflate(R.layout.sheet_device_detail, null, false);
        // 标题显示**设备名**（note > model 列里的显示名），机型标识只用于运行态判断
        String name = note == null || note.trim().isEmpty() ? displayName : note.trim();
        ((TextView) content.findViewById(R.id.sheet_device_initial)).setText(firstCharacter(name));
        ((TextView) content.findViewById(R.id.sheet_device_name)).setText(name);
        ((TextView) content.findViewById(R.id.sheet_device_status_version))
                .setText((running ? "运行中" : "已停止") + " | 模拟设备");
        content.findViewById(R.id.sheet_device_actions).setVisibility(View.VISIBLE);
        content.findViewById(R.id.sheet_device_more_group).setVisibility(View.VISIBLE);
        ((TextView) content.findViewById(R.id.sheet_device_action_primary_label))
                .setText("进入模拟页面");
        ((TextView) content.findViewById(R.id.sheet_device_action_more_label))
                .setText("显示更多操作");
        View stopRow = content.findViewById(R.id.sheet_device_logs);
        ((TextView) content.findViewById(R.id.sheet_device_action_secondary_label))
                .setText("停止当前实例");
        // 「停止当前实例」仅在运行时展示，且位于「显示更多操作」上一项；
        // 它上方那条分割线必须一起隐藏，否则会留下一条孤线。
        stopRow.setVisibility(running ? View.VISIBLE : View.GONE);
        View stopDivider = content.findViewById(R.id.sheet_device_divider_logs);
        if (stopDivider != null) {
            stopDivider.setVisibility(running ? View.VISIBLE : View.GONE);
        }
        WGProBottomSheetDialog dialog = new WGProAlertDialogBuilder(requireContext())
                .setTitle("设备详情").setView(content).setNegativeButton("关闭", null).create();
        content.findViewById(R.id.sheet_device_transfer).setOnClickListener(v -> {
            dialog.dismiss();
            android.content.Intent intent = new android.content.Intent(requireContext(),
                    com.typheye.wgpro.ui.function.device.VirtualDeviceActivity.class);
            intent.putExtra(com.typheye.wgpro.ui.function.device.VirtualDeviceFragment.ARG_AVD,
                    avd);
            // 实例键 = 设备 id（同机型多台各自独立）
            intent.putExtra(com.typheye.wgpro.ui.function.device.VirtualDeviceFragment.ARG_DEVICE_ID,
                    id);
            startActivity(intent);
        });
        // 停止是**不可撤销**的重动作（引擎连数据一起停），必须先确认再执行
        stopRow.setOnClickListener(v -> {
            dialog.dismiss();
            new com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder(requireContext())
                    .setTitle("停止当前实例")
                    .setMessage("将停止「" + name + "」的模拟器。已安装的应用和数据都会保留，"
                            + "下次进入模拟页面会重新启动。")
                    .setNegativeButton("取消", null)
                    .setPositiveButton("停止", (d, which) -> {
                        com.typheye.wgpro.core.emu.VelaEmulatorManager.get()
                                .stopByKey(requireContext(), id);
                        com.typheye.wgpro.ui.widget.WGProHint.show(requireContext(),
                                "已停止当前实例");
                        refresh();
                    })
                    .show();
        });
        content.findViewById(R.id.sheet_device_more).setOnClickListener(v -> {
            dialog.dismissForReplacement();
            showMenu(id, note, wearableRefresh, false);
        });
        dialog.setOnDismissListener(d -> {
            if (isAdded()) {
                refresh();
            }
        });
        dialog.show();
    }

    /** Typheye Car 的「设备详情」：进入前自动验证凭据，另提供控制面板入口。 */
    private void showTCarDeviceDetail(String id) {
        try (DeviceDatabase db = new DeviceDatabase(requireContext()); Cursor cursor = db.get(id)) {
            if (!cursor.moveToFirst()) return;
            String model = cursor.getString(cursor.getColumnIndexOrThrow("model"));
            String note = cursor.getString(cursor.getColumnIndexOrThrow("note"));
            String name = note == null || note.trim().isEmpty()
                    ? (model == null ? "Typheye Car" : model.trim()) : note.trim();
            String ssid = com.typheye.tcar.TCarWifi.ssidOfDeviceId(id);
            if (ssid == null || ssid.trim().isEmpty()) {
                ssid = name;
            }
            final String carSsid = ssid;
            boolean connected = com.typheye.tcar.TCarManager.isConnected(id);
            View content = getLayoutInflater().inflate(R.layout.sheet_device_detail, null, false);
            ((TextView) content.findViewById(R.id.sheet_device_initial)).setText(firstCharacter(name));
            ((TextView) content.findViewById(R.id.sheet_device_name)).setText(name);
            ((TextView) content.findViewById(R.id.sheet_device_status_version))
                    .setText((connected ? "已连接" : "已断开") + " | Typheye Car");
            content.findViewById(R.id.sheet_device_actions).setVisibility(View.VISIBLE);
            content.findViewById(R.id.sheet_device_more_group).setVisibility(View.VISIBLE);
            content.findViewById(R.id.sheet_device_logs).setVisibility(View.GONE);
            content.findViewById(R.id.sheet_device_divider_logs).setVisibility(View.GONE);
            ((TextView) content.findViewById(R.id.sheet_device_action_primary_label))
                    .setText("进入车况页面");
            ((TextView) content.findViewById(R.id.sheet_device_action_more_label))
                    .setText("显示更多操作");
            View controlPanelRow = content.findViewById(R.id.sheet_device_control_panel);
            View controlPanelDivider =
                    content.findViewById(R.id.sheet_device_divider_control_panel);
            controlPanelRow.setVisibility(View.VISIBLE);
            controlPanelDivider.setVisibility(View.VISIBLE);
            ((TextView) content.findViewById(R.id.sheet_device_action_control_panel_label))
                    .setText("访问控制面板");
            WGProBottomSheetDialog dialog = new WGProAlertDialogBuilder(requireContext())
                    .setTitle("设备详情").setView(content).setNegativeButton("关闭", null).create();
            content.findViewById(R.id.sheet_device_transfer).setOnClickListener(v -> {
                dialog.dismissForReplacement();
                startTCarFlow(id, carSsid, TCAR_ACTION_ENTER);
            });
            controlPanelRow.setOnClickListener(v -> {
                dialog.dismissForReplacement();
                confirmTCarControlPanel(id, carSsid);
            });
            content.findViewById(R.id.sheet_device_more).setOnClickListener(v -> {
                dialog.dismissForReplacement();
                showMenu(id, note, otherRefresh, true);
            });
            dialog.setOnDismissListener(d -> {
                if (isAdded()) refresh();
            });
            dialog.show();
        }
    }

    /**
     * 车机入口统一流程：
     * 连接 WLAN → 发现 Core host → 验证已保存凭据；失效时弹出“登录凭据”，
     * 修改成功后才把现有网络会话交给 TCarActivity。
     */
    private void startTCarFlow(@NonNull String deviceId, @NonNull String ssid, int action) {
        if (tcarFlowActive) {
            com.typheye.wgpro.ui.widget.WGProHint.show(requireContext(), "正在处理车机连接");
            return;
        }
        tcarFlowActive = true;
        tcarFlowAction = action;
        tcarFlowDeviceId = deviceId;
        tcarFlowSsid = ssid;
        com.typheye.tcar.TCarPrefs prefs = new com.typheye.tcar.TCarPrefs(requireContext());
        tcarAttemptUsername = prefs.getUsername();
        tcarAttemptPassword = prefs.getPassword();
        showTCarFlowProgress("正在连接 WLAN…");
        tcarFlowConnector = new com.typheye.tcar.TCarWifiConnector(requireContext());
        tcarFlowConnector.connect(ssid, new com.typheye.tcar.TCarWifiConnector.Listener() {
            @Override
            public void onConnected(android.net.Network network) {
                if (!isAdded() || !tcarFlowActive) return;
                tcarFlowNetwork = network;
                if (tcarFlowAction == TCAR_ACTION_CONTROL_PANEL) {
                    launchTCarControlPanel();
                } else {
                    discoverTCarCoreHost();
                }
            }

            @Override
            public void onFailed(String message) {
                failTCarFlow("连接 WLAN 失败", message);
            }
        }, tcarFlowAction != TCAR_ACTION_CONTROL_PANEL);
    }

    private void confirmTCarControlPanel(@NonNull String deviceId, @NonNull String ssid) {
        new WGProAlertDialogBuilder(requireContext())
                .setTitle("连接车机 WiFi")
                .setMessage("访问 Typheye Car 控制面板前，需要先连接「" + ssid + "」。")
                .setNegativeButton("取消", null)
                .setPositiveButton("连接", (dialog, which) -> {
                    if (dialog instanceof WGProBottomSheetDialog) {
                        ((WGProBottomSheetDialog) dialog).dismissForReplacement();
                    }
                    startTCarFlow(deviceId, ssid, TCAR_ACTION_CONTROL_PANEL);
                })
                .show();
    }

    private void launchTCarControlPanel() {
        if (!isAdded() || !tcarFlowActive || tcarFlowConnector == null) return;
        dismissTCarFlowDialogForReplacement();
        Intent intent = new Intent(requireContext(), WebActivity.class);
        intent.putExtra("URL", "http://192.168.66.1");
        try {
            startActivityForResult(intent, REQUEST_TCAR_CONTROL_PANEL);
        } catch (RuntimeException error) {
            failTCarFlow("无法打开控制面板", tcarErrorText(error));
        }
    }

    private void discoverTCarCoreHost() {
        final android.net.Network network = tcarFlowNetwork;
        if (network == null) {
            failTCarFlow("连接车机失败", "车机网络不可用");
            return;
        }
        new Thread(() -> {
            String host = null;
            String failure = null;
            try {
                host = new com.typheye.tcar.TCarClient(network).discoverCoreHost();
            } catch (Throwable error) {
                failure = tcarErrorText(error);
            }
            final String resultHost = host;
            final String resultFailure = failure;
            mainHandler.post(() -> {
                if (!isAdded() || !tcarFlowActive) return;
                if (resultFailure != null) {
                    failTCarFlow("连接车机服务失败", resultFailure);
                    return;
                }
                tcarFlowCoreHost = resultHost;
                validateTCarCredentials(tcarAttemptUsername, tcarAttemptPassword);
            });
        }, "tcar-core-discovery").start();
    }

    private void showTCarCredentials(@Nullable String previousError) {
        if (!isAdded() || !tcarFlowActive || tcarFlowNetwork == null
                || tcarFlowCoreHost == null) return;
        View content = getLayoutInflater().inflate(R.layout.dialog_tcar_login, null, false);
        TextInputLayout usernameLayout = content.findViewById(R.id.tcar_login_username_layout);
        TextInputLayout passwordLayout = content.findViewById(R.id.tcar_login_password_layout);
        TextInputEditText usernameView = content.findViewById(R.id.tcar_login_username);
        TextInputEditText passwordView = content.findViewById(R.id.tcar_login_password);
        TextView statusView = content.findViewById(R.id.tcar_login_status);
        usernameView.setText(tcarAttemptUsername == null ? "" : tcarAttemptUsername);
        passwordView.setText(tcarAttemptPassword == null ? "" : tcarAttemptPassword);
        usernameView.setSelection(usernameView.length());
        passwordView.setSelection(passwordView.length());
        if (previousError != null && !previousError.trim().isEmpty()) {
            statusView.setVisibility(View.VISIBLE);
            statusView.setText(previousError);
        }

        final boolean[] validating = {false};
        WGProBottomSheetDialog dialog = new WGProAlertDialogBuilder(requireContext())
                .setTitle("登录凭据")
                .setView(content)
                .setNegativeButton("取消", null)
                .setPositiveButton("验证", null)
                .create();
        dialog.setOnShowListener(ignored -> {
            com.google.android.material.button.MaterialButton positive =
                    dialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(v -> {
                String username = textValue(usernameView).trim();
                String password = textValue(passwordView);
                usernameLayout.setError(null);
                passwordLayout.setError(null);
                if (username.isEmpty() || password.isEmpty()) {
                    if (username.isEmpty()) usernameLayout.setError("请输入账号");
                    if (password.isEmpty()) passwordLayout.setError("请输入密码");
                    return;
                }
                validating[0] = true;
                tcarAttemptUsername = username;
                tcarAttemptPassword = password;
                dialog.dismissForReplacement();
                showTCarFlowProgress("正在连接…");
                validateTCarCredentials(username, password);
            });
        });
        dialog.setOnDismissListener(d -> {
            if (!validating[0] && tcarFlowActive) cancelTCarFlow();
        });
        replaceTCarFlowDialog();
        dialog.show();
    }

    private void validateTCarCredentials(@NonNull String username, @NonNull String password) {
        final String coreHost = tcarFlowCoreHost;
        final android.net.Network network = tcarFlowNetwork;
        if (coreHost == null || network == null) {
            failTCarFlow("登录验证失败", "车机网络不可用");
            return;
        }
        new Thread(() -> {
            String failure = null;
            boolean authenticationFailure = false;
            try {
                new com.typheye.tcar.TCarClient(network).login(coreHost, username, password);
            } catch (Throwable error) {
                failure = tcarErrorText(error);
                authenticationFailure = isTCarAuthenticationFailure(error);
            }
            final String result = failure;
            final boolean authFailure = authenticationFailure;
            mainHandler.post(() -> {
                if (!isAdded() || !tcarFlowActive) return;
                if (result != null) {
                    if (authFailure) {
                        showTCarCredentials(result);
                    } else {
                        failTCarFlow("登录验证失败", result);
                    }
                    return;
                }
                com.typheye.tcar.TCarPrefs prefs =
                        new com.typheye.tcar.TCarPrefs(requireContext());
                prefs.setUsername(username);
                prefs.setPassword(password);
                prefs.setLastSsid(tcarFlowSsid);
                launchPreparedTCar();
            });
        }, "tcar-credential-check").start();
    }

    private void launchPreparedTCar() {
        if (!isAdded() || !tcarFlowActive || tcarFlowNetwork == null || tcarFlowCoreHost == null
                || tcarFlowConnector == null) return;
        final String deviceId = tcarFlowDeviceId;
        final String ssid = tcarFlowSsid;
        final android.net.Network network = tcarFlowNetwork;
        final String coreHost = tcarFlowCoreHost;
        final com.typheye.tcar.TCarWifiConnector connector = tcarFlowConnector;
        dismissTCarFlowDialogForReplacement();
        com.typheye.tcar.TCarManager.attach(
                requireContext().getApplicationContext(),
                deviceId,
                network,
                coreHost,
                connector);
        tcarFlowConnector = null;
        android.content.Intent intent = new Intent(requireContext(),
                com.typheye.tcar.TCarActivity.class);
        intent.putExtra(com.typheye.tcar.TCarActivity.EXTRA_SSID, ssid);
        releaseTCarFlowStateOnly();
        try {
            startActivity(intent);
        } catch (RuntimeException error) {
            com.typheye.tcar.TCarManager.detach(requireContext().getApplicationContext());
            com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(),
                    "无法进入车况页面", tcarErrorText(error));
        }
    }

    private void showTCarFlowProgress(@NonNull String message) {
        if (!isAdded()) return;
        View progress = getLayoutInflater().inflate(R.layout.progress_dialog, null, false);
        ((TextView) progress.findViewById(android.R.id.message)).setText(message);
        tcarFlowDialog = new WGProAlertDialogBuilder(requireContext())
                .setTitle("连接车机")
                .setView(progress)
                .setCancelable(false)
                .setNegativeButton("取消", (dialog, which) -> cancelTCarFlow())
                .create();
        tcarFlowDialog.show();
    }

    private void replaceTCarFlowDialog() {
        WGProBottomSheetDialog previous = tcarFlowDialog;
        tcarFlowDialog = null;
        if (previous != null) previous.dismissForReplacement();
    }

    private void dismissTCarFlowDialog() {
        if (tcarFlowDialog != null) {
            tcarFlowDialog.dismiss();
            tcarFlowDialog = null;
        }
    }

    private void dismissTCarFlowDialogForReplacement() {
        WGProBottomSheetDialog dialog = tcarFlowDialog;
        tcarFlowDialog = null;
        if (dialog != null) dialog.dismissForReplacement();
    }

    private void failTCarFlow(@NonNull String title, @NonNull String message) {
        if (!isAdded()) {
            releaseTCarFlow();
            return;
        }
        dismissTCarFlowDialog();
        releaseTCarFlow();
        com.typheye.wgpro.ui.widget.WGProHint.showError(requireContext(), title, message);
    }

    private void cancelTCarFlow() {
        dismissTCarFlowDialog();
        releaseTCarFlow();
    }

    private void releaseTCarFlow() {
        releaseTCarFlowStateOnly();
        if (tcarFlowConnector != null) {
            tcarFlowConnector.release();
            tcarFlowConnector = null;
        }
    }

    private void releaseTCarFlowStateOnly() {
        tcarFlowActive = false;
        tcarFlowDeviceId = null;
        tcarFlowSsid = null;
        tcarFlowNetwork = null;
        tcarFlowCoreHost = null;
        tcarAttemptUsername = null;
        tcarAttemptPassword = null;
    }

    private static String textValue(@NonNull TextView view) {
        CharSequence value = view.getText();
        return value == null ? "" : value.toString();
    }

    private static boolean isTCarAuthenticationFailure(@NonNull Throwable error) {
        String raw = error.getMessage();
        if (raw == null) return false;
        String lower = raw.toLowerCase(java.util.Locale.ROOT);
        return lower.contains("invalid username") || lower.contains("password")
                || lower.contains("401") || lower.contains("unauthorized");
    }

    private static String tcarErrorText(@NonNull Throwable error) {
        String raw = error.getMessage();
        if (raw == null || raw.trim().isEmpty()) return "连接失败";
        String lower = raw.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("invalid username") || lower.contains("password")
                || lower.contains("401") || lower.contains("unauthorized")) {
            return "车机账号或密码错误";
        }
        if (lower.contains("core host is offline")) return "未发现在线车机服务";
        if (lower.contains("timed out") || lower.contains("timeout")) return "连接车机超时";
        if (lower.contains("failed to connect") || lower.contains("connection refused")
                || lower.contains("connect failed")) {
            return "无法连接车机服务";
        }
        return raw;
    }

    private void showDeviceDetail(String id) {
        try (DeviceDatabase db = new DeviceDatabase(requireContext()); Cursor cursor = db.get(id)) {
            if (!cursor.moveToFirst()) return;
            String model = cursor.getString(cursor.getColumnIndexOrThrow("model"));
            String type = cursor.getString(cursor.getColumnIndexOrThrow("type"));
            String version = cursor.getString(cursor.getColumnIndexOrThrow("version"));
            String note = cursor.getString(cursor.getColumnIndexOrThrow("note"));
            boolean connected = cursor.getInt(cursor.getColumnIndexOrThrow("connected")) != 0;
            View content = getLayoutInflater().inflate(R.layout.sheet_device_detail, null, false);
            ((TextView) content.findViewById(R.id.sheet_device_initial))
                    .setText(firstCharacter(note == null || note.trim().isEmpty() ? model : note));
            ((TextView) content.findViewById(R.id.sheet_device_name))
                    .setText(note == null || note.trim().isEmpty() ? model : note.trim());
            String systemVersion = "xiaomi".equals(type)
                    ? "小米运动健康"
                    : (version == null || version.trim().isEmpty() ? "系统版本未知" : version.trim());
            ((TextView) content.findViewById(R.id.sheet_device_status_version))
                    .setText((connected ? "已连接" : "已断开") + " | " + systemVersion);
            View actions = content.findViewById(R.id.sheet_device_actions);
            actions.setVisibility("xiaomi".equals(type) ? View.VISIBLE : View.GONE);
            // 「穿戴设备」详情页末尾增加「显示更多操作」，直接打开设备管理菜单。
            View moreGroup = content.findViewById(R.id.sheet_device_more_group);
            moreGroup.setVisibility("xiaomi".equals(type) ? View.VISIBLE : View.GONE);
            WGProBottomSheetDialog dialog = new WGProAlertDialogBuilder(requireContext())
                    .setTitle("设备详情").setView(content).setNegativeButton("关闭", null).create();
            content.findViewById(R.id.sheet_device_more).setOnClickListener(v -> {
                dialog.dismissForReplacement();
                showMenu(id, note, com.typheye.wgpro.data.DeviceDatabase.TYPE_OTHER.equals(type)
                        ? otherRefresh : wearableRefresh, false);
            });
            content.findViewById(R.id.sheet_device_transfer).setOnClickListener(v -> {
                dialog.dismiss();
                Intent intent = new Intent(requireContext(), WebActivity.class);
                intent.putExtra("URL", "https://wgpro.typheye.cn/push");
                startActivity(intent);
            });
            content.findViewById(R.id.sheet_device_logs).setOnClickListener(v -> {
                dialog.dismissForReplacement();
                String deviceLog = String.join("\n",
                        com.typheye.wgpro.core.state.AppState.get().deviceLog());
                new WGProAlertDialogBuilder(requireContext())
                        .setTitle("设备通信日志")
                        .setMessage(deviceLog.trim().isEmpty() ? "暂无设备通信日志" : deviceLog)
                        .setNegativeButton("关闭", null)
                        .show();
            });
            dialog.show();
        }
    }

    private void showMenu(String id, String currentNote, SwipeRefreshLayout refreshLayout,
                          boolean tcar) {
        final String ssid = tcar ? com.typheye.tcar.TCarWifi.ssidOfDeviceId(id) : null;
        final CharSequence[] items = tcar
                ? new CharSequence[]{"修改备注", "移除设备"}
                : new CharSequence[]{"修改备注", "移除设备"};
        new WGProAlertDialogBuilder(requireContext())
                .setTitle("设备管理")
                .setItems(items, (menuDialog, selected) -> {
                    if (selected == 0) {
                        showNoteDialog(id, currentNote);
                        return;
                    }
                    final boolean removeTCar = tcar;
                    new WGProAlertDialogBuilder(requireContext())
                            .setTitle("移除设备")
                            .setMessage(removeTCar
                                    ? "移除后将删除该车机记录，并清除已保存的车机 WiFi 凭据。"
                                    : "移除后可在设备重新连接时再次添加。")
                            .setNegativeButton("取消", null)
                            .setPositiveButton("移除", (confirmDialog, button) -> {
                                final android.content.Context app =
                                        requireContext().getApplicationContext();
                                final String deviceId = id;
                                new Thread(() -> {
                                    if (removeTCar) {
                                        // 先结束正在进行的车机会话，再清 WiFi 配置/凭据与数据库记录。
                                        com.typheye.tcar.TCarManager.detachIfActive(app, deviceId);
                                        com.typheye.tcar.TCarWifi.forgetSavedNetworks(app,
                                                ssid == null ? deviceId : ssid);
                                        com.typheye.tcar.TCarPrefs prefs =
                                                new com.typheye.tcar.TCarPrefs(app);
                                        if (ssid != null && ssid.equals(prefs.getLastSsid())) {
                                            prefs.clearCredentials();
                                        }
                                    } else {
                                        // 顺序很重要：先停引擎 → 再删实例目录 → 最后删记录。
                                        // 只删记录会留下运行中的 qemu（占端口/内存）和 1.5G 的
                                        // files/runtime/<设备id>（引擎+镜像+AVD），这就是"移除了还在跑"。
                                        try {
                                            com.typheye.wgpro.core.emu.VelaEmulatorManager.get()
                                                    .stop(app, deviceId);
                                        } catch (Throwable ignored) {
                                        }
                                        com.typheye.wgpro.core.emu.VelaProvision
                                                .purgeDevice(app, deviceId);
                                    }
                                    try (DeviceDatabase db = new DeviceDatabase(app)) {
                                        db.remove(deviceId);
                                    } catch (Throwable ignored) {
                                    }
                                    mainHandler.post(() -> {
                                        if (isAdded()) {
                                            refreshWithSpinner(refreshLayout);
                                        }
                                    });
                                }, "remove-device").start();
                            }).show();
                }).show();
    }

    private void refreshWithSpinner(@Nullable SwipeRefreshLayout layout) {
        if (layout == null) {
            refresh();
            return;
        }
        layout.setRefreshing(true);
        try {
            refresh();
        } catch (Throwable ignored) { }
        mainHandler.postDelayed(() -> {
            if (isAdded()) layout.setRefreshing(false);
        }, 250L);
    }

    private void showNoteDialog(String id, String currentNote) {
        View content = getLayoutInflater().inflate(R.layout.dialog_edittext, null, false);
        TextInputLayout layout = content.findViewById(R.id.textInputLayout);
        TextInputEditText input = content.findViewById(R.id.editText);
        layout.setHint("备注");
        input.setText(currentNote == null ? "" : currentNote);
        input.setSelection(input.length());
        input.setSingleLine(true);
        WGProBottomSheetDialog dialog = new WGProAlertDialogBuilder(requireContext())
                .setTitle("修改设备备注").setView(content).setNegativeButton("取消", null)
                .setPositiveButton("保存", null).create();
        dialog.setOnShowListener(ignored -> dialog.getButton(AlertDialog.BUTTON_POSITIVE)
                .setOnClickListener(v -> {
                    String value = input.getText() == null ? "" : input.getText().toString().trim();
                    try (DeviceDatabase db = new DeviceDatabase(requireContext())) {
                        db.updateNote(id, value);
                    }
                    dialog.dismiss();
                    refresh();
                }));
        dialog.show();
    }

    private static final class LocalPageAdapter
            extends RecyclerView.Adapter<LocalPageAdapter.Holder> {
        private final List<View> pages;
        LocalPageAdapter(List<View> pages) { this.pages = pages; setHasStableIds(true); }
        @Override public long getItemId(int position) { return position; }
        @Override public int getItemCount() { return pages.size(); }
        @NonNull @Override public Holder onCreateViewHolder(@NonNull ViewGroup parent, int type) {
            FrameLayout frame = new FrameLayout(parent.getContext());
            frame.setLayoutParams(new ViewGroup.LayoutParams(-1, -1));
            return new Holder(frame);
        }
        @Override public void onBindViewHolder(@NonNull Holder holder, int position) {
            View page = pages.get(position);
            if (page.getParent() instanceof ViewGroup) ((ViewGroup) page.getParent()).removeView(page);
            holder.frame.removeAllViews();
            holder.frame.addView(page, new FrameLayout.LayoutParams(-1, -1));
        }
        static final class Holder extends RecyclerView.ViewHolder {
            final FrameLayout frame;
            Holder(FrameLayout frame) { super(frame); this.frame = frame; }
        }
    }
}
