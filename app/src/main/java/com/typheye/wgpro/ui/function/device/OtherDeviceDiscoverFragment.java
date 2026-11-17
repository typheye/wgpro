package com.typheye.wgpro.ui.function.device;

import android.content.Context;
import android.net.Network;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.view.LayoutInflater;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

import androidx.activity.result.ActivityResultLauncher;
import androidx.activity.result.contract.ActivityResultContracts;
import androidx.annotation.NonNull;
import androidx.annotation.Nullable;
import androidx.appcompat.app.AlertDialog;
import androidx.fragment.app.Fragment;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.typheye.tcar.TCarClient;
import com.typheye.tcar.TCarPrefs;
import com.typheye.tcar.TCarWifi;
import com.typheye.tcar.TCarWifiConnector;
import com.typheye.tcar.TCarWifiScanner;
import com.typheye.wgpro.R;
import com.typheye.wgpro.data.DeviceDatabase;
import com.typheye.wgpro.ui.widget.WGProAlertDialogBuilder;
import com.typheye.wgpro.ui.widget.WGProBottomSheetDialog;
import com.typheye.wgpro.ui.widget.WGProHint;
import com.typheye.wgpro.ui.widget.WGProRefreshLayout;

import java.util.ArrayList;
import java.util.List;

/**
 * 「添加其他设备」页（{@link AddDeviceActivity#MODE_OTHER}）中的 Typheye Car 发现流程。
 *
 * <p>与「穿戴设备」的 XMS 扫描是两套独立来源：这里扫描附近前缀为
 * {@code "Typheye Car "} 的 WiFi，点选后：</p>
 * <ol>
 *   <li>提醒用户连接设备 WiFi（Android 10+ 由系统弹确认框，密码固定
 *       {@code hitypheye}）；</li>
 *   <li>连接成功后要求登录设备账号（预填上次的账号密码，保存在加密 prefs）；</li>
 *   <li>登录成功才写入设备库（{@code type='other'}、{@code class='tcar'}），
 *       随后释放设备 WiFi。</li>
 * </ol>
 */
public class OtherDeviceDiscoverFragment extends Fragment {

    private final Handler mainHandler = new Handler(Looper.getMainLooper());

    private TCarWifiScanner scanner;
    private TCarWifiConnector connector;
    private WGProRefreshLayout refreshLayout;
    private LinearLayout container;
    private View emptyView;

    private boolean resumed;
    private boolean scanning;
    private boolean connecting;
    private boolean wifiPrompted;
    private boolean permissionRequested;
    private boolean loginTransition;
    private WGProBottomSheetDialog connectionDialog;
    private ActivityResultLauncher<String[]> permissionLauncher;

    @Override
    public void onCreate(@Nullable Bundle state) {
        super.onCreate(state);
        permissionLauncher = registerForActivityResult(
                new ActivityResultContracts.RequestMultiplePermissions(), result -> {
                    if (!isAdded()) return;
                    if (TCarWifi.hasScanPermission(requireContext())) {
                        beginScan();
                    } else {
                        WGProHint.showError(requireContext(), "需要附近设备权限",
                                "授予「附近的设备」和「位置信息」权限后才能扫描附近其他设备。下拉刷新可重新申请。");
                        showNoNearbyDevices();
                    }
                });
    }

    @Nullable
    @Override
    public View onCreateView(@NonNull LayoutInflater inflater, @Nullable ViewGroup parent,
                             @Nullable Bundle state) {
        return inflater.inflate(R.layout.fragment_tcar_discover, parent, false);
    }

    @Override
    public void onViewCreated(@NonNull View view, @Nullable Bundle state) {
        super.onViewCreated(view, state);
        container = view.findViewById(R.id.tcar_discover_container);
        emptyView = view.findViewById(R.id.tcar_discover_empty);
        refreshLayout = view.findViewById(R.id.tcar_discover_refresh);
        refreshLayout.setOnRefreshListener(() -> {
            // 手动下拉刷新：允许重新弹出 WLAN / 权限 / 位置引导
            wifiPrompted = false;
            permissionRequested = false;
            beginScan();
        });
        // view_stream_empty 只显示空态。首次扫描结束后才出现；后续刷新时保持原有空态。
        hideStateMessage();
    }

    @Override
    public void onResume() {
        super.onResume();
        resumed = true;
        // 不在这里重置引导标记：从 WLAN/权限设置返回时不应再次弹同一个提醒，
        // 需要重新引导时用户可下拉刷新。
        beginScan();
    }

    @Override
    public void onPause() {
        resumed = false;
        stopScanning();
        super.onPause();
    }

    @Override
    public void onDestroyView() {
        mainHandler.removeCallbacksAndMessages(null);
        stopScanning();
        dismissConnectionDialog();
        releaseConnection();
        container = null;
        emptyView = null;
        refreshLayout = null;
        super.onDestroyView();
    }

    // ---------------------------------------------------------------- 扫描

    private void beginScan() {
        if (!isAdded() || !resumed || scanning || connecting) return;

        if (!TCarWifi.isWifiEnabled(requireContext())) {
            showNoNearbyDevices();
            stopRefresh();
            if (!wifiPrompted) {
                wifiPrompted = true;
                promptWifiOff();
            }
            return;
        }
        if (!TCarWifi.hasScanPermission(requireContext())) {
            showNoNearbyDevices();
            stopRefresh();
            // 每次进入本页只自动弹一次权限框，避免从权限框返回后又被立刻弹一次。
            if (!permissionRequested) {
                permissionRequested = true;
                permissionLauncher.launch(TCarWifi.scanPermissions());
            }
            return;
        }
        if (TCarWifi.needsLocationServices()
                && !TCarWifi.locationServicesEnabled(requireContext())) {
            showNoNearbyDevices();
            stopRefresh();
            promptLocationOff();
            return;
        }

        scanning = true;
        // 加载只使用下拉刷新圈。已有空态在用户主动刷新期间继续保留。
        if (refreshLayout != null) refreshLayout.post(() -> setRefresh(true));
        stopScanningOnly();
        scanner = new TCarWifiScanner(requireContext());
        scanner.start(new TCarWifiScanner.Listener() {
            @Override
            public void onResults(List<String> ssids) {
                if (!isAdded()) return;
                scanning = false;
                setRefresh(false);
                renderResults(ssids);
            }

            @Override
            public void onError(String message) {
                if (!isAdded()) return;
                scanning = false;
                setRefresh(false);
                WGProHint.showError(requireContext(), "扫描其他设备失败", message);
                showNoNearbyDevices();
            }
        });
    }

    private void stopScanning() {
        stopScanningOnly();
        scanning = false;
        setRefresh(false);
    }

    private void stopScanningOnly() {
        if (scanner != null) {
            scanner.stop();
            scanner = null;
        }
    }

    private void renderResults(List<String> ssids) {
        if (container == null) return;
        container.removeAllViews();
        List<String> available = new ArrayList<>();
        try (DeviceDatabase db = new DeviceDatabase(requireContext())) {
            for (String ssid : ssids) {
                if (!db.exists(TCarWifi.deviceId(ssid))) available.add(ssid);
            }
        }
        if (available.isEmpty()) {
            showEmpty("暂未发现可添加的其他设备",
                    "附近其他设备都已添加，或暂未发现新的设备。确认设备已通电并开启 WiFi 后下拉刷新。");
            return;
        }
        emptyView.setVisibility(View.GONE);
        for (String ssid : available) {
            View card = getLayoutInflater().inflate(R.layout.item_device_option, container, false);
            ((TextView) card.findViewById(R.id.device_option_avatar)).setText("T");
            ((TextView) card.findViewById(R.id.device_option_title)).setText(ssid);
            ((TextView) card.findViewById(R.id.device_option_subtitle))
                    .setText("可添加 | Typheye Car");
            card.setOnClickListener(v -> confirmConnect(ssid));
            container.addView(card);
        }
    }

    // ---------------------------------------------------------------- 连接

    private void confirmConnect(@NonNull String ssid) {
        if (connecting) return;
        new WGProAlertDialogBuilder(requireContext())
                .setTitle("连接其他设备")
                .setMessage("将连接「" + ssid + "」。连接成功后需要验证设备登录凭据。")
                .setNegativeButton("取消", null)
                .setPositiveButton("连接", (dialog, which) -> {
                    // setPositiveButton 的通用包装会在监听器返回后才 dismiss。
                    // 必须先标记为受控替换，否则紧随其后的进度弹窗会被活动弹窗防重入逻辑吞掉。
                    if (dialog instanceof WGProBottomSheetDialog) {
                        ((WGProBottomSheetDialog) dialog).dismissForReplacement();
                    }
                    connectWifi(ssid);
                })
                .show();
    }

    private void connectWifi(@NonNull String ssid) {
        if (connecting || !isAdded()) return;
        connecting = true;
        stopScanningOnly();
        showConnectionProgress("正在连接 WLAN…");
        connector = new TCarWifiConnector(requireContext());
        connector.connect(ssid, new TCarWifiConnector.Listener() {
            @Override
            public void onConnected(Network network) {
                if (!isAdded()) return;
                // 这里**不能**把 connecting 置回 false：设备 WiFi 已连上，但登录还没结束。
                // 保持 true 直到登录成功（或用户取消登录），取消时由 onDismiss 释放 WiFi。
                discoverCoreHost(ssid, network);
            }

            @Override
            public void onFailed(String message) {
                if (!isAdded()) return;
                dismissConnectionDialog();
                connecting = false;
                releaseConnection();
                WGProHint.showError(requireContext(), message);
            }
        });
    }

    private void showConnectionProgress(@NonNull String message) {
        View progressView = getLayoutInflater().inflate(R.layout.progress_dialog, null, false);
        ((TextView) progressView.findViewById(android.R.id.message))
                .setText(message);
        connectionDialog = new WGProAlertDialogBuilder(requireContext())
                .setTitle("连接其他设备")
                .setView(progressView)
                .setCancelable(false)
                .setNegativeButton("取消", (dialog, which) -> {
                    dismissConnectionDialog();
                    connecting = false;
                    releaseConnection();
                })
                .create();
        connectionDialog.show();
    }

    private void dismissConnectionDialog() {
        if (connectionDialog != null) {
            connectionDialog.dismiss();
            connectionDialog = null;
        }
    }

    /** 进度弹窗切换到登录弹窗时使用受控替换，避免 350ms 防重入窗口吞掉下一个弹窗。 */
    private void replaceConnectionDialog() {
        WGProBottomSheetDialog progress = connectionDialog;
        connectionDialog = null;
        if (progress != null) progress.dismissForReplacement();
    }

    /**
     * 原 tCar 协议：发现入口固定为 192.168.66.1，但 Core host 的实际 IP 来自
     * /test 返回的 devices[].ip。探测期间保持同一个圆形进度弹窗，直到登录框已准备好。
     */
    private void discoverCoreHost(@NonNull String ssid, @NonNull Network network) {
        new Thread(() -> {
            String host = null;
            String failure = null;
            try {
                host = new TCarClient(network).discoverCoreHost();
            } catch (Throwable error) {
                failure = loginErrorText(error);
            }
            final String discoveredHost = host;
            final String result = failure;
            mainHandler.post(() -> {
                if (!isAdded() || !connecting) return;
                if (result != null) {
                    dismissConnectionDialog();
                    connecting = false;
                    releaseConnection();
                    WGProHint.showError(requireContext(), "连接其他设备服务失败", result);
                    return;
                }
                requestLogin(ssid, network, discoveredHost);
            });
        }, "tcar-discovery").start();
    }

    // ---------------------------------------------------------------- 登录 / 落库

    private void requestLogin(@NonNull String ssid, @NonNull Network network,
                              @NonNull String coreHost) {
        if (!isAdded() || !connecting) return;
        TCarPrefs prefs = new TCarPrefs(requireContext());
        View content = getLayoutInflater().inflate(R.layout.dialog_tcar_login, null, false);
        TextInputLayout usernameLayout = content.findViewById(R.id.tcar_login_username_layout);
        TextInputLayout passwordLayout = content.findViewById(R.id.tcar_login_password_layout);
        TextInputEditText usernameView = content.findViewById(R.id.tcar_login_username);
        TextInputEditText passwordView = content.findViewById(R.id.tcar_login_password);
        TextView statusView = content.findViewById(R.id.tcar_login_status);
        usernameView.setText(prefs.getUsername());
        passwordView.setText(prefs.getPassword());
        usernameView.setSelection(usernameView.length());
        passwordView.setSelection(passwordView.length());

        WGProBottomSheetDialog loginDialog = new WGProAlertDialogBuilder(requireContext())
                .setTitle("登录凭据")
                .setView(content)
                .setNegativeButton("取消", null)
                .setPositiveButton("登录", null)
                .create();
        loginDialog.setOnShowListener(ignored -> {
            Button positive = loginDialog.getButton(AlertDialog.BUTTON_POSITIVE);
            positive.setOnClickListener(v -> {
                String username = textOf(usernameView).trim();
                String password = textOf(passwordView);
                usernameLayout.setError(null);
                passwordLayout.setError(null);
                if (username.isEmpty() || password.isEmpty()) {
                    statusView.setVisibility(View.VISIBLE);
                    statusView.setText("请输入设备账号和密码");
                    if (username.isEmpty()) usernameLayout.setError("请输入账号");
                    if (password.isEmpty()) passwordLayout.setError("请输入密码");
                    return;
                }
                TCarPrefs current = new TCarPrefs(requireContext());
                loginTransition = true;
                loginDialog.dismissForReplacement();
                showConnectionProgress("正在连接…");

                final Context app = requireContext().getApplicationContext();
                new Thread(() -> {
                    String failure = null;
                    try {
                        TCarClient client = new TCarClient(network);
                        client.login(coreHost, username, password);
                        // 只有登录成功才保存凭据，避免把输错的密码预填到下一次。
                        current.setUsername(username);
                        current.setPassword(password);
                        current.setLastSsid(ssid);
                        try (DeviceDatabase db = new DeviceDatabase(app)) {
                            db.upsertWithClass(TCarWifi.deviceId(ssid), ssid,
                                    DeviceDatabase.TYPE_OTHER, DeviceDatabase.CLASS_TCAR, false);
                        }
                    } catch (Throwable error) {
                        failure = loginErrorText(error);
                    }
                    final String result = failure;
                    mainHandler.post(() -> {
                        if (!isAdded() || !connecting) return;
                        if (result != null) {
                            dismissConnectionDialog();
                            connecting = false;
                            releaseConnection();
                            WGProHint.showError(requireContext(), "登录验证失败", result);
                            return;
                        }
                        connecting = false;
                        dismissConnectionDialog();
                        releaseConnection();
                        new WGProAlertDialogBuilder(requireContext())
                                .setTitle("连接成功")
                                .setMessage("已成功添加「" + ssid + "」。")
                                .setPositiveButton("确定", (doneDialog, which) ->
                                        requireActivity().finish())
                                .show();
                    });
                }, "tcar-login").start();
            });
        });
        loginDialog.setOnDismissListener(dialog -> {
            if (loginTransition) {
                loginTransition = false;
                return;
            }
            if (connecting) {
                connecting = false;
                releaseConnection();
            }
        });
        replaceConnectionDialog();
        loginDialog.show();
    }

    private static String textOf(@NonNull TextView view) {
        CharSequence value = view.getText();
        return value == null ? "" : value.toString();
    }

    /** 其他设备登录失败信息：把内部错误翻成可操作的中文，其余原样展示。 */
    @NonNull
    private static String loginErrorText(@NonNull Throwable error) {
        String raw = error.getMessage();
        if (raw == null || raw.trim().isEmpty()) return "登录失败";
        String lower = raw.toLowerCase(java.util.Locale.ROOT);
        if (lower.contains("invalid username or password")) {
            return "设备账号或密码错误";
        }
        if (lower.contains("timed out") || lower.contains("timeout")) {
            return "连接其他设备超时，请重试";
        }
        if (lower.contains("failed to connect") || lower.contains("connection refused")
                || lower.contains("connect failed")) {
            return "无法连接其他设备服务，请确认设备已启动";
        }
        return raw;
    }

    private void releaseConnection() {
        if (connector != null) {
            connector.release();
            connector = null;
        }
    }

    // ---------------------------------------------------------------- 空态 / 系统引导

    private void showEmpty(@NonNull String title, @NonNull String description) {
        if (emptyView == null) return;
        emptyView.setVisibility(View.VISIBLE);
        ((TextView) emptyView.findViewById(R.id.stream_empty_title)).setText(title);
        ((TextView) emptyView.findViewById(R.id.stream_empty_description)).setText(description);
    }

    private void showNoNearbyDevices() {
        if (container != null && container.getChildCount() > 0) return;
        showEmpty("暂未发现可添加的其他设备",
                "附近暂无可添加设备。确认设备已通电并开启 WiFi 后下拉刷新重试。");
    }

    private void hideStateMessage() {
        if (emptyView != null) emptyView.setVisibility(View.GONE);
    }

    private void setRefresh(boolean refreshing) {
        if (refreshLayout != null) {
            refreshLayout.setRefreshing(refreshing);
        }
    }

    private void stopRefresh() {
        setRefresh(false);
    }

    private void promptWifiOff() {
        if (!isAdded()) return;
        new WGProAlertDialogBuilder(requireContext())
                .setTitle("需要开启 WLAN")
                .setMessage("扫描附近其他设备需要先开启 WLAN。开启后回到本页会自动重新扫描。")
                .setNegativeButton("取消", null)
                .setPositiveButton("去开启", (dialog, which) -> {
                    try {
                        startActivity(TCarWifi.wifiSettingsIntent());
                    } catch (Exception error) {
                        WGProHint.showError(requireContext(), "无法打开 WLAN 设置");
                    }
                })
                .show();
    }

    private void promptLocationOff() {
        if (!isAdded()) return;
        new WGProAlertDialogBuilder(requireContext())
                .setTitle("需要开启位置信息")
                .setMessage("Android 12 及以下扫描附近设备 WiFi 需要打开系统位置信息开关。")
                .setNegativeButton("取消", null)
                .setPositiveButton("去开启", (dialog, which) -> {
                    try {
                        startActivity(TCarWifi.locationSettingsIntent());
                    } catch (Exception error) {
                        WGProHint.showError(requireContext(), "无法打开位置信息设置");
                    }
                })
                .show();
    }
}
