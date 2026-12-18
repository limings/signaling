package io.github.limings.signaling;

import android.app.Activity;
import android.app.AlertDialog;
import android.content.Intent;
import android.graphics.Color;
import android.graphics.Typeface;
import android.net.Uri;
import android.os.Bundle;
import android.os.Handler;
import android.os.Looper;
import android.os.SystemClock;
import android.text.Editable;
import android.text.TextWatcher;
import android.view.Gravity;
import android.view.View;
import android.view.ViewGroup;
import android.view.WindowManager;
import android.view.inputmethod.InputMethodManager;
import android.widget.BaseAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.FrameLayout;
import android.widget.LinearLayout;
import android.widget.ListView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.io.OutputStream;
import java.util.ArrayList;
import java.util.Collections;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

public final class MainActivity extends Activity {
    private static final int OPEN_DOCUMENT = 10;
    private static final int SAVE_DOCUMENT = 11;
    private static final String DEMO_ASSET = "demo.json";

    private final Handler handler = new Handler(Looper.getMainLooper());
    private final ExecutorService io = Executors.newSingleThreadExecutor();
    private final Button[] tabs = new Button[ReplaySession.Kind.values().length];
    private final List<ReplaySession.Entry> rows = new ArrayList<>();
    private final Runnable tick = this::advancePlayback;

    private ReplaySession session;
    private Uri documentUri;
    private Uri pendingExport;
    private ReplaySession.Kind selected = ReplaySession.Kind.PARAMETER;
    private int positionMs;
    private int visibleCount;
    private long startTime;
    private boolean playing;
    private boolean busy;
    private boolean destroyed;
    private TextView subtitle;
    private TextView elapsed;
    private TextView empty;
    private SeekBar seek;
    private Button play;
    private Button demo;
    private Button open;
    private Button save;
    private EditText filter;
    private ListView list;
    private RowAdapter adapter;

    @Override
    protected void onCreate(Bundle savedState) {
        super.onCreate(savedState);
        getWindow().setSoftInputMode(WindowManager.LayoutParams.SOFT_INPUT_ADJUST_RESIZE
                | WindowManager.LayoutParams.SOFT_INPUT_STATE_ALWAYS_HIDDEN);
        buildView();

        if (savedState == null) {
            loadSession(null, -1);
            return;
        }

        selected = ReplaySession.Kind.values()[savedState.getInt("tab")];
        filter.setText(savedState.getString("query", ""));
        String uri = savedState.getString("document");
        String exportUri = savedState.getString("pendingExport");
        pendingExport = exportUri == null ? null : Uri.parse(exportUri);
        loadSession(uri == null ? null : Uri.parse(uri), savedState.getInt("position", -1));
    }

    @Override
    protected void onSaveInstanceState(Bundle state) {
        super.onSaveInstanceState(state);
        state.putInt("tab", selected.ordinal());
        state.putInt("position", session == null ? -1 : positionMs);
        state.putString("query", filter.getText().toString());
        if (documentUri != null) {
            state.putString("document", documentUri.toString());
        }
        if (pendingExport != null) {
            state.putString("pendingExport", pendingExport.toString());
        }
    }

    @Override
    protected void onPause() {
        pausePlayback();
        super.onPause();
    }

    @Override
    protected void onDestroy() {
        destroyed = true;
        handler.removeCallbacksAndMessages(null);
        io.shutdownNow();
        super.onDestroy();
    }

    private void buildView() {
        LinearLayout screen = column();
        screen.setPadding(dp(16), dp(12), dp(16), dp(8));
        screen.setBackgroundColor(getColor(R.color.bg));
        screen.setFocusableInTouchMode(true);

        TextView title = label("Signaling", 25, R.color.text_primary);
        title.setTypeface(Typeface.DEFAULT, Typeface.BOLD);
        screen.addView(title);
        subtitle = label("Loading session…", 14, R.color.text_secondary);
        subtitle.setPadding(0, dp(4), 0, dp(8));
        screen.addView(subtitle);

        LinearLayout documents = new LinearLayout(this);
        demo = button(documents, "Demo", () -> loadSession(null, -1));
        open = button(documents, "Import", () -> selectDocument(false));
        save = button(documents, "Export", () -> selectDocument(true));
        screen.addView(documents);

        LinearLayout timeline = new LinearLayout(this);
        timeline.setGravity(Gravity.CENTER_VERTICAL);
        play = new Button(this);
        play.setText("Play");
        play.setOnClickListener(view -> togglePlayback());
        timeline.addView(play);
        seek = new SeekBar(this);
        seek.setContentDescription("Replay position");
        timeline.addView(seek, new LinearLayout.LayoutParams(0, dp(48), 1));
        elapsed = label("", 12, R.color.text_secondary);
        elapsed.setGravity(Gravity.END);
        elapsed.setMinWidth(dp(92));
        timeline.addView(elapsed);
        screen.addView(timeline);

        seek.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar bar, int progress, boolean fromUser) {
                if (fromUser) {
                    pausePlayback();
                    updatePosition(progress);
                }
            }

            @Override
            public void onStartTrackingTouch(SeekBar bar) {
                pausePlayback();
            }

            @Override
            public void onStopTrackingTouch(SeekBar bar) {
            }
        });

        LinearLayout navigation = new LinearLayout(this);
        tabs[0] = button(navigation, "Params", () -> selectTab(ReplaySession.Kind.PARAMETER));
        tabs[1] = button(navigation, "Signals", () -> selectTab(ReplaySession.Kind.SIGNAL));
        tabs[2] = button(navigation, "Events", () -> selectTab(ReplaySession.Kind.EVENT));
        screen.addView(navigation);

        filter = new EditText(this);
        filter.setSingleLine(true);
        filter.setTextSize(15);
        filter.setHint("Filter this page");
        filter.addTextChangedListener(new TextWatcher() {
            @Override
            public void beforeTextChanged(CharSequence text, int start, int count, int after) {
            }

            @Override
            public void onTextChanged(CharSequence text, int start, int before, int count) {
                renderRows(true);
            }

            @Override
            public void afterTextChanged(Editable text) {
            }
        });
        screen.addView(filter);

        FrameLayout content = new FrameLayout(this);
        list = new ListView(this);
        adapter = new RowAdapter();
        list.setAdapter(adapter);
        list.setOnItemClickListener((parent, view, position, id) -> showDetails(rows.get(position)));
        empty = label("", 15, R.color.text_secondary);
        empty.setGravity(Gravity.CENTER);
        content.addView(list);
        content.addView(empty, new FrameLayout.LayoutParams(
                ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.MATCH_PARENT));
        list.setEmptyView(empty);
        screen.addView(content, new LinearLayout.LayoutParams(ViewGroup.LayoutParams.MATCH_PARENT, 0, 1));

        setContentView(screen);
        screen.requestFocus();
        updateControls();
    }

    private void selectDocument(boolean export) {
        Intent intent = new Intent(export ? Intent.ACTION_CREATE_DOCUMENT : Intent.ACTION_OPEN_DOCUMENT);
        intent.addCategory(Intent.CATEGORY_OPENABLE);
        intent.setType(export ? "application/json" : "*/*");
        if (export) {
            intent.putExtra(Intent.EXTRA_TITLE, "signaling-replay.json");
        }
        try {
            startActivityForResult(intent, export ? SAVE_DOCUMENT : OPEN_DOCUMENT);
        } catch (android.content.ActivityNotFoundException error) {
            showError("File picker unavailable", "Android did not provide a document picker.");
        }
    }

    @Override
    protected void onActivityResult(int request, int result, Intent data) {
        super.onActivityResult(request, result, data);
        if (result != RESULT_OK || data == null || data.getData() == null) {
            return;
        }
        if (request == OPEN_DOCUMENT) {
            loadSession(data.getData(), -1);
        } else if (request == SAVE_DOCUMENT) {
            if (session == null && busy) {
                pendingExport = data.getData();
            } else if (session != null) {
                exportSession(data.getData());
            }
        }
    }

    private void loadSession(Uri uri, int initialPosition) {
        pausePlayback();
        setBusy(true);
        io.execute(() -> {
            try {
                ReplaySession loaded = ReplaySession.read(uri == null
                        ? () -> getAssets().open(DEMO_ASSET)
                        : () -> getContentResolver().openInputStream(uri));
                runOnUiThread(() -> {
                    if (destroyed) {
                        return;
                    }
                    session = loaded;
                    documentUri = uri;
                    positionMs = 0;
                    visibleCount = -1;
                    subtitle.setText(loaded.title);
                    seek.setMax(loaded.durationMs());
                    updatePosition(initialPosition < 0 ? loaded.durationMs() : initialPosition);
                    setBusy(false);
                    list.setSelection(0);
                    if (pendingExport != null) {
                        Uri destination = pendingExport;
                        pendingExport = null;
                        exportSession(destination);
                    }
                });
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (destroyed) {
                        return;
                    }
                    setBusy(false);
                    if (session == null) {
                        pendingExport = null;
                        subtitle.setText("No session loaded");
                        renderRows(true);
                    }
                    showError(uri == null ? "Could not load demo" : "Could not import session",
                            error.getMessage());
                });
            }
        });
    }

    private void exportSession(Uri uri) {
        ReplaySession exporting = session;
        setBusy(true);
        io.execute(() -> {
            try (OutputStream output = getContentResolver().openOutputStream(uri, "wt")) {
                if (output == null) {
                    throw new IOException("The selected document could not be written.");
                }
                exporting.writeTo(output);
            } catch (Exception error) {
                runOnUiThread(() -> {
                    if (!destroyed) {
                        setBusy(false);
                        showError("Could not export session", error.getMessage());
                    }
                });
                return;
            }
            runOnUiThread(() -> {
                if (!destroyed) {
                    setBusy(false);
                    Toast.makeText(this, "Session exported", Toast.LENGTH_SHORT).show();
                }
            });
        });
    }

    private void selectTab(ReplaySession.Kind kind) {
        if (selected == kind) {
            return;
        }
        selected = kind;
        updateControls();
        if (filter.length() == 0) {
            renderRows(true);
        } else {
            filter.setText("");
        }
        getSystemService(InputMethodManager.class).hideSoftInputFromWindow(filter.getWindowToken(), 0);
        filter.clearFocus();
    }

    private void togglePlayback() {
        if (playing) {
            pausePlayback();
        } else if (session != null && session.durationMs() > 0) {
            if (positionMs == session.durationMs()) {
                updatePosition(0);
            }
            playing = true;
            startTime = SystemClock.elapsedRealtime() - positionMs;
            updateControls();
            advancePlayback();
        }
    }

    private void advancePlayback() {
        if (!playing) {
            return;
        }
        long progress = SystemClock.elapsedRealtime() - startTime;
        updatePosition((int) Math.min(progress, session.durationMs()));
        if (positionMs == session.durationMs()) {
            pausePlayback();
        } else {
            handler.postDelayed(tick, 150);
        }
    }

    private void pausePlayback() {
        playing = false;
        handler.removeCallbacks(tick);
        if (play != null) {
            updateControls();
        }
    }

    private void updatePosition(int requested) {
        if (session == null) {
            return;
        }
        positionMs = Math.max(0, Math.min(requested, session.durationMs()));
        seek.setProgress(positionMs);
        elapsed.setText(getString(R.string.playback_progress,
                displayTime(positionMs), displayTime(session.durationMs())));
        int count = 0;
        while (count < session.entries.size() && session.entries.get(count).atMs <= positionMs) {
            count++;
        }
        if (count != visibleCount) {
            visibleCount = count;
            renderRows(false);
        }
    }

    private void renderRows(boolean resetScroll) {
        rows.clear();
        if (session != null) {
            List<ReplaySession.Entry> prefix = session.entries.subList(0, Math.max(0, visibleCount));
            if (selected == ReplaySession.Kind.PARAMETER) {
                Map<String, ReplaySession.Entry> snapshot = new LinkedHashMap<>();
                for (ReplaySession.Entry entry : prefix) {
                    if (entry.kind == selected) {
                        snapshot.put(entry.key, entry);
                    }
                }
                rows.addAll(snapshot.values());
            } else {
                for (ReplaySession.Entry entry : prefix) {
                    if (entry.kind == selected) {
                        rows.add(entry);
                    }
                }
                Collections.reverse(rows);
            }

            String query = filter.getText().toString().trim().toLowerCase(Locale.ROOT);
            if (!query.isEmpty()) {
                rows.removeIf(entry -> !(entry.title + " " + entry.displayValue() + " " + entry.detail)
                        .toLowerCase(Locale.ROOT).contains(query));
                empty.setText("No matching entries");
            } else {
                empty.setText("No entries at this position");
            }
        } else {
            empty.setText(busy ? "Loading session…" : "Import a session or open the demo");
        }
        adapter.notifyDataSetChanged();
        if (resetScroll) {
            list.setSelection(0);
        }
    }

    private void setBusy(boolean value) {
        busy = value;
        updateControls();
        if (session == null) {
            renderRows(false);
        }
    }

    private void updateControls() {
        demo.setEnabled(!busy);
        open.setEnabled(!busy);
        save.setEnabled(!busy && session != null);
        boolean canReplay = !busy && session != null && session.durationMs() > 0;
        seek.setEnabled(canReplay);
        play.setEnabled(canReplay);
        play.setText(playing ? "Pause" : "Play");
        for (int index = 0; index < tabs.length; index++) {
            boolean active = index == selected.ordinal();
            tabs[index].setSelected(active);
            tabs[index].setTextColor(getColor(active ? R.color.accent : R.color.text_primary));
        }
    }

    private void showDetails(ReplaySession.Entry entry) {
        StringBuilder message = new StringBuilder("At ").append(displayTime(entry.atMs))
                .append(String.format(Locale.ROOT, ".%03d", entry.atMs % 1000));
        if (!entry.displayValue().isEmpty()) {
            message.append("\n").append(entry.displayValue());
        }
        if (!entry.detail.isEmpty()) {
            message.append("\n\n").append(entry.detail);
        }
        new AlertDialog.Builder(this)
                .setTitle(entry.title)
                .setMessage(message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private void showError(String title, String message) {
        new AlertDialog.Builder(this)
                .setTitle(title)
                .setMessage(message == null ? "An unexpected error occurred." : message)
                .setPositiveButton(android.R.string.ok, null)
                .show();
    }

    private String displayTime(int milliseconds) {
        int seconds = milliseconds / 1000;
        return String.format(Locale.ROOT, "%02d:%02d", seconds / 60, seconds % 60);
    }

    private Button button(LinearLayout parent, String text, Runnable action) {
        Button button = new Button(this);
        button.setText(text);
        button.setOnClickListener(view -> action.run());
        parent.addView(button, new LinearLayout.LayoutParams(0, dp(48), 1));
        return button;
    }

    private LinearLayout column() {
        LinearLayout result = new LinearLayout(this);
        result.setOrientation(LinearLayout.VERTICAL);
        return result;
    }

    private TextView label(String text, int size, int color) {
        TextView label = new TextView(this);
        label.setText(text);
        label.setTextSize(size);
        label.setTextColor(getColor(color));
        return label;
    }

    private int dp(int value) {
        return Math.round(value * getResources().getDisplayMetrics().density);
    }

    private final class RowAdapter extends BaseAdapter {
        @Override
        public int getCount() {
            return rows.size();
        }

        @Override
        public Object getItem(int position) {
            return rows.get(position);
        }

        @Override
        public long getItemId(int position) {
            return position;
        }

        @Override
        public View getView(int position, View convertView, ViewGroup parent) {
            ReplaySession.Entry entry = rows.get(position);
            LinearLayout line;
            if (convertView == null) {
                line = column();
                line.setPadding(dp(12), dp(10), dp(12), dp(10));
                line.addView(label("", 16, R.color.text_primary));
                line.addView(label("", 13, R.color.text_secondary));
            } else {
                line = (LinearLayout) convertView;
            }
            line.setBackgroundColor(position % 2 == 0 ? getColor(R.color.panel) : Color.TRANSPARENT);
            ((TextView) line.getChildAt(0)).setText(entry.title);
            ((TextView) line.getChildAt(1)).setText(selected == ReplaySession.Kind.PARAMETER
                    ? entry.displayValue()
                    : displayTime(entry.atMs) + "  " + entry.displayValue());
            return line;
        }
    }
}
