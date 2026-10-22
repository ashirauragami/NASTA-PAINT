package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Color;
import android.os.Bundle;
import android.view.Gravity;
import android.view.View;
import android.widget.Button;
import android.widget.LinearLayout;
import android.widget.TextView;

public class MainActivity extends Activity {

    private DrawingView drawingView;
    private boolean drawingMode = false;

    private final int[] colors = {
        Color.BLACK,
        Color.RED,
        Color.BLUE,
        Color.GREEN,
        Color.YELLOW,
        Color.MAGENTA,
        Color.CYAN,
        Color.WHITE
    };

    private final String[] colorNames = {
        "Noir", "Rouge", "Bleu", "Vert",
        "Jaune", "Magenta", "Cyan", "Blanc"
    };

    @Override
    protected void onCreate(Bundle savedInstanceState) {
        super.onCreate(savedInstanceState);
        showHome();
    }

    private TextView createText(String text, int size, int color) {
        TextView view = new TextView(this);
        view.setText(text);
        view.setTextSize(size);
        view.setTextColor(color);
        view.setGravity(Gravity.CENTER);
        return view;
    }

    private Button createButton(String text) {
        Button button = new Button(this);
        button.setText(text);
        button.setTextColor(Color.WHITE);
        button.setBackgroundTintList(
            android.content.res.ColorStateList.valueOf(Color.rgb(36, 87, 245))
        );
        return button;
    }

    private void showHome() {
        drawingMode = false;
        setContentView(R.layout.activity_main);

        Button createButton = findViewById(R.id.create_drawing_button);

        createButton.setOnClickListener(v -> showCreateDialog());
    }

    private void showCreateDialog() {
        EditTextHelper.show(this, name -> {
            if (name.trim().isEmpty()) {
                name = "Sans titre";
            }
            openDrawing(name.trim());
        });
    }

    private void openDrawing(String drawingName) {
        drawingMode = true;

        LinearLayout root = new LinearLayout(this);
        root.setOrientation(LinearLayout.VERTICAL);
        root.setBackgroundColor(Color.WHITE);

        LinearLayout toolbar = new LinearLayout(this);
        toolbar.setOrientation(LinearLayout.HORIZONTAL);
        toolbar.setGravity(Gravity.CENTER_VERTICAL);
        toolbar.setBackgroundColor(Color.rgb(248, 249, 252));

        Button back = createButton("Retour");
        Button undo = createButton("Annuler");
        Button redo = createButton("Rétablir");
        Button color = createButton("Couleur");

        toolbar.addView(back, new LinearLayout.LayoutParams(0, 52, 1));
        toolbar.addView(undo, new LinearLayout.LayoutParams(0, 52, 1));
        toolbar.addView(redo, new LinearLayout.LayoutParams(0, 52, 1));
        toolbar.addView(color, new LinearLayout.LayoutParams(0, 52, 1));

        TextView title = createText(drawingName, 16, Color.DKGRAY);
        title.setPadding(8, 10, 8, 10);

        drawingView = new DrawingView(this);

        root.addView(toolbar);
        root.addView(title);

        root.addView(
            drawingView,
            new LinearLayout.LayoutParams(
                LinearLayout.LayoutParams.MATCH_PARENT,
                0,
                1
            )
        );

        setContentView(root);

        back.setOnClickListener(v -> showHome());
        undo.setOnClickListener(v -> drawingView.undo());
        redo.setOnClickListener(v -> drawingView.redo());

        color.setOnClickListener(v -> {
            new AlertDialog.Builder(this)
                .setTitle("Choisir une couleur")
                .setItems(colorNames, (dialog, which) ->
                    drawingView.setBrushColor(colors[which])
                )
                .show();
        });
    }

    @Override
    public void onBackPressed() {
        if (drawingMode) {
            new AlertDialog.Builder(this)
                .setTitle("Quitter la toile ?")
                .setMessage("Le dessin actuel ne sera pas conservé.")
                .setNegativeButton("Continuer", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Quitter", (dialog, which) -> showHome())
                .show();
        } else {
            super.onBackPressed();
        }
    }
}
