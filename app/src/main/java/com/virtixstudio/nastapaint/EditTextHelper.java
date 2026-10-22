package com.virtixstudio.nastapaint;

import android.app.AlertDialog;
import android.content.Context;
import android.text.InputType;
import android.widget.EditText;

public final class EditTextHelper {

    public interface NameCallback {
        void onNameEntered(String name);
    }

    private EditTextHelper() {
    }

    public static void show(Context context, NameCallback callback) {
        EditText input = new EditText(context);
        input.setSingleLine(true);
        input.setHint("Nom de l'illustration");
        input.setInputType(InputType.TYPE_CLASS_TEXT
                | InputType.TYPE_TEXT_FLAG_CAP_SENTENCES);

        new AlertDialog.Builder(context)
                .setTitle("Nouvelle illustration")
                .setMessage("Comment veux-tu nommer ton dessin ?")
                .setView(input)
                .setNegativeButton("Annuler", (dialog, which) -> dialog.dismiss())
                .setPositiveButton("Créer", (dialog, which) ->
                        callback.onNameEntered(input.getText().toString()))
                .show();
    }
}
