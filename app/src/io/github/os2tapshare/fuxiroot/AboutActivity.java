package io.github.os2tapshare.fuxiroot;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.DialogInterface;
import android.content.Intent;
import android.content.pm.PackageInfo;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Bundle;
import android.os.CountDownTimer;
import android.os.SystemClock;
import android.text.InputType;
import android.view.LayoutInflater;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

import java.io.File;
import java.io.FileInputStream;
import java.io.ByteArrayOutputStream;

public class AboutActivity extends Activity {

    private static final String REPO_URL = "https://github.com/bl0035-awa/fuxiroot";
    private static final String LICENSE_URL =
            "https://github.com/bl0035-awa/fuxiroot/blob/main/THIRD_PARTY_NOTICES.md";
    private static final String RELEASES_URL =
            "https://github.com/bl0035-awa/fuxiroot/releases";

    private static final long SECRET_TAP_WINDOW_MS = 3000L;
    private static final long LOCK_MS = 10000L;

    private int secretTaps = 0;
    private long lastSecretTap = 0L;
    private AlertDialog currentConfirmDialog;

    @Override
    protected void onCreate(Bundle b) {
        super.onCreate(b);
        setContentView(R.layout.about);

        View back = findViewById(R.id.aboutBack);
        if (back != null) {
            back.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { finish(); }
            });
        }

        View secretHeader = findViewById(R.id.secretHeader);
        if (secretHeader != null) {
            secretHeader.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { registerSecretTap(); }
            });
        }

        TextView version = (TextView) findViewById(R.id.aboutVersion);
        if (version != null) {
            try {
                PackageInfo pi = getPackageManager().getPackageInfo(getPackageName(), 0);
                version.setText("v" + pi.versionName + " (" + pi.versionCode + ")");
            } catch (Throwable ignored) {
            }
        }

        bindOpen(R.id.itemSource, REPO_URL);
        bindOpen(R.id.itemLicense, LICENSE_URL);
        bindOpen(R.id.itemUpdate, RELEASES_URL);

        View export = findViewById(R.id.itemExportLogs);
        if (export != null) {
            export.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) { exportLogs(); }
            });
        }
    }

    private void bindOpen(int id, final String url) {
        View v = findViewById(id);
        if (v == null) return;
        v.setOnClickListener(new View.OnClickListener() {
            @Override public void onClick(View view) {
                try {
                    startActivity(new Intent(Intent.ACTION_VIEW, Uri.parse(url)));
                } catch (Throwable t) {
                    Toast.makeText(AboutActivity.this,
                            R.string.about_open_failed, Toast.LENGTH_SHORT).show();
                }
            }
        });
    }

    /* ---------------- 日志导出 ---------------- */

    private void exportLogs() {
        String text = readText(new File(getFilesDir(), "fuxiroot_runtime.log"));
        if (text.isEmpty()) {
            text = readText(new File(getFilesDir(), "fuxiroot_log.txt"));
        }
        if (text.isEmpty()) {
            Toast.makeText(this, R.string.about_no_logs, Toast.LENGTH_SHORT).show();
            return;
        }
        if (text.length() > 180000) {
            text = text.substring(text.length() - 180000);
        }
        Intent send = new Intent(Intent.ACTION_SEND);
        send.setType("text/plain");
        send.putExtra(Intent.EXTRA_SUBJECT, "FuxiRoot 日志");
        send.putExtra(Intent.EXTRA_TEXT, text);
        try {
            startActivity(Intent.createChooser(send, "导出日志"));
        } catch (Throwable t) {
            Toast.makeText(this, R.string.about_open_failed, Toast.LENGTH_SHORT).show();
        }
    }

    private static String readText(File f) {
        if (f == null || !f.isFile() || f.length() <= 0) return "";
        FileInputStream in = null;
        try {
            in = new FileInputStream(f);
            ByteArrayOutputStream bos = new ByteArrayOutputStream();
            byte[] buf = new byte[8192];
            int n;
            while ((n = in.read(buf)) > 0) bos.write(buf, 0, n);
            return new String(bos.toByteArray(), "UTF-8");
        } catch (Throwable t) {
            return "";
        } finally {
            try { if (in != null) in.close(); } catch (Throwable ignored) {}
        }
    }

    private void registerSecretTap() {
        long now = SystemClock.elapsedRealtime();
        if (now - lastSecretTap > SECRET_TAP_WINDOW_MS) {
            secretTaps = 0;
        }
        lastSecretTap = now;
        secretTaps++;
        if (secretTaps >= 5) {
            secretTaps = 0;
            showDevQuestion();
        }
    }

    private void showDevQuestion() {
        if (!DevGate.available()) {
            Toast.makeText(this, R.string.dev_unavailable, Toast.LENGTH_SHORT).show();
            return;
        }
        final EditText input = new EditText(this);
        input.setSingleLine(true);
        input.setHint(R.string.dev_answer_hint);
        input.setInputType(InputType.TYPE_CLASS_NUMBER
                | InputType.TYPE_NUMBER_VARIATION_PASSWORD);
        input.setSelection(input.getText().length());

        LinearLayout wrap = new LinearLayout(this);
        wrap.setOrientation(LinearLayout.VERTICAL);
        int pad = (int) (getResources().getDisplayMetrics().density * 20);
        wrap.setPadding(pad, pad, pad, 0);
        wrap.addView(input, new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                LinearLayout.LayoutParams.WRAP_CONTENT));

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setTitle(R.string.dev_verify_title)
                .setMessage(R.string.dev_question)
                .setView(wrap)
                .setNegativeButton("取消", null)
                .setPositiveButton("确定", null)
                .setCancelable(true)
                .create();
        dialog.setOnShowListener(new DialogInterface.OnShowListener() {
            @Override public void onShow(DialogInterface d) {
                Button pos = dialog.getButton(AlertDialog.BUTTON_POSITIVE);
                if (pos != null) {
                    pos.setOnClickListener(new View.OnClickListener() {
                        @Override public void onClick(View v) {
                            String candidate = input.getText().toString().trim();
                            if (!DevGate.verifyAnswer(candidate)) {
                                Toast.makeText(AboutActivity.this,
                                        R.string.dev_wrong, Toast.LENGTH_SHORT).show();
                                dialog.dismiss();
                                return;
                            }
                            dialog.dismiss();
                            showWarning(1);
                        }
                    });
                }
            }
        });
        dialog.show();
    }

    private void showWarning(final int stage) {
        if (!DevGate.startStage(stage)) {
            DevGate.reset();
            Toast.makeText(this, R.string.dev_retry_later, Toast.LENGTH_SHORT).show();
            return;
        }

        View content = LayoutInflater.from(this)
                .inflate(R.layout.dialog_dev_confirm, null);
        final TextView msg = (TextView) content.findViewById(R.id.devDialogMessage);
        final Button ret = (Button) content.findViewById(R.id.devReturn);
        final Button ok = (Button) content.findViewById(R.id.devConfirm);

        if (msg != null) {
            msg.setText(stage == 1 ? R.string.dev_warning_1 : R.string.dev_warning_2);
        }

        final AlertDialog dialog = new AlertDialog.Builder(this)
                .setView(content)
                .setCancelable(false)
                .create();
        dialog.setCanceledOnTouchOutside(false);
        currentConfirmDialog = dialog;

        if (ret != null) {
            ret.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    DevGate.reset();
                    dialog.dismiss();
                }
            });
        }

        if (ok != null) {
            ok.setEnabled(false);
            ok.setTextColor(0xFF7F1D1D);
            ok.setOnClickListener(new View.OnClickListener() {
                @Override public void onClick(View v) {
                    DevGate.reset();
                    dialog.dismiss();
                }
            });
            ok.setOnLongClickListener(new View.OnLongClickListener() {
                @Override public boolean onLongClick(View v) {
                    if (!DevGate.confirmStage(stage)) {
                        Toast.makeText(AboutActivity.this,
                                R.string.dev_retry_later, Toast.LENGTH_SHORT).show();
                        dialog.dismiss();
                        return true;
                    }
                    dialog.dismiss();
                    if (stage == 1) {
                        showWarning(2);
                    } else {
                        showUnlocked();
                    }
                    return true;
                }
            });
        }

        final CountDownTimer[] localTimer = new CountDownTimer[1];
        dialog.setOnDismissListener(new DialogInterface.OnDismissListener() {
            @Override public void onDismiss(DialogInterface d) {
                if (localTimer[0] != null) {
                    localTimer[0].cancel();
                    localTimer[0] = null;
                }
                if (currentConfirmDialog == dialog) currentConfirmDialog = null;
            }
        });
        dialog.show();

        localTimer[0] = new CountDownTimer(LOCK_MS, 1000L) {
            @Override public void onTick(long msUntilFinished) {
            }
            @Override public void onFinish() {
                if (ok != null) {
                    ok.setEnabled(true);
                    ok.setTextColor(0xFFEF4444);
                }
            }
        }.start();
    }

    private void showUnlocked() {
        new AlertDialog.Builder(this)
                .setTitle(R.string.dev_gate_title)
                .setMessage(R.string.dev_unlocked)
                .setCancelable(false)
                .setPositiveButton("确定", new DialogInterface.OnClickListener() {
                    @Override public void onClick(DialogInterface d, int w) {
                        finish();
                    }
                })
                .show();
    }

    @Override
    public void onBackPressed() {
        if (currentConfirmDialog != null && currentConfirmDialog.isShowing()) {
            return;
        }
        super.onBackPressed();
    }
}
