package pl.sigiemki;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.widget.TextView;

/** Budzik ważnego wydarzenia na cały ekran, także na zablokowanym telefonie. */
public class AlarmActivity extends Activity {
    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        setShowWhenLocked(true);
        setTurnScreenOn(true);
        setContentView(R.layout.budzik);
        findViewById(R.id.wylacz).setOnClickListener(v -> off());
        findViewById(R.id.wylacz).postDelayed(this::finish, Reminders.RINGING);
        fill(getIntent());
    }

    @Override
    protected void onNewIntent(Intent i) {
        super.onNewIntent(i);
        setIntent(i);
        fill(i);
    }

    private void fill(Intent i) {
        ((TextView) findViewById(R.id.tytul)).setText(i.getStringExtra("title"));
        ((TextView) findViewById(R.id.opis)).setText(i.getStringExtra("text"));
    }

    private void off() {
        Reminders.silence(this, getIntent().getStringExtra(Reminders.ID));
        finish();
    }

    @Override
    @SuppressWarnings("deprecation")
    public void onBackPressed() {
        off();
    }
}
