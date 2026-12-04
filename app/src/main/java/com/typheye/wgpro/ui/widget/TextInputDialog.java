package com.typheye.wgpro.ui.widget;

import android.content.Context;
import android.content.DialogInterface;
import android.text.InputFilter;
import android.text.InputType;
import android.view.View;
import android.view.inputmethod.EditorInfo;

import androidx.annotation.NonNull;
import androidx.annotation.Nullable;

import com.google.android.material.textfield.TextInputEditText;
import com.google.android.material.textfield.TextInputLayout;
import com.typheye.wgpro.R;

/**
 * 统一的「单行文本输入」弹窗。
 *
 * <p>背景：以前「修改备注」在不同页面各写一套 —— 有的 inflate
 * {@code R.layout.dialog_edittext}（描边框），有的直接 {@code new TextInputLayout(ctx)}
 * 塞进弹窗（默认填充/下划线样式，跟应用主题完全不一致）。这里收口到一个入口，
 * 所有文本输入弹窗都走 {@code dialog_edittext}，保证外观与主题一致。</p>
 *
 * <p>新代码不要再自己拼 {@code TextInputLayout}，用 {@link #showNote} /
 * {@link #showPassword} 或 {@link #show}。</p>
 */
public final class TextInputDialog {

    /** 提交回调；内容已 trim。 */
    public interface OnSubmit {
        void onSubmit(@NonNull String value);
    }

    private TextInputDialog() {
    }

    /**
     * 「修改备注」：单行文本，取消 / 保存。
     *
     * @param maxLength 大于 0 时限长并显示计数器
     */
    public static WGProBottomSheetDialog showNote(@NonNull Context context,
                                                  @NonNull CharSequence title,
                                                  @NonNull CharSequence hint,
                                                  @Nullable CharSequence value,
                                                  int maxLength,
                                                  @NonNull OnSubmit onSubmit) {
        return show(context, title, null, hint, value,
                InputType.TYPE_CLASS_TEXT, maxLength, "保存", "取消", onSubmit);
    }

    /** 密码输入：带可见性切换图标，取消 / 连接。 */
    public static WGProBottomSheetDialog showPassword(@NonNull Context context,
                                                      @NonNull CharSequence title,
                                                      @Nullable CharSequence message,
                                                      @NonNull String positiveLabel,
                                                      @NonNull OnSubmit onSubmit) {
        return show(context, title, message, "密码", null,
                InputType.TYPE_CLASS_TEXT | InputType.TYPE_TEXT_VARIATION_PASSWORD,
                0, positiveLabel, "取消", onSubmit);
    }

    /**
     * 通用入口。
     *
     * @param message       可选副标题（放在标题下方）
     * @param inputType     {@link InputType} 组合
     * @param maxLength     大于 0 时限长并显示计数器
     * @param positiveLabel 确认按钮文案
     * @param negativeLabel 取消按钮文案
     */
    public static WGProBottomSheetDialog show(@NonNull Context context,
                                              @NonNull CharSequence title,
                                              @Nullable CharSequence message,
                                              @NonNull CharSequence hint,
                                              @Nullable CharSequence value,
                                              int inputType,
                                              int maxLength,
                                              @NonNull String positiveLabel,
                                              @NonNull String negativeLabel,
                                              @NonNull OnSubmit onSubmit) {
        View content = View.inflate(context, R.layout.dialog_edittext, null);
        TextInputLayout layout = content.findViewById(R.id.textInputLayout);
        TextInputEditText input = content.findViewById(R.id.editText);

        boolean password = (inputType & InputType.TYPE_TEXT_VARIATION_PASSWORD) != 0;
        layout.setHint(hint);
        input.setInputType(inputType);
        input.setSingleLine(true);
        input.setImeOptions(EditorInfo.IME_ACTION_DONE);
        if (password) {
            layout.setEndIconMode(TextInputLayout.END_ICON_PASSWORD_TOGGLE);
            input.setSaveEnabled(false);
            input.setImportantForAutofill(View.IMPORTANT_FOR_AUTOFILL_NO);
        }
        if (maxLength > 0) {
            layout.setCounterEnabled(true);
            layout.setCounterMaxLength(maxLength);
            input.setFilters(new InputFilter[]{new InputFilter.LengthFilter(maxLength)});
        }
        if (value != null) {
            input.setText(value);
            input.setSelection(input.length());
        }
        if (message != null && message.length() > 0) {
            layout.setHelperText(message);
        }

        WGProAlertDialogBuilder builder = new WGProAlertDialogBuilder(context).setTitle(title);
        WGProBottomSheetDialog dialog = builder.setView(content)
                .setNegativeButton(negativeLabel, null)
                .setPositiveButton(positiveLabel, null)
                .create();
        dialog.setOnShowListener(ignored -> {
            dialog.getButton(DialogInterface.BUTTON_POSITIVE).setOnClickListener(v -> {
                String text = input.getText() == null ? "" : input.getText().toString().trim();
                if (password && text.length() == 0) {
                    layout.setError("请输入密码");
                    return;
                }
                // 先回调再关闭：调用方可能需要在 onDismiss 里判断"是提交还是取消"
                try {
                    onSubmit.onSubmit(text);
                } finally {
                    dialog.dismiss();
                }
            });
            if (input.requestFocus()) {
                dialog.getWindow().setSoftInputMode(
                        android.view.WindowManager.LayoutParams.SOFT_INPUT_STATE_VISIBLE);
            }
        });
        dialog.show();
        return dialog;
    }
}
