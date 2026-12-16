package br.thiago.arelgin;

import android.app.Activity;
import android.content.Context;
import android.content.SharedPreferences;
import android.graphics.Color;
import android.graphics.Typeface;
import android.graphics.drawable.GradientDrawable;
import android.graphics.drawable.RippleDrawable;
import android.content.res.ColorStateList;
import android.hardware.ConsumerIrManager;
import android.os.Bundle;
import android.os.Handler;
import android.os.HandlerThread;
import android.text.InputType;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.TextView;
import android.widget.Toast;

public class MainActivity extends Activity {
    private static final int BLUE = 0xFF0F4C81, INK = 0xFF17212B, MUTED = 0xFF55626F;
    private static final int PAGE = 0xFFF1F5F9, RED = 0xFFB3261E;
    private static final int[] FANS = {ElectraProtocol.FAN_AUTO, ElectraProtocol.FAN_LOW,
            ElectraProtocol.FAN_MED, ElectraProtocol.FAN_HIGH};
    private static final String[] FAN_NAMES = {"auto", "baixa", "média", "alta"};
    private static final String[] VARIANTS = {
            "A: padrão", "B: dois eixos de swing", "C: outro código de tecla",
            "D: liga e depois swing"};

    private ConsumerIrManager ir;
    private SharedPreferences prefs;
    private HandlerThread thread;
    private Handler sender;

    private int temp, fan, variant;
    private boolean swing, power;

    private TextView tempView, stateView, sentView;
    private Button swingBtn, fanBtn, variantBtn;
    private EditText hexInput;

    @Override protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        ir = (ConsumerIrManager) getSystemService(Context.CONSUMER_IR_SERVICE);
        prefs = getSharedPreferences("estado", MODE_PRIVATE);
        temp = prefs.getInt("temp", 17);
        fan = prefs.getInt("fan", 0);
        variant = prefs.getInt("variant", 0);
        swing = prefs.getBoolean("swing", true);
        power = prefs.getBoolean("power", false);
        thread = new HandlerThread("ir");
        thread.start();
        sender = new Handler(thread.getLooper());
        setContentView(buildUi());
        refresh();
        if (!hasIr()) sentView.setText("Este celular não informou um emissor infravermelho.");
    }

    @Override protected void onDestroy() {
        thread.quitSafely();
        super.onDestroy();
    }

    private View buildUi() {
        LinearLayout col = new LinearLayout(this);
        col.setOrientation(LinearLayout.VERTICAL);
        col.setPadding(dp(20), dp(20), dp(20), dp(32));

        stateView = text(16, MUTED);
        stateView.setGravity(Gravity.CENTER);
        col.addView(stateView);
        tempView = text(72, INK);
        tempView.setTypeface(Typeface.create("sans-serif-light", Typeface.NORMAL));
        tempView.setGravity(Gravity.CENTER);
        col.addView(tempView);

        Button cool = button("Gelar com swing", BLUE, Color.WHITE, 72);
        cool.setTextSize(20);
        cool.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { power = true; swing = true; sendState(true); }
        });
        col.addView(cool);

        Button minus = button("−", Color.WHITE, INK, 64);
        minus.setContentDescription("Diminuir temperatura");
        minus.setTextSize(28);
        minus.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { changeTemp(-1); }
        });
        Button plus = button("+", Color.WHITE, INK, 64);
        plus.setContentDescription("Aumentar temperatura");
        plus.setTextSize(28);
        plus.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { changeTemp(1); }
        });
        col.addView(row(minus, plus));

        swingBtn = button("", Color.WHITE, INK, 56);
        swingBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { swing = !swing; power = true; sendState(false); }
        });
        fanBtn = button("", Color.WHITE, INK, 56);
        fanBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                fan = (fan + 1) % FANS.length; power = true; sendState(false);
            }
        });
        col.addView(row(swingBtn, fanBtn));

        Button off = button("Desligar", Color.WHITE, RED, 56);
        off.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) { power = false; sendState(false); }
        });
        col.addView(off);

        final LinearLayout adv = new LinearLayout(this);
        adv.setOrientation(LinearLayout.VERTICAL);
        adv.setVisibility(View.GONE);
        final Button toggle = button("Mostrar testes", PAGE, BLUE, 48);
        toggle.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                boolean show = adv.getVisibility() != View.VISIBLE;
                adv.setVisibility(show ? View.VISIBLE : View.GONE);
                toggle.setText(show ? "Esconder testes" : "Mostrar testes");
            }
        });
        col.addView(toggle);
        col.addView(adv);

        variantBtn = button("", Color.WHITE, INK, 56);
        variantBtn.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                variant = (variant + 1) % VARIANTS.length; save(); refresh();
            }
        });
        adv.addView(variantBtn);
        TextView help = text(14, MUTED);
        help.setText("Toque para trocar a variante e depois use Gelar com swing. "
                + "A escolha fica salva.");
        help.setPadding(dp(4), dp(8), dp(4), dp(8));
        adv.addView(help);

        hexInput = new EditText(this);
        hexInput.setTextColor(INK);
        hexInput.setTextSize(14);
        hexInput.setTypeface(Typeface.MONOSPACE);
        hexInput.setHint("Comando em hex");
        hexInput.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_NO_SUGGESTIONS
                | InputType.TYPE_TEXT_FLAG_MULTI_LINE);
        adv.addView(hexInput);
        Button raw = button("Enviar hex", Color.WHITE, BLUE, 56);
        raw.setOnClickListener(new View.OnClickListener() {
            public void onClick(View v) {
                try {
                    transmit(ElectraProtocol.fromHex(hexInput.getText().toString()), null);
                } catch (IllegalArgumentException e) { toast(e.getMessage()); }
            }
        });
        adv.addView(raw);

        sentView = text(13, MUTED);
        sentView.setTypeface(Typeface.MONOSPACE);
        sentView.setTextIsSelectable(true);
        sentView.setPadding(dp(4), dp(12), dp(4), 0);
        col.addView(sentView);

        ScrollView scroll = new ScrollView(this);
        scroll.setBackgroundColor(PAGE);
        scroll.setFillViewport(true);
        scroll.addView(col);
        return scroll;
    }

    private void changeTemp(int delta) {
        int next = Math.max(ElectraProtocol.MIN_TEMP,
                Math.min(ElectraProtocol.MAX_TEMP, temp + delta));
        temp = next;
        power = true;
        sendState(false);
    }

    private byte[] frame(boolean withSwing) {
        int key = variant == 2 ? ElectraProtocol.KEY_ALT : ElectraProtocol.KEY_DEFAULT;
        return ElectraProtocol.cool(power, temp, FANS[fan], withSwing,
                withSwing && variant == 1, key);
    }

    private void sendState(boolean starting) {
        save();
        refresh();
        byte[] main = frame(swing);
        if (variant == 3 && starting) transmit(frame(false), main);
        else transmit(main, null);
    }

    private void transmit(final byte[] first, final byte[] second) {
        if (!hasIr()) { toast("Sem emissor infravermelho neste celular"); return; }
        String hex = ElectraProtocol.toHex(first);
        if (second != null) hex += "\n" + ElectraProtocol.toHex(second);
        sentView.setText("Enviado:\n" + hex);
        hexInput.setText(ElectraProtocol.toHex(second != null ? second : first));
        sender.post(new Runnable() {
            public void run() {
                try {
                    ir.transmit(ElectraProtocol.FREQ_HZ, ElectraProtocol.toPattern(first));
                    if (second != null) {
                        Thread.sleep(1200);
                        ir.transmit(ElectraProtocol.FREQ_HZ, ElectraProtocol.toPattern(second));
                    }
                } catch (final Exception e) {
                    runOnUiThread(new Runnable() {
                        public void run() { sentView.setText("Falha ao enviar: " + e); }
                    });
                }
            }
        });
    }

    private boolean hasIr() { return ir != null && ir.hasIrEmitter(); }

    private void save() {
        prefs.edit().putInt("temp", temp).putInt("fan", fan).putInt("variant", variant)
                .putBoolean("swing", swing).putBoolean("power", power).apply();
    }

    private void refresh() {
        tempView.setText(temp + "°C");
        stateView.setText(power ? "COOL" : "Desligado");
        swingBtn.setText(swing ? "Swing: ligado" : "Swing: parado");
        fanBtn.setText("Vento: " + FAN_NAMES[fan]);
        variantBtn.setText("Variante " + VARIANTS[variant]);
    }

    private LinearLayout row(Button a, Button b) {
        LinearLayout r = new LinearLayout(this);
        LinearLayout.LayoutParams la = new LinearLayout.LayoutParams(
                0, a.getLayoutParams().height, 1f);
        la.setMargins(0, dp(12), dp(6), 0);
        LinearLayout.LayoutParams lb = new LinearLayout.LayoutParams(
                0, b.getLayoutParams().height, 1f);
        lb.setMargins(dp(6), dp(12), 0, 0);
        r.addView(a, la);
        r.addView(b, lb);
        return r;
    }

    private Button button(String label, int bg, int fg, int heightDp) {
        Button b = new Button(this);
        b.setText(label);
        b.setAllCaps(false);
        b.setTextSize(16);
        b.setTextColor(fg);
        b.setStateListAnimator(null);
        GradientDrawable shape = new GradientDrawable();
        shape.setColor(bg);
        shape.setCornerRadius(dp(14));
        b.setBackground(new RippleDrawable(
                ColorStateList.valueOf(0x330F4C81), shape, null));
        LinearLayout.LayoutParams lp = new LinearLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, dp(heightDp));
        lp.setMargins(0, dp(12), 0, 0);
        b.setLayoutParams(lp);
        return b;
    }

    private TextView text(int sp, int color) {
        TextView t = new TextView(this);
        t.setTextSize(sp);
        t.setTextColor(color);
        return t;
    }

    private void toast(String s) { Toast.makeText(this, s, Toast.LENGTH_SHORT).show(); }

    private int dp(int v) {
        return Math.round(v * getResources().getDisplayMetrics().density);
    }
}
