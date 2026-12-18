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
 * 首次启动的高风险警告与免责声明页。
 *
 * 同意后记住状态，以后直接进入主界面；但每次提权前主界面还会再次弹确认框。
 */
public class DisclaimerActivity extends Activity {

    private static final String PREFS = "fuxiroot";
    // v1.1 免责声明条款加强，使用新 key 强制已有 v1.0 用户重新确认一次。
    private static final String KEY_ACCEPTED = "disclaimer_accepted_v2";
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
        title.setText("高风险警告与免责声明");
        title.setTextColor(0xFFF87171);
        title.setTextSize(21);
        title.setTypeface(null, android.graphics.Typeface.BOLD);
        root.addView(title);

        ScrollView sc = new ScrollView(this);
        TextView body = new TextView(this);
        body.setTextColor(0xFFC9D1D9);
        body.setTextSize(14);
        body.setLineSpacing(2f, 1.05f);
        body.setPadding(0, pad, 0, pad);
        body.setText(
                "FuxiRoot 仅用于你本人拥有并明确授权测试的设备的安全研究与学习。\n"
              + "请勿将本工具转借、交给他人、替他人操作，或指导他人在重要设备上使用。\n"
              + "\n"
              + "【高风险：可能变砖、数据全部丢失】\n"
              + "· 本工具通过内核漏洞获取临时 root，属于高危操作。\n"
              + "· 可能导致手机变砖（无法开机、无法进入系统、无法恢复），个人数据、应用、账号全部丢失，或设备保修失效。\n"
              + "· 即使本工具本身不刷写 boot/系统分区，也无法排除内核漏洞竞态、失败重试或 root 后的操作造成不可恢复的后果。\n"
              + "· 竞态失败还可能导致黑屏、冻结或无法响应，通常需要长按电源键强制重启。\n"
              + "\n"
              + "【责任限制——请务必阅读】\n"
              + "· 在适用法律允许的最大范围内，作者、维护者、贡献者及发布者不对任何直接或间接损失承担责任，包括但不限于：设备损坏、变砖、数据全部丢失、无法恢复、账号损失、利润损失、维修或更换费用。\n"
              + "· 无论使用者是你本人、他人、借用者或任何第三方，也无论本工具通过何种渠道获得，因使用、误用、转借、代操作或他人使用本工具造成的全部风险与后果，均由实际使用者自行承担。\n"
              + "· 他人使用、替他人操作或向他人提供本工具造成损失的，你不得向作者、维护者、贡献者或发布者主张任何责任；本工具不提供任何数据恢复、维修或赔偿。\n"
              + "· 本软件按“现状”提供，不附带任何明示或暗示担保。\n"
              + "· 如不能接受上述全部条款，请立即退出并卸载本工具，不要运行任何提权操作。\n"
              + "\n"
              + "【机型与版本检测】\n"
              + "· 仅允许 Xiaomi 13（fuxi / 2211133C）+ Android 16（SDK 36）+ HyperOS OS3 + 已验证内核。\n"
              + "· 已验证内核：5.15.178 与 5.15.194 两个 fuxi 版本。\n"
              + "· App 会强制检测机型、Android 版本、HyperOS 版本和内核；任一项不通过会禁用提权并显示原因。\n"
              + "· 不支持 HyperOS 4 / Android 17 或其他机型；请勿尝试绕过检测。\n"
              + "\n"
              + "【其他注意事项】\n"
              + "1. 执行期间请保持本 App 在前台、屏幕常亮，不要退出。\n"
              + "2. 失败后请先完整重启手机再重试；出现 one-shot PI 状态时直接重试不会成功。\n"
              + "3. 默认优先使用已安装的 SukiSU Nova；也可在界面中选择官方 KernelSU。\n"
              + "4. 使用 0073 通道需要开启无线调试；在较新的安全补丁上 0073 可能失效，此时请用 Shizuku（ADB 模式）并授权本应用；重装 App 后需要重新授权。\n"
              + "5. 每次点击“一键获取 Root”前还会再次弹出高风险确认框；点击继续即表示你再次确认并接受上述全部条款。\n"
              + "\n"
              + "【致谢与许可】\n"
              + "本应用基于 FUVL2021/GhostRoot 的 MIT 许可代码修改；fuxi 8550 内核提权 payload、Shizuku 客户端/服务端等第三方组件的版权归各自作者所有。\n"
              + "完整说明、第三方许可与源码见项目 GitHub 仓库。\n"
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
