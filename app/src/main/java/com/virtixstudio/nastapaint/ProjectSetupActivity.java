package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.widget.AdapterView;
import android.widget.ArrayAdapter;
import android.widget.Button;
import android.widget.EditText;
import android.widget.LinearLayout;
import android.widget.Spinner;
import android.widget.TextView;
import android.widget.Toast;

import java.io.IOException;
import java.util.List;

/** Formulaire de création : one shot (manga) ou illustration. */
public class ProjectSetupActivity extends Activity {

    public static final String EXTRA_KIND = "kind";
    public static final String KIND_ONESHOT = "oneshot";
    public static final String KIND_ILLUSTRATION = "illustration";
    public static final String KIND_ANIMATION = "animation";

    private static final int MAX_PAGES = 200;

    private boolean oneShot;
    private boolean animation;
    private List<PageFormat> formats;
    private ProjectStore store;

    private EditText editName;
    private EditText editPages;
    private EditText editWidth;
    private EditText editHeight;
    private Spinner spinnerFormat;
    private LinearLayout customBlock;
    private TextView textFormatInfo;

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        setContentView(R.layout.activity_project_setup);

        store = new ProjectStore(this);
        oneShot = KIND_ONESHOT.equals(getIntent().getStringExtra(EXTRA_KIND));
        animation = KIND_ANIMATION.equals(getIntent().getStringExtra(EXTRA_KIND));

        TextView setupTitle = findViewById(R.id.setupTitle);
        TextView labelFormat = findViewById(R.id.labelFormat);
        LinearLayout pagesBlock = findViewById(R.id.pagesBlock);
        editName = findViewById(R.id.editName);
        editName.setHint("Sans titre (facultatif)");
        editPages = findViewById(R.id.editPages);
        editWidth = findViewById(R.id.editWidth);
        editHeight = findViewById(R.id.editHeight);
        spinnerFormat = findViewById(R.id.spinnerFormat);
        customBlock = findViewById(R.id.customBlock);
        final FrameSizeView frameView = new FrameSizeView(this);
        customBlock.addView(frameView, 0, new LinearLayout.LayoutParams(-1, (int) (280 * getResources().getDisplayMetrics().density)));
        final boolean[] frameBusy = {false};
        if (editWidth.getText().length() == 0) {
            editWidth.setText("1240");
            editHeight.setText("1754");
        }
        frameView.setSize(1240, 1754);
        frameView.setListener((fw, fh) -> {
            frameBusy[0] = true;
            editWidth.setText(String.valueOf(fw));
            editHeight.setText(String.valueOf(fh));
            frameBusy[0] = false;
        });
        android.text.TextWatcher frameWatcher = new android.text.TextWatcher() {
            public void beforeTextChanged(CharSequence s, int a, int b, int c) {}
            public void onTextChanged(CharSequence s, int a, int b, int c) {}
            public void afterTextChanged(android.text.Editable s) {
                if (frameBusy[0]) return;
                Integer ww = parseInt(editWidth);
                Integer hh = parseInt(editHeight);
                if (ww != null && hh != null) frameView.setSize(ww, hh);
            }
        };
        editWidth.addTextChangedListener(frameWatcher);
        editHeight.addTextChangedListener(frameWatcher);
        textFormatInfo = findViewById(R.id.textFormatInfo);
        Button btnCreate = findViewById(R.id.btnCreate);

        if (oneShot) {
            setupTitle.setText(R.string.setup_oneshot_title);
            labelFormat.setText(R.string.label_format);
            pagesBlock.setVisibility(View.VISIBLE);
            formats = PageFormat.mangaFormats();
        } else {
            setupTitle.setText(R.string.setup_illustration_title);
            labelFormat.setText(R.string.label_format_illustration);
            pagesBlock.setVisibility(View.GONE);
            formats = PageFormat.illustrationFormats();
            if (animation) {
                setupTitle.setText("Nouvelle animation");
                labelFormat.setText("Format de la vidéo");
                pagesBlock.setVisibility(View.VISIBLE);
                editPages.setText("12");
                formats = AnimationFormat.asPageFormats();
            }
        }

        ArrayAdapter<PageFormat> adapter = new ArrayAdapter<>(
                this, android.R.layout.simple_spinner_item, formats);
        adapter.setDropDownViewResource(android.R.layout.simple_spinner_dropdown_item);
        spinnerFormat.setAdapter(adapter);
        spinnerFormat.setOnItemSelectedListener(new AdapterView.OnItemSelectedListener() {
            @Override
            public void onItemSelected(AdapterView<?> parent, View view, int position, long id) {
                updateFormatUi();
            }

            @Override
            public void onNothingSelected(AdapterView<?> parent) {
                updateFormatUi();
            }
        });
        updateFormatUi();

        FormatPicker.build(this, (LinearLayout) findViewById(R.id.formatCards), formats, spinnerFormat, this::updateFormatUi);
        spinnerFormat.setVisibility(View.GONE);

        findViewById(R.id.btnBack).setOnClickListener(v -> finish());
        btnCreate.setOnClickListener(v -> onCreateClicked());
    }

    private PageFormat selectedFormat() {
        int pos = spinnerFormat.getSelectedItemPosition();
        if (pos < 0 || pos >= formats.size()) {
            pos = 0;
        }
        return formats.get(pos);
    }

    private void updateFormatUi() {
        PageFormat f = selectedFormat();
        if (f.custom) {
            customBlock.setVisibility(View.VISIBLE);
            textFormatInfo.setText("");
        } else {
            customBlock.setVisibility(View.GONE);
            textFormatInfo.setText(getString(R.string.format_info, f.width, f.height));
        }
    }

    private static Integer parseInt(EditText field) {
        String s = field.getText().toString().trim();
        if (s.isEmpty()) {
            return null;
        }
        try {
            return Integer.valueOf(s);
        } catch (NumberFormatException e) {
            return null;
        }
    }

    private void onCreateClicked() {
        String name = editName.getText().toString().trim();
        String folder = ProjectStore.sanitize(name);

        String type = animation ? Project.TYPE_ANIMATION : (oneShot ? Project.TYPE_MANGA_ONESHOT : Project.TYPE_ILLUSTRATION);
        if (name.isEmpty() || folder.isEmpty()) {
            int n = 1;
            while (store.nameExists(type, "Sans titre " + n)) n++;
            name = "Sans titre " + n;
            folder = ProjectStore.sanitize(name);
        }
        if (store.nameExists(type, name)) {
            editName.setError(getString(R.string.err_name_exists));
            editName.requestFocus();
            return;
        }

        int pages = 1;
        if (oneShot || animation) {
            Integer v = parseInt(editPages);
            if (v == null || v < 1 || v > MAX_PAGES) {
                editPages.setError(getString(R.string.err_pages, MAX_PAGES));
                editPages.requestFocus();
                return;
            }
            pages = v;
        }

        PageFormat f = selectedFormat();
        int width = f.width;
        int height = f.height;
        String label = f.label;
        if (f.custom) {
            Integer w = parseInt(editWidth);
            Integer h = parseInt(editHeight);
            if (w == null) {
                editWidth.setError(getString(R.string.err_size_number));
                editWidth.requestFocus();
                return;
            }
            if (h == null) {
                editHeight.setError(getString(R.string.err_size_number));
                editHeight.requestFocus();
                return;
            }
            int check = PageFormat.validateSize(w, h);
            if (check == PageFormat.ERR_RANGE) {
                editWidth.setError(getString(R.string.err_size_range,
                        PageFormat.MIN_SIDE, PageFormat.MAX_SIDE));
                editWidth.requestFocus();
                return;
            }
            if (check == PageFormat.ERR_TOO_BIG) {
                editWidth.setError(getString(R.string.err_size_big,
                        (int) (PageFormat.MAX_PIXELS / 1000000L)));
                editWidth.requestFocus();
                return;
            }
            width = w;
            height = h;
            label = "Personnalisé";
        }

        Project project;
        try {
            project = store.create(type, name, pages, width, height, label);
        } catch (IOException e) {
            Toast.makeText(this, R.string.err_create, Toast.LENGTH_LONG).show();
            return;
        }

        // L'accueil est placé sous l'espace de travail : le retour arrière revient à l'accueil.
        Intent home = new Intent(this, MainActivity.class);
        home.addFlags(Intent.FLAG_ACTIVITY_CLEAR_TOP | Intent.FLAG_ACTIVITY_SINGLE_TOP);
        Intent workspace = new Intent(this, WorkspaceActivity.class);
        workspace.putExtra(WorkspaceActivity.EXTRA_KEY, project.key());
        startActivity(home);
        startActivity(workspace);
        finish();
    }
}
