package io.github.os2tapshare.fuxiroot;

import android.app.Activity;
import android.content.Intent;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;

/**
 * 首次启动免责声明页。
 *
 * 只在第一次启动时显示；同意后会记住状态，以后直接进入主界面。
 * 「不同意」直接退出。
 */
public class DisclaimerActivity extends Activity {

    private static final String PREFS = "fuxiroot";
    private static final String KEY_ACCEPTED = "disclaimer_accepted";
    private static final int WAIT_SEC = 5;

    private Button agreeBtn;
    private CountDownTimer timer;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);

        SharedPreferences sp = getSharedPreferences(PREFS, MODE_PRIVATE);
        if (sp.getBoolean(KEY_ACCEPTED, false)) {
            openMain();
            return;
        }

        int pad = (int) (getResources().getDisplayMetrics().density * 16);

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(0xFF0B0F14);
        root.setPadding(pad, pad, pad, pad);

        TextView title = new TextView(this);
        title.setText("使用前必读");
        title.setTextColor(0xFFF87171);
        title.setTextSize(22);
        root.addView(title);

        ScrollView sc = new ScrollView(this);
        TextView body = new TextView(this);
        body.setTextColor(0xFFC9D1D9);
        body.setTextSize(14);
        body.setLineSpacing(2f, 1.05f);
        body.setPadding(0, pad, 0, pad);
        body.setText(
                "FuxiRoot 仅用于你本人拥有设备的安全研究与学习。\n"
              + "请勿用于未经授权的设备。\n"
              + "\n"
              + "【风险提示】\n"
              + "· 本工具通过内核漏洞获取临时 root，属高危操作。\n"
              + "· 竞态失败可能导致内核卡死、黑屏或无响应；通常长按电源键强制重启即可恢复。\n"
              + "· 本工具本身不刷写 boot 分区、不改系统分区；但 root 后的任何操作风险由你自行承担。\n"
              + "· root 不会持久化：重启后恢复原状，需要重新提权。\n"
              + "\n"
              + "【支持范围】\n"
              + "· 仅支持 Xiaomi 13（fuxi，2211133C），HyperOS 3 / Android 16。\n"
              + "· 仅支持内核 5.15.178 与 5.15.194 两个已验证 profile。\n"
              + "· 不适用于 HyperOS 4 / Android 17 或其他机型；请勿强行运行。\n"
              + "\n"
              + "【注意事项】\n"
              + "1. 执行期间请保持本 App 在前台、屏幕常亮，不要退出。\n"
              + "2. 失败后请先重启手机再重试；出现 one-shot PI 状态时直接重试不会成功。\n"
              + "3. 默认优先使用已安装的 SukiSU Nova；也可在界面中选择官方 KernelSU。\n"
              + "4. 使用 0073 通道需要开启无线调试；在较新的安全补丁上 0073 可能失效，此时请用 Shizuku（ADB 模式）并授权本应用；重装 App 后需要重新授权。\n"
              + "\n"
              + "【免责声明】\n"
              + "本软件按“现状”提供，不附带任何明示或暗示担保。开发者不对数据丢失、设备损坏、保修失效或任何其他后果负责。\n"
              + "使用即表示你已知悉并同意以上内容。\n"
              + "\n"
              + "【致谢与许可】\n"
              + "本应用基于 FUVL2021/GhostRoot 的 MIT 许可代码修改；fuxi 8550 内核提权 payload、Shizuku 客户端/服务端等第三方组件的版权归各自作者所有。\n"
              + "完整说明与源码见项目 GitHub 仓库。\n"
        );
        sc.addView(body);
        root.addView(sc, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, 0, 1f));

        agreeBtn = new Button(this);
        agreeBtn.setText("我已阅读并同意（" + WAIT_SEC + "s）");
        agreeBtn.setEnabled(false);
        agreeBtn.setTextSize(16);
        agreeBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (timer != null) timer.cancel();
                getSharedPreferences(PREFS, MODE_PRIVATE)
                        .edit().putBoolean(KEY_ACCEPTED, true).apply();
                openMain();
            }
        });
        root.addView(agreeBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        Button rejectBtn = new Button(this);
        rejectBtn.setText("不同意（退出）");
        rejectBtn.setTextSize(14);
        rejectBtn.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View v) {
                if (timer != null) timer.cancel();
                finishAffinity();
            }
        });
        root.addView(rejectBtn, new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));

        setContentView(root);

        timer = new CountDownTimer(WAIT_SEC * 1000L, 1000L) {
            @Override public void onTick(long msLeft) {
                long s = (msLeft + 999) / 1000;
                agreeBtn.setText("我已阅读并同意（" + s + "s）");
            }
            @Override public void onFinish() {
                agreeBtn.setText("我已阅读并同意");
                agreeBtn.setEnabled(true);
                agreeBtn.setTextColor(Color.WHITE);
            }
        }.start();
    }

    private void openMain() {
        startActivity(new Intent(this, MainActivity.class));
        finish();
    }

    @Override
    protected void onDestroy() {
        if (timer != null) { timer.cancel(); timer = null; }
        super.onDestroy();
    }

    @Override
    public void onBackPressed() {
        if (timer != null) timer.cancel();
        finish();
    }
}
