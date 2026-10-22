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
EO
cat > .github/workflows/android.yml <<'EOF'
name: Build NASTA PAINT

on:
  workflow_dispatch:
  push:
    branches:
      - main
      - master

permissions:
  contents: read

jobs:
  build:
    name: Compile Android APK
    runs-on: ubuntu-latest

    steps:
      - name: Recuperer le projet
        uses: actions/checkout@v4

      - name: Installer Java 17
        uses: actions/setup-java@v4
        with:
          distribution: temurin
          java-version: '17'

      - name: Configurer Gradle
        uses: gradle/actions/setup-gradle@v4
        with:
          gradle-version: '8.7'

      - name: Installer le SDK Android
        uses: android-actions/setup-android@v3

      - name: Installer les composants Android
        run: sdkmanager "platforms;android-35" "build-tools;35.0.0"

      - name: Compiler NASTA PAINT
        run: gradle assembleDebug --no-daemon

      - name: Publier l'APK
        uses: actions/upload-artifact@v4
        with:
          name: NASTA-PAINT-APK
          path: app/build/outputs/apk/debug/app-debug.apk
          if-no-files-found: error
          retention-days: 14
