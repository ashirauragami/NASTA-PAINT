package com.virtixstudio.nastapaint;
import android.app.Activity;
import android.content.Intent;
import android.os.Bundle;
import android.view.View;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.LinearLayout;
public class Studio3DActivity extends Activity {
    static void ajouterCarte(Activity a, View apres) {
        ViewGroup parent = (ViewGroup) apres.getParent();
        Button b = new Button(a);
        b.setText("Studio 3D");
        b.setAllCaps(false);
        b.setOnClickListener(v -> a.startActivity(new Intent(a, Studio3DActivity.class)));
        parent.addView(b, parent.indexOfChild(apres) + 1);
    }
    @Override
    protected void onCreate(Bundle s) {
        super.onCreate(s);
        LinearLayout l = new LinearLayout(this);
        l.setOrientation(LinearLayout.VERTICAL);
        l.setPadding(40, 80, 40, 40);
        l.setBackgroundColor(0xFF101010);
        entree(l, "Modélisation", new Intent(this, Model3DActivity.class).putExtra("studio", true));
        entree(l, "Animation 3D", new Intent(this, Anim3DActivity.class));
        entree(l, "Importer un modèle .obj", new Intent(this, ImportModelActivity.class));
        setContentView(l);
    }
    private void entree(LinearLayout l, String nom, Intent i) {
        Button b = new Button(this);
        b.setText(nom);
        b.setAllCaps(false);
        b.setOnClickListener(v -> startActivity(i));
        l.addView(b);
    }
}
