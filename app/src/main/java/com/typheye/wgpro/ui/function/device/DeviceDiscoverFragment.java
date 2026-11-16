package com.typheye.wgpro.ui.function.device;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.provider.Settings;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.typheye.wgpro.R;
import com.typheye.wgpro.core.CoreService;
import com.typheye.wgpro.core.xms.XmsConnectionProbe;
import com.typheye.wgpro.data.DeviceDatabase;
import com.xiaomi.xms.wearable.Wearable;
import com.xiaomi.xms.wearable.node.Node;
import com.xiaomi.xms.wearable.node.NodeApi;

/**
 * 附近设备（扫描/发现）：原 {@code AddDeviceActivity} 的逻辑，搬进 Fragment 后
 * Handler 与超时都随 {@code viewLifecycleOwner} 走，避免切页后仍在后台空转。
 */
public class DeviceDiscoverFragment extends Fragment {

    private static final long SCAN_DURATION_MS = 400L;
    private static final long ACTIVE_SCAN_TIMEOUT_MS = 10_000L;
    private static final long SCAN_POLL_INTERVAL_MS = 1_500L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable scanTick = this::queryConnection;

    private NodeApi nodeApi;
    private boolean resumed;
    /** 进入遮罩只在第一次扫描出现，之后（下拉刷新）不再出现。 */
    private boolean scanInFlight;
    private boolean activeScan;
    private long scanStartedAt;
    private String discoveredNodeId;
    private String discoveredNodeName;
    private View root;

    private final Runnable scanTimeout = () -> {
        if (!activeScan || !resumed || !isAdded()) {
            return;
        }
        activeScan = false;
        scanInFlight = false;
        showEmptyResult();
    };

    /** 空态标题：子类可按设备类型替换文案。 */
    protected int emptyTitleRes() {
        return R.string.add_device_empty_title;
    }

    /** 空态说明：子类可按设备类型替换文案。 */
    protected int emptyDescRes() {
        return R.string.add_device_empty_desc;
    }

    /** 本页添加的设备写入设备库的 type。 */
    protected String addedDeviceType() {
        return "xiaomi";
    }

    /** 发现卡片副标题里的服务名。 */
    protected String addDeviceServiceLabel() {
        return "小米运动健康";
    }

    /** 添加确认弹窗标题。 */
    protected String addConfirmTitle() {
        return "添加设备";
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup container,
                             @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_device_discover, container, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        root = view;
        // 空态文案**只在这里写一次**，用页面原本那两句（不按状态换词，也不自作主张改文案）；
        // 之后任何状态只切显隐，不再动文字。
        View empty = view.findViewById(R.id.add_device_empty);
        if (empty != null) {
            ((TextView) empty.findViewById(R.id.stream_empty_title))
                    .setText(emptyTitleRes());
            ((TextView) empty.findViewById(R.id.stream_empty_description))
                    .setText(emptyDescRes());
        }
        nodeApi = Wearable.getNodeApi(requireContext().getApplicationContext());
        com.typheye.wgpro.ui.widget.WGProRefreshLayout refresh =
                view.findViewById(R.id.add_device_refresh);
        refresh.setOnRefreshListener(this::startScan);
    }

    @Override
    public void onResume() {
        super.onResume();
        resumed = true;
        startScan();
    }

    @Override
    public void onPause() {
        resumed = false;
        mainHandler.removeCallbacks(scanTick);
        mainHandler.removeCallbacks(scanTimeout);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        mainHandler.removeCallbacksAndMessages(null);
        root = null;
        super.onDestroyView();
    }

    /** 遮罩到点自动收起后由宿主调用：重新开始一次扫描（等价于下拉刷新）。 */
    public void restartScan() {
        if (!isAdded()) return;
        startScan();
    }

    private void startScan() {
        mainHandler.removeCallbacks(scanTick);
        mainHandler.removeCallbacks(scanTimeout);
        activeScan = true;
        scanStartedAt = System.currentTimeMillis();
        // 刷新时不动已发现的卡片，避免闪烁；空态也不隐藏（无设备时它本就该在）
        // 加载态统一用下拉刷新指示器（原页面级遮罩已移除）。
        // 必须 post 到布局之后：SwipeRefreshLayout 在未排版时 setRefreshing(true) 不显示。
        if (root != null) {
            root.post(() -> setRefreshIndicator(true));
        }

        mainHandler.postDelayed(scanTimeout, ACTIVE_SCAN_TIMEOUT_MS);
        queryConnection();
    }

    private void queryConnection() {
        if (!resumed || !activeScan || scanInFlight || nodeApi == null || root == null) {
            return;
        }
        if (Settings.Global.getInt(requireContext().getContentResolver(),
                Settings.Global.BLUETOOTH_ON, 0) == 0) {
            handleScanResult(null);
            return;
        }
        scanInFlight = true;
        XmsConnectionProbe.probe(nodeApi, new XmsConnectionProbe.Callback() {
            @Override
            public void onResult(Node node) {
                if (!isAdded()) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    scanInFlight = false;
                    handleScanResult(node);
                });
            }

            @Override
            public void onError(@NonNull Exception error) {
                if (!isAdded()) {
                    return;
                }
                requireActivity().runOnUiThread(() -> {
                    scanInFlight = false;
                    if (activeScan && System.currentTimeMillis() - scanStartedAt
                            >= ACTIVE_SCAN_TIMEOUT_MS) {
                        activeScan = false;
                        showEmptyResult();
                    }
                    if (activeScan) {
                        mainHandler.postDelayed(scanTick, SCAN_POLL_INTERVAL_MS);
                    }
                });
            }
        });
    }

    private void handleScanResult(@Nullable Node node) {
        if (!resumed || !activeScan || !isAdded() || root == null) {
            return;
        }
        long elapsed = System.currentTimeMillis() - scanStartedAt;
        if (elapsed < SCAN_DURATION_MS) {
            mainHandler.postDelayed(() -> handleScanResult(node), SCAN_DURATION_MS - elapsed);
            return;
        }
        if (node != null) {
            mainHandler.removeCallbacks(scanTimeout);
            showConnectedNode(node);
            activeScan = false;
            return;
        }
        if (elapsed < ACTIVE_SCAN_TIMEOUT_MS) {
            mainHandler.postDelayed(scanTick, SCAN_POLL_INTERVAL_MS);
            return;
        }
        activeScan = false;
        mainHandler.removeCallbacks(scanTimeout);
        showEmptyResult();
    }

    private void showConnectedNode(@NonNull Node node) {
        stopRefresh();
        TextView title = root.findViewById(R.id.device_option_title);
        TextView initial = root.findViewById(R.id.device_option_avatar);
        View foundCard = root.findViewById(R.id.add_device_found_card);
        boolean exists;
        try (DeviceDatabase db = new DeviceDatabase(requireContext())) {
            exists = db.exists(node.id);
        }
        if (exists) {
            showEmptyState();
            return;
        }
        String deviceName = node.name == null || node.name.trim().isEmpty()
                ? "Xiaomi Wearable" : node.name.trim();
        discoveredNodeId = node.id;
        discoveredNodeName = deviceName;
        // 设备状态由 CoreService 统一持有（页面不再直接改全局状态）
        CoreService.markDeviceCandidate(requireContext(), node.id, deviceName);
        initial.setText(deviceName.substring(0, 1).toUpperCase());
        title.setText(deviceName);
        ((TextView) root.findViewById(R.id.device_option_subtitle))
                .setText("可添加 | " + addDeviceServiceLabel());
        View empty = root.findViewById(R.id.add_device_empty);
        if (empty != null) {
            empty.setVisibility(View.GONE);
        }
        foundCard.setVisibility(View.VISIBLE);
        // 点卡片**先确认再添加**（原来是直接落库 + 关页，误触就多一台设备）
        foundCard.setOnClickListener(v -> confirmAddDevice());
    }

    /** 点设备卡片：先弹 WGPro 底部弹窗确认（大标题 + 说明 + 整宽按钮 + 取消）。 */
    private void confirmAddDevice() {
        if (discoveredNodeId == null || discoveredNodeId.isEmpty()) {
            return;
        }
        final String id = discoveredNodeId;
        final String name = discoveredNodeName == null ? "" : discoveredNodeName;
        new com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder(requireContext())
                .setTitle(addConfirmTitle())
                .setMessage("将把「" + name + "」加入设备列表。")
                .setNegativeButton("取消", null)
                .setPositiveButton("添加", (dialog, which) -> {
                    try (DeviceDatabase db = new DeviceDatabase(requireContext())) {
                        db.upsert(id, name, addedDeviceType(), true);
                    }
                    requireActivity().finish();
                })
                .show();
    }

    private void showEmptyResult() {
        discoveredNodeId = null;
        discoveredNodeName = null;
        stopRefresh();
        showEmptyState();
    }

    /**
     * 显示标准空态（{@code view_stream_empty}）。
     *
     * <p>扫描中与"扫完没结果"都用它占位，**文案固定**（在 {@code onViewCreated} 设一次），
     * 不按状态换词 —— 这个页面以后要接的不只是小米设备，文案不该写死在某一种设备上。</p>
     */
    private void showEmptyState() {
        if (root == null) {
            return;
        }
        root.findViewById(R.id.add_device_found_card).setVisibility(View.GONE);
        View empty = root.findViewById(R.id.add_device_empty);
        if (empty != null) {
            empty.setVisibility(View.VISIBLE);
        }
    }

    /** 结束下拉刷新（扫描一轮结束就收起指示器）。扫描期间加载态也走这里（原页面级遮罩已移除）。 */
    private void stopRefresh() {
        setRefreshIndicator(false);
    }

    /** 加载态统一用列表自己的下拉刷新指示器。 */
    private void setRefreshIndicator(boolean refreshing) {
        if (root == null) {
            return;
        }
        com.typheye.wgpro.ui.widget.WGProRefreshLayout refresh =
                root.findViewById(R.id.add_device_refresh);
        if (refresh != null) {
            refresh.setRefreshing(refreshing);
        }
    }

}
