package com.verity.skinorb;

import android.Manifest;
import android.app.Activity;
import android.app.role.RoleManager;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.telecom.TelecomManager;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int REQUEST_DIALER_ROLE = 41;
    private static final int REQUEST_CALL_PERMISSION = 42;

    private EditText numberField;
    private TextView roleStatus;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        buildUi();
        handleDialIntent(getIntent());
    }

    @Override
    protected void onNewIntent(Intent intent) {
        super.onNewIntent(intent);
        setIntent(intent);
        handleDialIntent(intent);
        if (numberField != null) numberField.setText(readNumber(intent));
    }

    private void handleDialIntent(Intent intent) {
        String number = readNumber(intent);
        if (number != null && !number.isEmpty() && numberField != null) {
            numberField.setText(number);
        }
    }

    private String readNumber(Intent intent) {
        if (intent == null) return null;
        Uri data = intent.getData();
        if (data == null) return null;
        String value = data.getSchemeSpecificPart();
        return value == null ? null : value;
    }

    private void buildUi() {
        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setPadding(dp(22), dp(28), dp(22), dp(22));
        root.setGravity(Gravity.CENTER_HORIZONTAL);
        root.setBackground(new GradientDrawable(GradientDrawable.Orientation.TL_BR,
                new int[]{0xFF10243C, 0xFF17112E, 0xFF090713}));
        setContentView(root);

        TextView brand = new TextView(this);
        brand.setText("SKIN ORB");
        brand.setTextColor(Color.WHITE);
        brand.setTextSize(32);
        brand.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        brand.setGravity(Gravity.CENTER);
        root.addView(brand, new LinearLayout.LayoutParams(-1, dp(50)));

        TextView subtitle = new TextView(this);
        subtitle.setText("Звонки с неожиданным поворотом");
        subtitle.setTextColor(0xFFD8CCF5);
        subtitle.setTextSize(15);
        subtitle.setGravity(Gravity.CENTER);
        root.addView(subtitle, new LinearLayout.LayoutParams(-1, dp(30)));

        roleStatus = new TextView(this);
        roleStatus.setTextColor(0xFFBFADEB);
        roleStatus.setTextSize(13);
        roleStatus.setGravity(Gravity.CENTER);
        roleStatus.setPadding(0, dp(8), 0, dp(8));
        root.addView(roleStatus, new LinearLayout.LayoutParams(-1, dp(42)));

        Button roleButton = makeButton("Сделать приложением для звонков", 0xFF5B21B6);
        roleButton.setOnClickListener(v -> requestDialerRole());
        root.addView(roleButton, new LinearLayout.LayoutParams(-1, dp(52)));

        numberField = new EditText(this);
        numberField.setSingleLine(true);
        numberField.setTextColor(Color.WHITE);
        numberField.setHintTextColor(0xFF9A8DB6);
        numberField.setHint("Номер телефона");
        numberField.setTextSize(22);
        numberField.setInputType(InputType.TYPE_CLASS_PHONE);
        numberField.setPadding(dp(16), 0, dp(16), 0);
        numberField.setBackground(roundRect(0xFF1E1A31, 0xFF51436F, dp(15)));
        LinearLayout.LayoutParams numberParams = new LinearLayout.LayoutParams(-1, dp(58));
        numberParams.topMargin = dp(18);
        root.addView(numberField, numberParams);

        String[][] keys = {
                {"1", "2", "3"},
                {"4", "5", "6"},
                {"7", "8", "9"},
                {"*", "0", "#"}
        };
        for (String[] row : keys) {
            LinearLayout rowLayout = new LinearLayout(this);
            rowLayout.setOrientation(LinearLayout.HORIZONTAL);
            LinearLayout.LayoutParams rowParams = new LinearLayout.LayoutParams(-1, dp(54));
            rowParams.topMargin = dp(7);
            root.addView(rowLayout, rowParams);
            for (String key : row) {
                Button b = makeButton(key, 0xFF28213D);
                b.setTextSize(21);
                LinearLayout.LayoutParams p = new LinearLayout.LayoutParams(0, -1, 1f);
                p.setMargins(dp(4), 0, dp(4), 0);
                rowLayout.addView(b, p);
                b.setOnClickListener(v -> numberField.append(key));
            }
        }

        LinearLayout actions = new LinearLayout(this);
        actions.setOrientation(LinearLayout.HORIZONTAL);
        LinearLayout.LayoutParams actionsParams = new LinearLayout.LayoutParams(-1, dp(54));
        actionsParams.topMargin = dp(13);
        root.addView(actions, actionsParams);

        Button erase = makeButton("⌫", 0xFF44345F);
        actions.addView(erase, new LinearLayout.LayoutParams(0, -1, 0.8f));
        erase.setOnClickListener(v -> {
            int length = numberField.length();
            if (length > 0) numberField.getText().delete(length - 1, length);
        });

        Button call = makeButton("☎  Позвонить", 0xFF16A765);
        LinearLayout.LayoutParams callParams = new LinearLayout.LayoutParams(0, -1, 1.7f);
        callParams.setMargins(dp(8), 0, 0, 0);
        actions.addView(call, callParams);
        call.setOnClickListener(v -> beginCall());

        Button demo = makeButton("Проверить SkinOrb", 0xFF6D28D9);
        LinearLayout.LayoutParams demoParams = new LinearLayout.LayoutParams(-1, dp(52));
        demoParams.topMargin = dp(12);
        root.addView(demo, demoParams);
        demo.setOnClickListener(v -> {
            Intent intent = new Intent(this, CallActivity.class);
            intent.putExtra(CallActivity.EXTRA_DEMO, true);
            intent.putExtra(CallActivity.EXTRA_DEMO_NAME, "Тестовый абонент");
            startActivity(intent);
        });

        TextView footer = new TextView(this);
        footer.setText("Кнопка «СИНХРОПНУТЬ» запускает только визуальную шутку. Звук и ход настоящего звонка не меняются.");
        footer.setTextColor(0xFF9E93B6);
        footer.setTextSize(12);
        footer.setGravity(Gravity.CENTER);
        footer.setPadding(dp(8), dp(14), dp(8), 0);
        root.addView(footer, new LinearLayout.LayoutParams(-1, -2));

        updateRoleStatus();
    }

    private void requestDialerRole() {
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager roleManager = getSystemService(RoleManager.class);
            if (roleManager != null && roleManager.isRoleAvailable(RoleManager.ROLE_DIALER)) {
                if (roleManager.isRoleHeld(RoleManager.ROLE_DIALER)) {
                    Toast.makeText(this, "SkinOrb уже выбран для звонков", Toast.LENGTH_SHORT).show();
                } else {
                    startActivityForResult(roleManager.createRequestRoleIntent(RoleManager.ROLE_DIALER),
                            REQUEST_DIALER_ROLE);
                }
            } else {
                Toast.makeText(this, "Системная роль звонилки недоступна на этом устройстве", Toast.LENGTH_LONG).show();
            }
        } else {
            Intent intent = new Intent(TelecomManager.ACTION_CHANGE_DEFAULT_DIALER);
            intent.putExtra(TelecomManager.EXTRA_CHANGE_DEFAULT_DIALER_PACKAGE_NAME, getPackageName());
            startActivity(intent);
        }
    }

    private void updateRoleStatus() {
        boolean isDefault = false;
        if (Build.VERSION.SDK_INT >= Build.VERSION_CODES.Q) {
            RoleManager manager = getSystemService(RoleManager.class);
            isDefault = manager != null && manager.isRoleHeld(RoleManager.ROLE_DIALER);
        }
        roleStatus.setText(isDefault
                ? "✓ SkinOrb назначен приложением для звонков"
                : "Сначала назначь SkinOrb приложением для звонков");
    }

    private void beginCall() {
        String number = numberField.getText().toString().trim();
        if (number.isEmpty()) {
            Toast.makeText(this, "Введи номер телефона", Toast.LENGTH_SHORT).show();
            return;
        }
        if (checkSelfPermission(Manifest.permission.CALL_PHONE) != PackageManager.PERMISSION_GRANTED) {
            requestPermissions(new String[]{Manifest.permission.CALL_PHONE}, REQUEST_CALL_PERMISSION);
            return;
        }
        placeCallNow();
    }

    private void placeCallNow() {
        String number = numberField.getText().toString().trim();
        if (number.isEmpty()) return;
        try {
            Intent intent = new Intent(Intent.ACTION_CALL, Uri.fromParts("tel", number, null));
            startActivity(intent);
        } catch (SecurityException error) {
            Toast.makeText(this, "Android не выдал разрешение на звонки", Toast.LENGTH_LONG).show();
        } catch (RuntimeException error) {
            Toast.makeText(this, "Не удалось начать звонок: " + error.getMessage(), Toast.LENGTH_LONG).show();
        }
    }

    @Override
    protected void onActivityResult(int requestCode, int resultCode, Intent data) {
        super.onActivityResult(requestCode, resultCode, data);
        if (requestCode == REQUEST_DIALER_ROLE) {
            updateRoleStatus();
            Toast.makeText(this, resultCode == RESULT_OK
                    ? "SkinOrb готов принимать звонки"
                    : "Роль приложения для звонков не изменена", Toast.LENGTH_SHORT).show();
        }
    }

    @Override
    public void onRequestPermissionsResult(int requestCode, String[] permissions, int[] grantResults) {
        super.onRequestPermissionsResult(requestCode, permissions, grantResults);
        if (requestCode == REQUEST_CALL_PERMISSION
                && grantResults.length > 0
                && grantResults[0] == PackageManager.PERMISSION_GRANTED) {
            placeCallNow();
        } else if (requestCode == REQUEST_CALL_PERMISSION) {
            Toast.makeText(this, "Без разрешения Android звонок не начнётся", Toast.LENGTH_LONG).show();
        }
    }

    private Button makeButton(String text, int color) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(Color.WHITE);
        button.setTextSize(14);
        button.setAllCaps(false);
        button.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        button.setBackground(roundRect(color, 0x00000000, dp(16)));
        return button;
    }

    private GradientDrawable roundRect(int color, int stroke, int radius) {
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(color);
        shape.setCornerRadius(radius);
        if (stroke != 0) shape.setStroke(dp(1), stroke);
        return shape;
    }

    private int dp(float value) {
        return (int) (value * getResources().getDisplayMetrics().density + 0.5f);
    }
}
