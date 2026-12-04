package com.typheye.wgpro.ui.function.device;

import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.TextView;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.fragment.app.Fragment;

import com.typheye.wgpro.R;
import com.typheye.wgpro.ui.widget.WGProRefreshLayout;

/**
 * 「其他设备」扫描页：进页面自动扫一次，下拉可重新扫描。
 *
 * <p>历史上的实现扫描的是 tCar 车机（车机 WiFi {@code 192.168.66.1}、{@code tcar:<SSID>} 记录），
 * 车机能力已整体迁出 wgpro，本页因此**不再接入任何扫描源**：无论首次进入还是下拉刷新，
 * 扫描流程都照常走完（转圈 → 结束），结果恒为空态。
 * 这样页面、刷新交互、空态反馈都保持原样，只是永远发现不到设备。</p>
 *
 * <p>不要在这里加 tcar 相关常量或调用，也不要把空态改成"暂未开放"之类的提示文案。</p>
 */
public class OtherDeviceScanFragment extends Fragment {

    /** 首次进入的"扫描"时长：让刷新指示器有可见的起落，和真机发现页观感一致。 */
    private static final long SCAN_DURATION_MS = 600L;

    private final Handler mainHandler = new Handler(Looper.getMainLooper());
    private final Runnable finishScanTask = this::finishScan;

    private View root;
    private boolean resumed;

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
        // 空态文案只写一次，之后只切显隐
        View empty = view.findViewById(R.id.add_device_empty);
        if (empty != null) {
            ((TextView) empty.findViewById(R.id.stream_empty_title)).setText("暂无其他设备");
            ((TextView) empty.findViewById(R.id.stream_empty_description))
                    .setText("附近没有可添加的其他设备，下拉可重新扫描。");
        }
        View found = view.findViewById(R.id.add_device_found_card);
        if (found != null) {
            found.setVisibility(View.GONE);
        }
        WGProRefreshLayout refresh = view.findViewById(R.id.add_device_refresh);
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
        mainHandler.removeCallbacks(finishScanTask);
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        mainHandler.removeCallbacksAndMessages(null);
        root = null;
        super.onDestroyView();
    }

    /** 由宿主在遮罩收起后调用：等价于下拉刷新。 */
    public void restartScan() {
        if (!isAdded()) {
            return;
        }
        startScan();
    }

    private void startScan() {
        mainHandler.removeCallbacks(finishScanTask);
        if (root == null) {
            return;
        }
        // SwipeRefreshLayout 未排版时 setRefreshing(true) 不显示，必须 post 到布局之后
        root.post(this::setRefreshIndicator);
        mainHandler.postDelayed(finishScanTask, SCAN_DURATION_MS);
    }

    private void setRefreshIndicator() {
        if (root == null) {
            return;
        }
        WGProRefreshLayout refresh = root.findViewById(R.id.add_device_refresh);
        if (refresh != null) {
            refresh.setRefreshing(true);
        }
    }

    /** 扫描结束：收起指示器，保持空态（本页没有可用扫描源，恒无结果）。 */
    private void finishScan() {
        if (!isAdded() || root == null) {
            return;
        }
        WGProRefreshLayout refresh = root.findViewById(R.id.add_device_refresh);
        if (refresh != null) {
            refresh.setRefreshing(false);
        }
        View empty = root.findViewById(R.id.add_device_empty);
        if (empty != null) {
            empty.setVisibility(View.VISIBLE);
        }
        View found = root.findViewById(R.id.add_device_found_card);
        if (found != null) {
            found.setVisibility(View.GONE);
        }
    }
}
