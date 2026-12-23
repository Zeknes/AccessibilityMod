package io.github.zeknes.accessibilitymod;

import android.app.Activity;
import android.os.Bundle;
import android.widget.TextView;

public final class MainActivity extends Activity {
    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);

        TextView textView = new TextView(this);
        textView.setText(R.string.activity_text);
        textView.setTextSize(18);
        textView.setPadding(48, 64, 48, 48);
        setContentView(textView);
    }
}
