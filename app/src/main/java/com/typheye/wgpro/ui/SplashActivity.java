package com.typheye.wgpro.ui;

import android.annotation.SuppressLint;
import android.os.Bundle;
import android.content.Intent;
import android.view.View;
import android.view.animation.AnimationUtils;

import androidx.appcompat.app.AppCompatActivity;

import com.typheye.wgpro.R;
import com.typheye.wgpro.ui.main.MainActivity;
import com.typheye.wgpro.ui.oobe.OobeActivity;
import com.typheye.wgpro.utils.AppUtils;

@SuppressLint("CustomSplashScreen")
public class SplashActivity extends AppCompatActivity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        AppUtils.useScreenCutArea(getWindow(),this);
        setContentView(R.layout.activity_splash);
        AppUtils.fixScreenCutArea(findViewById(R.id.container));

        View logo = findViewById(R.id.iv_logo);
        logo.setAlpha(0f);
        logo.setScaleX(0.88f);
        logo.setScaleY(0.88f);
        logo.animate()
                .alpha(1f)
                .scaleX(1f)
                .scaleY(1f)
                .setDuration(300)
                .setInterpolator(AnimationUtils.loadInterpolator(this,
                        android.R.interpolator.fast_out_slow_in))
                .withEndAction(this::goToMain)
                .start();
    }

    private void goToMain() {
        if (isFinishing() || isDestroyed()) return;
        if (AppUtils.getAppInit(this)) {
            goMain();
        } else {
            goOOBE();
        }
    }

    @Override
    protected void onDestroy() {
        findViewById(R.id.iv_logo).animate().cancel();
        super.onDestroy();
    }

    void goMain(){
        Intent intent = new Intent(SplashActivity.this, MainActivity.class);
        startActivity(intent);
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
        finish();
    }

    void goOOBE(){
        Intent intent = new Intent(SplashActivity.this, OobeActivity.class);
        startActivity(intent);
        overridePendingTransition(R.anim.fade_in, R.anim.fade_out);
        finish();
    }

}
