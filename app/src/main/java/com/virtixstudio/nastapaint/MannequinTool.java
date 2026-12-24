package com.virtixstudio.nastapaint;

import android.app.Activity;
import android.app.AlertDialog;
import android.graphics.Bitmap;
import android.graphics.Canvas;
import android.graphics.Paint;
import android.graphics.Path;
import android.graphics.RectF;
import android.view.Gravity;
import android.view.ViewGroup;
import android.widget.Button;
import android.widget.ImageView;
import android.widget.LinearLayout;
import android.widget.ScrollView;
import android.widget.SeekBar;
import android.widget.TextView;
import android.widget.Toast;

import java.util.ArrayList;
import java.util.Collections;
import java.util.List;

/** Mannequin 3D articulé : 240 poses, angle de vue libre. */
final class MannequinTool {

    private MannequinTool() { }

    private static final float DEG = (float) (Math.PI / 180.0);

    // Champs d'une pose (degrés) :
    // py/pp/pr = bassin lacet/avant/roulis, sl/st/sb = buste penché/torsion/inclin.,
    // hp/hy/ht = tête, a* = bras A, b* = bras B (f flexion, a écart, t torsion, e coude),
    // l* = jambe A, m* = jambe B (f hanche, a écart, t torsion, k genou, p pied),
    // gm = sol (0 corps, 1 pieds, 2 tout), up = hauteur en l'air.
    private static final String[] KEYS = {"py", "pp", "pr", "sl", "st", "sb", "hp", "hy", "ht",
            "af", "aa", "at", "ae", "bf", "ba", "bt", "be",
            "lf", "la", "lt", "lk", "lp", "mf", "ma", "mt", "mk", "mp", "gm", "up"};
    private static final int N = KEYS.length;

    private static final String[] BASE = {
            "Debout|",
            "Debout, hanché|pr=-5 sb=4 la=7 ma=15 mf=12 mk=18 aa=10 ba=14 ae=14 be=24 hy=8 ht=-4",
            "Poings sur les hanches|aa=30 ae=60 at=-65 ba=30 be=60 bt=65 la=6 ma=6 sl=-2",
            "Bras croisés|af=28 aa=5 at=-80 ae=115 bf=28 ba=5 bt=80 be=115 la=5 ma=5 hp=3",
            "Marche|lf=24 lk=6 lp=14 mf=-18 mk=22 mp=-24 af=-18 ae=14 bf=24 be=28 sl=3 st=-6 la=2 ma=2",
            "Marche rapide|lf=34 lk=8 lp=20 mf=-26 mk=36 mp=-40 af=-32 ae=50 bf=38 be=72 sl=8 st=-10 la=2 ma=2 hp=-4",
            "Course|lf=70 lk=100 lp=-12 mf=-28 mk=65 mp=-50 af=-42 ae=90 bf=52 be=98 sl=18 st=-12 hp=-12 up=0.3",
            "Sprint|lf=88 lk=105 lp=-20 mf=-42 mk=45 mp=-60 af=-68 ae=85 bf=72 be=96 sl=26 pp=6 st=-16 hp=-18 up=0.55",
            "Saut|lf=45 lk=70 mf=25 mk=55 aa=150 ba=150 ae=10 be=10 sl=-4 hp=-14 la=12 ma=12 up=1.5",
            "Assis sur chaise|lf=90 lk=90 la=6 ma=6 af=28 aa=10 ae=12 bf=28 ba=10 be=12",
            "Assis penché en avant|lf=90 lk=95 la=9 ma=9 sl=48 hp=-30 af=68 ae=100 bf=68 be=100",
            "Assis, jambes croisées|lf=100 la=-12 lk=75 lp=-22 mf=90 mk=90 ma=5 af=28 aa=10 ae=15 bf=28 ba=10 be=15",
            "Assis au sol, jambes tendues|gm=0 lf=88 lk=3 mf=88 mk=3 la=8 ma=8 lp=70 mp=70 af=-30 aa=14 ae=6 bf=-30 ba=14 be=6",
            "Assis en tailleur|gm=0 lf=80 la=50 lk=130 mf=80 ma=50 mk=130 af=30 aa=15 ae=70 bf=30 ba=15 be=70 sl=8",
            "Accroupi|lf=112 lk=140 la=20 ma=20 sl=18 af=45 aa=12 ae=60 bf=45 ba=12 be=60 hp=-12",
            "Un genou à terre|gm=0 lf=80 lk=90 mf=5 mk=95 sl=6 af=45 ae=55 bf=-4 be=20 hp=-6 py=-12",
            "À genoux|gm=0 lf=4 lk=95 mf=4 mk=95 af=10 aa=10 ae=15 bf=10 ba=10 be=15 la=4 ma=4",
            "Allongé sur le dos|gm=0 pp=-90 aa=14 ba=14 ae=6 be=6 la=6 ma=6 lp=60 mp=60",
            "Allongé sur le ventre|gm=0 pp=90 hy=70 aa=14 ba=14 ae=6 be=6 la=6 ma=6",
            "Allongé sur le côté|gm=0 pr=90 lf=35 lk=75 mf=55 mk=100 aa=170 ae=15 bf=45 ba=10 be=75",
            "Penché en avant|sl=100 hp=-35 af=102 aa=8 ae=5 bf=102 ba=8 be=5 lk=6 mk=6",
            "Pose de mode|py=-18 pr=6 sb=-5 la=5 ma=14 mf=10 mk=16 aa=32 ae=62 at=-65 ba=8 be=14 hy=12 ht=7 hp=-3",
            "Héroïque|la=14 ma=14 sl=-6 hp=-8 aa=32 ae=60 at=-65 ba=32 be=60 bt=65",
            "T-pose|la=0 ma=0 aa=90 ae=0 ba=90 be=0",
            "A-pose|aa=40 ae=0 ba=40 be=0 la=8 ma=8",
            "Victoire|aa=150 ae=10 ba=150 be=10 hp=-22 sl=-8 la=11 ma=11",
            "Pointer devant|py=-12 af=90 aa=0 ae=0 ba=8 be=12 hy=12 sl=3 mf=6 mk=8",
            "Salut de la main|aa=75 at=90 ae=105 hy=14 ht=-5 sl=-1 ba=8 be=10",
            "Main devant le visage|af=75 aa=15 ae=120 hy=-10 hp=3 ba=8 be=12",
            "Penseur|af=70 aa=12 ae=140 bf=20 ba=5 bt=70 be=100 hp=14 hy=8 sl=6",
            "Fente|lf=58 lk=80 mf=-35 mk=25 mp=-45 sl=3 af=20 ae=40 bf=20 be=40 la=4 ma=4",
            "Garde de combat|py=-35 st=14 sl=8 hp=10 la=10 lf=14 lk=16 mf=-16 mk=16 ma=12 af=48 aa=15 ae=112 bf=62 ba=10 be=122",
            "Coup de poing|py=-30 st=-28 sl=12 hp=8 lf=22 lk=28 la=8 mf=-28 mk=16 ma=10 af=88 aa=0 ae=4 bf=50 ba=12 be=125",
            "Coup de pied|lf=88 lk=12 lp=40 mf=0 mk=6 sl=-18 aa=62 ae=18 ba=50 be=25 af=20 hp=4",
            "Lancer|py=-50 st=26 sl=10 hp=6 af=-12 aa=88 at=80 ae=90 bf=82 ba=18 be=6 mf=32 mk=26 lf=-12 lk=16 la=8 ma=10",
            "Danse|pr=6 sb=-8 st=10 hy=15 ht=8 hp=-6 aa=140 ae=15 ba=72 be=22 la=3 ma=16 mf=18 mk=24",
            "Se baisser|lf=60 lk=75 mf=60 mk=75 la=10 ma=10 sl=50 hp=-28 af=68 ae=12 bf=68 be=12",
            "S'étirer|af=170 aa=5 bf=170 ba=5 ae=3 be=3 sl=-8 hp=-16 la=2 ma=2",
            "Assis, genoux relevés|gm=0 lf=128 lk=150 mf=128 mk=150 la=8 ma=8 sl=18 af=85 aa=8 ae=100 bf=85 ba=8 be=100 hp=-8",
            "Regard par-dessus l'épaule|st=34 hy=-70 ht=-4 pr=3 la=3 ma=8 mf=8 mk=10 aa=12 ae=18 ba=10 be=20"
    };

    private static final List<float[]> POSES = new ArrayList<>();
    private static final List<String> NAMES = new ArrayList<>();

    static {
        String[] sfx = {"", " · miroir", " · tête à gauche", " · tête à droite",
                " · torsion", " · miroir + torsion"};
        for (String row : BASE) {
            int bar = row.indexOf('|');
            String name = row.substring(0, bar);
            float[] q0 = parse(row.substring(bar + 1));
            for (int v = 0; v < 6; v++) {
                float[] q = q0.clone();
                if (v == 1 || v == 5) {
                    mirror(q);
                }
                if (v == 2) {
                    q[7] = cl(q[7] + 35, -80, 80);
                } else if (v == 3) {
                    q[7] = cl(q[7] - 35, -80, 80);
                } else if (v >= 4) {
                    q[4] += 20;
                    q[0] -= 12;
                }
                POSES.add(q);
                NAMES.add(name + sfx[v]);
            }
        }
    }

    private static final String[] COMBAT = {
            "Combat · Garde de boxe|py=-35 st=14 sl=10 hp=12 la=10 lf=14 lk=18 mf=-16 mk=16 ma=12 af=60 aa=12 ae=120 bf=70 ba=8 be=128",
            "Combat · Direct du bras avant|py=-25 st=-22 sl=10 hp=8 lf=20 lk=26 la=8 mf=-24 mk=18 ma=10 af=90 aa=0 ae=3 bf=55 ba=10 be=125",
            "Combat · Crochet|py=-20 st=-30 sl=6 la=10 ma=12 lf=18 lk=24 mf=-20 mk=20 af=80 aa=40 ae=95 bf=55 ba=10 be=125",
            "Combat · Uppercut|py=-30 st=-18 sl=-2 lf=34 lk=48 mf=-20 mk=22 la=8 ma=10 af=70 aa=10 ae=75 at=-30 bf=60 ba=10 be=125 hp=4",
            "Combat · Coup de pied frontal|lf=85 lk=15 lp=40 mf=0 mk=6 sl=-12 aa=55 ae=20 ba=45 be=25 af=15 hp=4",
            "Combat · Coup de pied circulaire|py=-60 st=20 sl=-22 lf=70 lk=40 la=40 lp=20 mf=4 mk=10 aa=100 ae=25 ba=60 be=40 hp=2",
            "Combat · Coup de pied bas|py=-40 sl=20 lf=40 lk=10 la=25 lp=20 mf=-20 mk=40 aa=50 ae=40 ba=40 be=60",
            "Combat · Coup de pied sauté|lf=95 lk=20 lp=30 mf=40 mk=95 sl=-14 aa=70 ae=30 ba=60 be=45 up=1.1 hp=2",
            "Combat · Coup de genou|lf=100 lk=100 mf=4 mk=6 sl=10 af=60 aa=20 ae=110 bf=60 ba=20 be=110 hp=-6",
            "Combat · Coup de coude|py=-35 st=-26 sl=14 la=10 ma=12 lf=20 lk=26 mf=-20 mk=18 af=40 aa=70 ae=150 bf=60 ba=10 be=125",
            "Combat · Parade haute|py=-30 st=10 sl=6 la=10 ma=12 lf=14 lk=16 mf=-16 mk=16 af=40 aa=60 ae=130 at=-60 bf=70 ba=10 be=125 hp=6",
            "Combat · Parade basse|py=-30 sl=8 lk=20 lf=18 mf=-18 mk=20 la=12 ma=12 af=60 aa=20 ae=60 bf=60 ba=14 be=70",
            "Combat · Esquive en arrière|sl=-22 lf=20 lk=20 mf=-14 mk=24 la=10 ma=14 af=60 aa=12 ae=118 bf=65 ba=10 be=120 hp=8",
            "Combat · Esquive en bas|lf=65 lk=90 mf=45 mk=100 la=18 ma=20 sl=30 hp=-8 af=60 aa=12 ae=115 bf=65 ba=10 be=120",
            "Combat · Roulade|gm=2 sl=90 lf=100 lk=120 mf=100 mk=120 la=6 ma=6 af=60 aa=10 ae=100 bf=60 ba=10 be=100 hp=-50",
            "Combat · Chute en arrière|gm=0 pp=-70 lf=30 lk=40 mf=10 mk=20 la=20 ma=24 af=-20 aa=60 ae=20 bf=-10 ba=70 be=30 hp=14",
            "Combat · Projection|py=-40 st=30 sl=40 lf=40 lk=50 la=20 mf=-20 mk=30 ma=18 af=70 aa=30 ae=50 bf=60 ba=40 be=60 hp=-10",
            "Combat · Prise de lutte|lf=70 lk=85 mf=-10 mk=60 la=22 ma=24 sl=36 hp=-12 af=80 aa=30 ae=40 bf=80 ba=30 be=40",
            "Combat · Garde à l'épée|py=-40 st=16 sl=6 hp=8 la=10 lf=16 lk=20 mf=-18 mk=18 ma=12 af=70 aa=10 ae=60 at=-20 bf=55 ba=14 be=90",
            "Combat · Estoc|py=-50 st=-20 sl=14 hp=6 lf=58 lk=80 mf=-35 mk=22 mp=-45 la=8 ma=10 af=90 aa=0 ae=3 bf=-10 ba=40 be=80",
            "Combat · Frappe d'épée haute|py=-35 st=-15 sl=-4 lf=24 lk=30 mf=-20 mk=22 la=10 ma=12 af=165 aa=15 ae=40 bf=150 ba=20 be=60 hp=-8",
            "Combat · Frappe d'épée basse|py=-45 st=-30 sl=24 lf=60 lk=75 mf=-30 mk=30 la=12 ma=12 af=40 aa=60 ae=15 bf=30 ba=50 be=30",
            "Combat · Garde au bâton|py=-30 st=12 la=10 ma=12 lf=14 lk=16 mf=-16 mk=16 af=60 aa=25 ae=80 bf=55 ba=25 be=90",
            "Combat · Tir à l'arc|py=-85 st=30 la=12 ma=12 sl=2 af=90 aa=0 ae=2 bf=70 ba=10 be=150 bt=60 hy=-70",
            "Combat · Coup sauté à deux mains|lf=40 lk=70 mf=25 mk=55 la=12 ma=12 sl=14 af=150 aa=10 ae=20 bf=150 ba=10 be=20 up=1.2 hp=-6"
    };

    static {
        String[] csfx = {"", " · miroir", " · torsion", " · miroir + torsion"};
        for (String row : COMBAT) {
            int bar = row.indexOf('|');
            String name = row.substring(0, bar);
            float[] q0 = parse(row.substring(bar + 1));
            for (int v = 0; v < 4; v++) {
                float[] q = q0.clone();
                if (v == 1 || v == 3) {
                    mirror(q);
                }
                if (v >= 2) {
                    q[4] += 20;
                    q[0] -= 12;
                }
                POSES.add(q);
                NAMES.add(name + csfx[v]);
            }
        }
    }

    private static final String[] CHIBI = {
            "Chibi · Debout|",
            "Chibi · Content|aa=140 ae=15 ba=140 be=15 hp=-10 la=6 ma=6",
            "Chibi · Salut|aa=75 at=90 ae=105 hy=10 ba=8 be=10",
            "Chibi · Bras écartés|aa=90 ae=0 ba=90 be=0 la=8 ma=8",
            "Chibi · Course|lf=60 lk=90 mf=-25 mk=60 af=-45 ae=90 bf=50 be=95 sl=14 hp=-8 up=0.3",
            "Chibi · Sprint|lf=85 lk=100 mf=-40 mk=45 af=-65 ae=85 bf=70 be=95 sl=24 hp=-14 up=0.5",
            "Chibi · Marche|lf=22 lk=6 mf=-16 mk=20 af=-16 ae=14 bf=22 be=26 st=-5 la=2 ma=2",
            "Chibi · Saut|lf=45 lk=70 mf=25 mk=55 aa=150 ba=150 ae=10 be=10 hp=-12 la=10 ma=10 up=1.5",
            "Chibi · Saut de joie|lf=30 lk=50 mf=30 mk=50 aa=160 ba=160 ae=5 be=5 hp=-18 up=1.2",
            "Chibi · Assis sur chaise|lf=90 lk=90 la=6 ma=6 af=28 aa=10 ae=12 bf=28 ba=10 be=12",
            "Chibi · Assis jambes tendues|gm=0 lf=88 lk=3 mf=88 mk=3 la=8 ma=8 lp=70 mp=70 af=-30 aa=14 ae=6 bf=-30 ba=14 be=6",
            "Chibi · Assis en tailleur|gm=0 lf=80 la=50 lk=130 mf=80 ma=50 mk=130 af=30 aa=15 ae=70 bf=30 ba=15 be=70 sl=8",
            "Chibi · À genoux|gm=0 lf=4 lk=95 mf=4 mk=95 af=10 aa=10 ae=15 bf=10 ba=10 be=15 la=4 ma=4",
            "Chibi · Accroupi|lf=112 lk=140 la=20 ma=20 sl=18 af=45 aa=12 ae=60 bf=45 ba=12 be=60 hp=-12",
            "Chibi · Allongé sur le dos|gm=0 pp=-90 aa=14 ba=14 ae=6 be=6 la=6 ma=6 lp=60 mp=60",
            "Chibi · Allongé sur le ventre|gm=0 pp=90 hy=70 aa=14 ba=14 ae=6 be=6 la=6 ma=6",
            "Chibi · Dort sur le côté|gm=0 pr=90 lf=35 lk=75 mf=55 mk=100 aa=170 ae=15 bf=45 ba=10 be=75",
            "Chibi · Timide|sl=10 hp=14 af=40 aa=5 at=-70 ae=120 bf=40 ba=5 bt=70 be=120 la=-4 ma=-4",
            "Chibi · Triste|sl=22 hp=22 aa=8 ba=8 ae=8 be=8 la=4 ma=4",
            "Chibi · En colère|sl=6 hp=8 aa=30 ae=60 at=-65 ba=30 be=60 bt=65 la=12 ma=12",
            "Chibi · Surpris|sl=-10 hp=-10 aa=70 ae=40 ba=70 be=40 la=8 ma=8 up=0.3",
            "Chibi · Pleure|sl=14 hp=18 af=75 aa=15 ae=125 bf=75 ba=15 be=125",
            "Chibi · Rit|sl=-6 hp=-16 af=50 aa=20 ae=110 bf=50 ba=20 be=110 la=8 ma=8",
            "Chibi · Pointe du doigt|py=-12 af=90 aa=0 ae=0 ba=8 be=12 hy=12 sl=3",
            "Chibi · Réfléchit|af=70 aa=12 ae=140 bf=20 ba=5 bt=70 be=100 hp=14 hy=8 sl=6",
            "Chibi · Danse|pr=6 sb=-8 st=10 hy=15 ht=8 hp=-6 aa=140 ae=15 ba=72 be=22 la=3 ma=16 mf=18 mk=24",
            "Chibi · Poing en l'air|aa=150 ae=10 ba=10 be=14 hp=-14 la=8 ma=8",
            "Chibi · Garde|py=-35 st=14 sl=8 hp=10 la=10 lf=14 lk=16 mf=-16 mk=16 ma=12 af=48 aa=15 ae=112 bf=62 ba=10 be=122",
            "Chibi · Coup de poing|py=-30 st=-28 sl=12 hp=8 lf=22 lk=28 la=8 mf=-28 mk=16 ma=10 af=88 aa=0 ae=4 bf=50 ba=12 be=125",
            "Chibi · Coup de pied|lf=88 lk=12 lp=40 mf=0 mk=6 sl=-18 aa=62 ae=18 ba=50 be=25 af=20 hp=4",
            "Chibi · Parade|py=-30 st=10 sl=6 la=10 ma=12 lf=14 lk=16 mf=-16 mk=16 af=40 aa=60 ae=130 at=-60 bf=70 ba=10 be=125",
            "Chibi · Esquive|sl=-22 lf=20 lk=20 mf=-14 mk=24 la=10 ma=14 af=60 aa=12 ae=118 bf=65 ba=10 be=120 hp=8",
            "Chibi · Frappe d'épée|py=-35 st=-15 sl=-4 lf=24 lk=30 mf=-20 mk=22 la=10 ma=12 af=165 aa=15 ae=40 bf=150 ba=20 be=60 hp=-8",
            "Chibi · Estoc|py=-50 st=-20 sl=14 hp=6 lf=58 lk=80 mf=-35 mk=22 mp=-45 la=8 ma=10 af=90 aa=0 ae=3 bf=-10 ba=40 be=80",
            "Chibi · Tir à l'arc|py=-85 st=30 la=12 ma=12 sl=2 af=90 aa=0 ae=2 bf=70 ba=10 be=150 bt=60 hy=-70",
            "Chibi · Lancer|py=-50 st=26 sl=10 hp=6 af=-12 aa=88 at=80 ae=90 bf=82 ba=18 be=6 mf=32 mk=26 lf=-12 lk=16 la=8 ma=10",
            "Chibi · Pose de mode|py=-18 pr=6 sb=-5 la=5 ma=14 mf=10 mk=16 aa=32 ae=62 at=-65 ba=8 be=14 hy=12 ht=7 hp=-3",
            "Chibi · Mains sur les hanches|aa=30 ae=60 at=-65 ba=30 be=60 bt=65 la=6 ma=6 sl=-2",
            "Chibi · Bras croisés|af=28 aa=5 at=-80 ae=115 bf=28 ba=5 bt=80 be=115 la=5 ma=5 hp=3",
            "Chibi · Victoire|aa=150 ae=10 ba=150 be=10 hp=-22 sl=-8 la=11 ma=11",
            "Chibi · Chute en arrière|gm=0 pp=-70 lf=30 lk=40 mf=10 mk=20 la=20 ma=24 af=-20 aa=60 ae=20 bf=-10 ba=70 be=30 hp=14",
            "Chibi · Roulade|gm=2 sl=90 lf=100 lk=120 mf=100 mk=120 la=6 ma=6 af=60 aa=10 ae=100 bf=60 ba=10 be=100 hp=-50",
            "Chibi · Vole|pp=70 aa=40 ae=5 ba=40 be=5 lf=-15 mf=-15 la=6 ma=6 up=1.5",
            "Chibi · Câlin|af=80 aa=40 ae=40 bf=80 ba=40 be=40 hp=-4",
            "Chibi · Salut militaire|aa=75 at=90 ae=130 ba=8 be=10 hp=-4",
            "Chibi · Court bras écartés|lf=60 lk=90 mf=-25 mk=60 aa=80 ba=80 ae=0 be=0 sl=14 up=0.3",
            "Chibi · Regard par-dessus l'épaule|st=34 hy=-70 ht=-4 pr=3 la=3 ma=8 mf=8 mk=10 aa=12 ae=18 ba=10 be=20",
            "Chibi · Fait coucou|aa=120 ae=20 ba=8 be=10 hy=10 ht=-6 la=5 ma=5",
            "Chibi · Penché en avant|sl=100 hp=-35 af=102 aa=8 ae=5 bf=102 ba=8 be=5 lk=6 mk=6"
    };

    static {
        String[] hsfx = {"", " · miroir", " · torsion", " · miroir + torsion"};
        for (String row : CHIBI) {
            int bar = row.indexOf('|');
            String name = row.substring(0, bar);
            float[] q0 = parse(row.substring(bar + 1));
            for (int v = 0; v < 4; v++) {
                float[] q = q0.clone();
                if (v == 1 || v == 3) {
                    mirror(q);
                }
                if (v >= 2) {
                    q[4] += 20;
                    q[0] -= 12;
                }
                float[] qc = java.util.Arrays.copyOf(q, N + 1);
                qc[N] = 1f;
                POSES.add(qc);
                NAMES.add(name + hsfx[v]);
            }
        }
    }

    private static float cl(float v, float lo, float hi) {
        return Math.max(lo, Math.min(hi, v));
    }

    private static float[] parse(String s) {
        float[] q = new float[N];
        q[10] = 8;
        q[12] = 10;
        q[14] = 8;
        q[16] = 10;
        q[18] = 3;
        q[23] = 3;
        q[27] = 1;
        for (String t : s.trim().split("\\s+")) {
            int e = t.indexOf('=');
            if (e < 0) {
                continue;
            }
            String k = t.substring(0, e);
            float v = Float.parseFloat(t.substring(e + 1));
            for (int i = 0; i < N; i++) {
                if (KEYS[i].equals(k)) {
                    q[i] = v;
                }
            }
        }
        return q;
    }

    private static void mirror(float[] q) {
        for (int i = 0; i < 4; i++) {
            float t = q[9 + i];
            q[9 + i] = q[13 + i];
            q[13 + i] = t;
        }
        for (int i = 0; i < 5; i++) {
            float t = q[17 + i];
            q[17 + i] = q[22 + i];
            q[22 + i] = t;
        }
        int[] neg = {0, 2, 4, 5, 7, 8, 11, 15, 19, 24};
        for (int i : neg) {
            q[i] = -q[i];
        }
    }

    // ---------------- Maths 3D ----------------

    private static float[] rx(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[]{1, 0, 0, 0, c, -s, 0, s, c};
    }

    private static float[] ry(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[]{c, 0, s, 0, 1, 0, -s, 0, c};
    }

    private static float[] rz(float a) {
        float c = (float) Math.cos(a), s = (float) Math.sin(a);
        return new float[]{c, -s, 0, s, c, 0, 0, 0, 1};
    }

    private static float[] mul(float[] a, float[] b) {
        float[] r = new float[9];
        for (int i = 0; i < 3; i++) {
            for (int j = 0; j < 3; j++) {
                r[i * 3 + j] = a[i * 3] * b[j] + a[i * 3 + 1] * b[3 + j] + a[i * 3 + 2] * b[6 + j];
            }
        }
        return r;
    }

    private static float[] mv(float[] m, float x, float y, float z) {
        return new float[]{m[0] * x + m[1] * y + m[2] * z,
                m[3] * x + m[4] * y + m[5] * z,
                m[6] * x + m[7] * y + m[8] * z};
    }

    private static float[] add(float[] a, float[] b) {
        return new float[]{a[0] + b[0], a[1] + b[1], a[2] + b[2]};
    }

    private static float[] cross(float[] a, float[] b) {
        return new float[]{a[1] * b[2] - a[2] * b[1],
                a[2] * b[0] - a[0] * b[2],
                a[0] * b[1] - a[1] * b[0]};
    }

    private static float[] sc(float[] a, float k) {
        return new float[]{a[0] * k, a[1] * k, a[2] * k};
    }

    // ---------------- Corps ----------------

    private static final class Prim {
        boolean cap;
        int grp; // 0 corps, 1 pied, 2 bras, 3 visage
        float[] c, e, ax;
        int seg; // morceau du corps : un seul contour par morceau
        float[][] pts; // trait anatomique (c = point de référence pour le cacher de dos)
        float r0, r1;
        float z, x0, y0, x1, y1, A, B, D, R0, R1;
    }

    private static Prim ell(float[] c, float[] a1, float[] a2, float[] a3, int grp) {
        Prim p = new Prim();
        p.grp = grp;
        p.c = c.clone();
        p.ax = new float[]{a1[0], a1[1], a1[2], a2[0], a2[1], a2[2], a3[0], a3[1], a3[2]};
        return p;
    }

    private static Prim cap(float[] p0, float[] p1, float r0, float r1, int grp) {
        Prim p = new Prim();
        p.cap = true;
        p.grp = grp;
        p.c = p0.clone();
        p.e = p1.clone();
        p.r0 = r0;
        p.r1 = r1;
        return p;
    }

    private static void seg(List<Prim> L, int from, int id) {
        for (int i = from; i < L.size(); i++) {
            L.get(i).seg = id;
        }
    }

    /** Trait passant par les points (x,y,z) du repère m centré en o. */
    private static void trait(List<Prim> L, int seg, float[] o, float[] m, float[] ref,
                              float... xyz) {
        Prim p = new Prim();
        p.seg = seg;
        p.c = ref;
        p.pts = new float[xyz.length / 3][];
        for (int i = 0; i < p.pts.length; i++) {
            p.pts[i] = add(o, mv(m, xyz[i * 3], xyz[i * 3 + 1], xyz[i * 3 + 2]));
        }
        L.add(p);
    }

    private static List<Prim> build(float[] q) {
        List<Prim> L = new ArrayList<>();
        float[] P = mul(ry(q[0] * DEG), mul(rx(q[1] * DEG), rz(q[2] * DEG)));
        float[] root = {0, 4.15f, 0};
        float ck = q.length > 29 ? q[29] : 0f; float tr = 1f - 0.4f * ck; float hs = 1f + 1.0f * ck; float lm = 1f - 0.5f * ck;
        float[] half = mul(rx(q[3] * DEG * 0.5f),
                mul(ry(q[4] * DEG * 0.5f), rz(q[5] * DEG * 0.5f)));
        float[] T1 = mul(P, half);
        float[] T2 = mul(T1, half);
        float[] waist = add(root, mv(T1, 0, 1.0f * tr, 0));
        float[] S = add(waist, mv(T2, 0, 1.3f * tr, 0));

        // Bassin (volume carre) puis taille qui se tord
        L.add(ell(add(root, mv(T1, 0, .12f, 0)),
                mv(T1, q.length > 30 ? .63f : .58f, 0, 0), mv(T1, 0, .40f, 0), mv(T1, 0, 0, .36f), 0));
        L.add(cap(add(root, mv(T1, 0, .38f, 0)), add(waist, mv(T2, 0, -.06f, 0)),
                q.length > 30 ? .32f : .44f, q.length > 30 ? .31f : .45f, 0));
        // Dorsaux (torse en V)
        if (ck == 0f) {
            float[] haut = add(waist, mv(T2, 0, .86f, 0));
            for (int s = -1; s <= 1; s += 2) {
                L.add(cap(add(haut, mv(T2, s * .50f, .08f, -.06f)),
                        add(waist, mv(T2, s * .24f, .10f, -.04f)), q.length > 30 ? .12f : .30f, .18f, 0));
            }
        }
        // Fessiers
        for (int s = -1; s <= 1; s += 2) {
            L.add(ell(add(root, mv(T1, s * .27f, -.02f, -.17f)),
                    mv(T1, .31f, 0, 0), mv(T1, 0, .34f, 0), mv(T1, 0, 0, .27f), 0));
        }
        // Cage thoracique en oeuf : etroite en bas, large aux epaules
        L.add(ell(add(waist, mv(T2, 0, .28f, 0)),
                mv(T2, q.length > 30 ? .44f : .55f, 0, 0), mv(T2, 0, .40f, 0), mv(T2, 0, 0, .41f), 0));
        L.add(ell(add(waist, mv(T2, 0, .86f, 0)),
                mv(T2, q.length > 30 ? .55f : .70f, 0, 0), mv(T2, 0, .42f, 0), mv(T2, 0, 0, .44f), 0));

        if (ck == 0f) {
            float[] chest = add(waist, mv(T2, 0, .86f, 0));
            float[] belly = add(root, mv(T1, 0, .70f, 0));
            for (int s = -1; s <= 1; s += 2) {
                // pectoraux, clavicules, obliques, omoplates
                if (q.length <= 30) trait(L, 0, chest, T2, chest, s * .03f, .26f, .46f, s * .03f, -.14f, .48f,
                        s * .16f, -.23f, .49f, s * .36f, -.21f, .44f, s * .54f, -.08f, .34f,
                        s * .64f, .12f, .24f);
                trait(L, 0, S, T2, chest, s * .07f, -.10f, .36f, s * .32f, -.07f, .38f,
                        s * .62f, -.02f, .24f);
                trait(L, 0, belly, T1, belly, s * .36f, .30f, .28f, s * .31f, .02f, .34f,
                        s * .24f, -.24f, .36f, s * .08f, -.46f, .38f);
                trait(L, 0, chest, T2, chest, s * .14f, .16f, -.45f, s * .44f, .02f, -.40f,
                        s * .24f, -.24f, -.44f);
            }
            // ligne blanche, abdominaux, nombril, colonne, pli des fesses
            trait(L, 0, belly, T1, belly, 0, .60f, .45f, 0, .34f, .46f, 0, .06f, .46f);
            for (int k = 0; k < 3; k++) {
                float y = .46f - k * .21f;
                trait(L, 0, belly, T1, belly, -.21f, y, .42f, -.04f, y + .035f, .47f);
                trait(L, 0, belly, T1, belly, .04f, y + .035f, .47f, .21f, y, .42f);
            }
            trait(L, 0, belly, T1, belly, 0, -.12f, .47f, 0, -.17f, .47f);
            trait(L, 0, chest, T2, chest, 0, .30f, -.46f, 0, -.10f, -.47f, 0, -.60f, -.42f);
            trait(L, 0, root, T1, root, 0, .26f, -.42f, 0, -.04f, -.46f, 0, -.28f, -.40f);
        }
        int torse = L.size();

        float[] H = mul(T2, mul(rx(q[6] * DEG), mul(ry(q[7] * DEG), rz(q[8] * DEG))));
        float[] nb = add(S, mv(T2, 0, .1f, 0));
        float[] hc = add(nb, mv(H, 0, .80f * hs, 0));
        L.add(cap(add(S, mv(T2, 0, -.02f, 0)), add(nb, mv(H, 0, .45f * hs, 0)), .25f, .18f, 0));
        L.add(ell(hc, mv(H, .38f * hs, 0, 0), mv(H, 0, .5f * hs, 0), mv(H, 0, 0, .45f * hs), 0));
        L.add(cap(add(hc, mv(H, 0, -.06f * hs, .06f * hs)),
                add(hc, mv(H, 0, -.40f * hs, .20f * hs)), .33f * hs, .14f * hs, 0));
        L.add(ell(add(hc, mv(H, 0, -.08f * hs, .46f * hs)),
                mv(H, .07f, 0, 0), mv(H, 0, .1f, 0), mv(H, 0, 0, .07f), 3));
        seg(L, torse + 1, 1); // tête (le cou reste avec le tronc)
        // repères du visage
        trait(L, 1, hc, H, hc, 0, .48f * hs, .14f * hs, 0, .30f * hs, .37f * hs,
                0, .02f * hs, .46f * hs, 0, -.27f * hs, .39f * hs, 0, -.47f * hs, .16f * hs);
        trait(L, 1, hc, H, hc, -.37f * hs, -.02f * hs, .10f * hs, -.24f * hs, -.04f * hs,
                .36f * hs, 0, -.05f * hs, .46f * hs, .24f * hs, -.04f * hs, .36f * hs,
                .37f * hs, -.02f * hs, .10f * hs);

        for (int s = 1; s >= -1; s -= 2) {
            int b = s > 0 ? 9 : 13;
            float[] sh = add(S, mv(T2, s * (q.length > 30 ? .72f : .88f), -.10f, 0));
            float[] Mu = mul(T2, mul(rz(s * q[b + 1] * DEG),
                    mul(rx(-q[b] * DEG), ry(q[b + 2] * DEG))));
            float[] el = add(sh, mv(Mu, 0, -1.45f * lm, 0));
            float[] Mf = mul(Mu, rx(-q[b + 3] * DEG));
            float[] wr = add(el, mv(Mf, 0, -1.2f * lm, 0));

            int bras = 10 + (s > 0 ? 0 : 20);
            int debut = L.size();
            // Trapeze, epaule (deltoide), bras, biceps, coude, avant-bras, poignet
            L.add(cap(add(S, mv(T2, s * .08f, .30f, -.04f)), add(sh, mv(T2, -s * .12f, .10f, -.02f)),
                    .12f, .19f, 0));
            L.add(ell(sh, mv(Mu, .37f, 0, 0), mv(Mu, 0, .42f, 0), mv(Mu, 0, 0, .36f), 2));
            L.add(cap(sh, el, .25f, .16f, 2));
            L.add(ell(add(sh, mv(Mu, 0, -.62f, 0)),
                    mv(Mu, .23f, 0, 0), mv(Mu, 0, .46f, 0), mv(Mu, 0, 0, .25f), 2));
            L.add(cap(el, el, .155f, .155f, 2));
            seg(L, debut + 1, bras); // le trapèze reste avec le tronc
            debut = L.size();
            L.add(cap(el, wr, .18f, .105f, 2));
            L.add(cap(wr, wr, .10f, .10f, 2));
            if (ck == 0f) {
                L.add(ell(add(el, mv(Mf, 0, -.34f, 0)),
                        mv(Mf, .23f, 0, 0), mv(Mf, 0, .43f, 0), mv(Mf, 0, 0, .20f), 2));
            }
            seg(L, debut, bras + 1);
            if (ck == 0f) {
                float[] mb = add(sh, mv(Mu, 0, -.62f, 0));
                trait(L, bras, sh, Mu, sh, -.26f, -.10f, .17f, -.04f, -.42f, .26f,
                        .20f, -.20f, .24f);
                trait(L, bras, mb, Mu, mb, -.12f, .10f, .15f, 0, -.34f, .19f, .12f, .06f, .15f);
                trait(L, bras + 1, el, Mf, add(el, mv(Mf, 0, -.3f, 0)),
                        s * .10f, -.08f, .14f, 0, -.50f, .17f, -s * .06f, -.88f, .10f);
            }
            debut = L.size();

            // Main : paume aplatie, 4 doigts de 3 phalanges, pouce de 2
            float[] down = mv(Mf, 0, -1, 0);
            float[] sidev = mv(Mf, 1, 0, 0);
            float[] fwd = mv(Mf, 0, 0, 1);
            float[] inw = sc(sidev, -s);
            L.add(ell(add(wr, mv(Mf, 0, -.40f, 0)),
                    mv(Mf, .17f, 0, 0), mv(Mf, 0, .21f, 0), mv(Mf, 0, 0, .075f), 2));
            seg(L, debut, bras + 2);
            float[] fl = {.135f, .095f, .075f};
            float[] fr = {.045f, .038f, .032f, .026f};
            float[] fc = {.16f, .30f, .44f};
            for (int f = 0; f < 4; f++) {
                float[] pt = add(wr, mv(Mf, -.12f + f * .08f, -.60f, .01f));
                int doigt = L.size();
                for (int k = 0; k < 3; k++) {
                    float[] d = add(down, sc(inw, fc[k]));
                    float n = (float) Math.sqrt(d[0] * d[0] + d[1] * d[1] + d[2] * d[2]);
                    d = sc(d, 1f / Math.max(n, 1e-4f));
                    float[] p2 = add(pt, sc(d, fl[k]));
                    L.add(cap(pt, p2, fr[k], fr[k + 1], 2));
                    pt = p2;
                }
                seg(L, doigt, bras + 3 + f);
            }
            float[] tb = add(add(wr, mv(Mf, s * .02f, -.26f, 0)), sc(fwd, .06f));
            float[] td = add(add(down, sc(fwd, .85f)), sc(inw, .20f));
            float n = (float) Math.sqrt(td[0] * td[0] + td[1] * td[1] + td[2] * td[2]);
            td = sc(td, 1f / Math.max(n, 1e-4f));
            float[] tm = add(tb, sc(td, .12f));
            int pouce = L.size();
            L.add(cap(tb, tm, .042f, .036f, 2));
            L.add(cap(tm, add(tm, sc(add(td, sc(fwd, .35f)), .09f)), .036f, .030f, 2));
            seg(L, pouce, bras + 7);
            if (s > 0 && q.length > 31 && q[31] > 0) { int e = L.size(); float[] m = add(wr, sc(down, .4f)); L.add(cap(add(m, sc(fwd, -.5f)), add(m, sc(fwd, 2.6f)), .05f, .015f, 2)); seg(L, e, 90); }
        }

        for (int s = 1; s >= -1; s -= 2) {
            int b = s > 0 ? 17 : 22;
            float[] hip = add(root, mv(P, s * (q.length > 30 ? .45f : .42f), -.15f, 0));
            float[] Mt = mul(P, mul(rx(-q[b] * DEG),
                    mul(rz(s * q[b + 1] * DEG), ry(q[b + 2] * DEG))));
            float[] kn = add(hip, mv(Mt, 0, -2.05f * lm, 0));
            float[] Ms = mul(Mt, rx(q[b + 3] * DEG));
            float[] an = add(kn, mv(Ms, 0, -1.7f * lm, 0));
            float[] dsh = mv(Ms, 0, -1, 0);
            float[] fw = mv(Ms, 0, 0, 1);
            float yaw;
            if (Math.hypot(fw[0], fw[2]) > .3) {
                yaw = (float) Math.atan2(fw[0], fw[2]);
            } else if (Math.hypot(dsh[0], dsh[2]) > .3) {
                yaw = (float) Math.atan2(dsh[0], dsh[2]);
            } else {
                yaw = q[0] * DEG;
            }
            float[] fd = mv(ry(yaw), mv(rx(-q[b + 4] * DEG), 0, 0, 1)[0],
                    mv(rx(-q[b + 4] * DEG), 0, 0, 1)[1], mv(rx(-q[b + 4] * DEG), 0, 0, 1)[2]);
            float[] side = mv(ry(yaw), 1, 0, 0);
            float[] upv = cross(fd, side);
            // Cuisse, quadriceps, genou, tibia, mollet, cheville
            int jambe = 50 + (s > 0 ? 0 : 10);
            int debut = L.size();
            L.add(cap(hip, kn, .41f, .23f, 0));
            L.add(ell(add(add(hip, mv(Mt, 0, -.60f, 0)), mv(Mt, 0, 0, .04f)),
                    mv(Mt, .36f, 0, 0), mv(Mt, 0, .72f, 0), mv(Mt, 0, 0, .34f), 0));
            L.add(cap(kn, kn, .20f, .20f, 0));
            seg(L, debut, jambe);
            debut = L.size();
            L.add(cap(kn, an, .22f, .115f, 0));
            L.add(ell(add(add(kn, mv(Ms, 0, -.45f, 0)), mv(Ms, 0, 0, -.06f)),
                    mv(Ms, .27f, 0, 0), mv(Ms, 0, .52f, 0), mv(Ms, 0, 0, .25f), 0));
            L.add(cap(an, an, .12f, .12f, 0));
            seg(L, debut, jambe + 1);
            if (ck == 0f) {
                float[] mc = add(hip, mv(Mt, 0, -.9f, 0));
                trait(L, jambe, hip, Mt, mc, s * .24f, -.20f, .24f, s * .02f, -1.05f, .28f,
                        -s * .12f, -1.75f, .21f);
                trait(L, jambe, hip, Mt, mc, -s * .28f, -.30f, .20f, -s * .12f, -.90f, .27f,
                        -s * .15f, -1.55f, .22f);
                trait(L, jambe + 1, kn, Ms, kn, -.11f, .08f, .19f, -.08f, -.14f, .20f,
                        .08f, -.14f, .20f, .11f, .08f, .19f);
                float[] mt = add(kn, mv(Ms, 0, -.8f, 0));
                trait(L, jambe + 1, kn, Ms, mt, s * .04f, -.25f, .21f, 0, -.90f, .18f,
                        -s * .02f, -1.45f, .14f);
                trait(L, jambe + 1, kn, Ms, mt, -.14f, -.30f, -.17f, 0, -.80f, -.20f,
                        .14f, -.30f, -.17f);
            }
            debut = L.size();
            // Pied : talon, cou-de-pied, orteils
            L.add(ell(add(add(an, sc(fd, -.10f)), new float[]{0, -.13f, 0}),
                    sc(fd, .24f), sc(upv, .15f), sc(side, .15f), 1));
            L.add(cap(add(an, new float[]{0, -.10f, 0}),
                    add(add(an, sc(fd, .40f)), new float[]{0, -.16f, 0}),
                    .16f, .13f, 1));
            L.add(cap(add(add(an, sc(fd, .38f)), new float[]{0, -.19f, 0}),
                    add(add(an, sc(fd, .74f)), new float[]{0, -.20f, 0}),
                    .125f, .095f, 1));
            L.add(ell(add(add(an, sc(fd, .74f)), new float[]{0, -.20f, 0}),
                    sc(fd, .10f), sc(upv, .085f), sc(side, .10f), 1));
            seg(L, debut, jambe + 2);
        }
        if (q.length > 30) femme(L, q, waist, T2);
        return L;
    }

    // ---------------- Mannequins femme : 20 poses x 5 poitrines = 100 ----------------
    private static final String[] FEMMES = {
        "Naturelle|pr=-6 sb=5 la=4 ma=12 mf=10 mk=16 aa=14 ae=12 ba=20 be=18",
        "Sabre à l'épaule|arme pr=5 sb=-4 la=14 ma=14 af=20 aa=45 ae=140 ba=14 be=12",
        "Sabre baissé|arme pr=-6 sb=5 la=12 ma=16 aa=25 ae=15 ba=45 be=10 hy=15",
        "Défilé|pr=8 sb=-7 lf=18 la=-6 lk=8 mf=-8 mk=12 ma=-4 ba=35 be=30 aa=95 at=80 ae=130",
        "Bâton en diagonale|arme py=-15 pr=8 aa=130 ae=15 af=20 ba=30 be=20 lf=80 lk=105 ma=2",
        "Main tendue|af=100 aa=10 ae=10 ba=50 be=30 st=-25 lf=25 lk=20 mf=-20 mk=25 hp=10",
        "Frappe sautée|arme up=1.2 st=40 py=30 af=100 ae=120 bf=110 be=100 lf=95 lk=130 mf=-15 mk=70",
        "Saut ramassé|up=1.4 lf=80 la=25 lk=130 mf=30 mk=130 aa=140 ae=70 ba=70 be=30 sl=8 hy=15",
        "Garde au sabre|arme py=-30 af=60 ae=60 bf=55 be=80 lf=30 lk=35 mf=-25 mk=20 la=12 ma=14",
        "Sabre levé|arme af=160 ae=40 bf=155 be=55 sl=-8 lf=25 lk=20 mf=-20 mk=15 la=8 ma=8",
        "Estocade|arme sl=20 af=90 ae=5 bf=-40 be=20 lf=75 lk=85 mf=-45 mk=10 hp=-15",
        "Parade basse|arme py=40 sl=25 af=45 ae=50 ba=60 be=40 lf=70 lk=95 mf=-20 mk=40 la=20 ma=25",
        "Élan de côté|arme st=55 sl=10 af=60 aa=60 ae=60 bf=70 ae=50 lf=35 lk=45 mf=-30 mk=25",
        "Coup de pied aérien|up=1 pr=40 sb=20 lf=20 la=85 ma=10 mf=60 mk=130 aa=120 ba=80 ae=30 be=50",
        "Bond offensif|arme up=0.6 sl=35 hp=-30 lf=85 lk=110 mf=-60 mk=35 af=-50 aa=60 bf=90 be=10",
        "Accroupie de combat|sl=30 hp=-25 lf=100 lk=130 la=30 mf=20 mk=110 ma=45 af=50 ae=40 ba=70 be=20",
        "Parade main levée|py=25 af=80 aa=30 ae=110 ba=65 be=20 lf=45 lk=70 la=20 mf=-10 mk=50 ma=25",
        "Lunettes|pr=7 sb=-6 lf=12 mk=10 la=-3 ma=6 aa=80 at=85 ae=135 ba=18 be=10 ht=8",
        "Dos tourné|py=160 st=30 hy=-55 pr=6 la=6 ma=10 mk=14 aa=20 ae=30 ba=12",
        "Assise au sol|gm=0 lf=95 lk=120 mf=70 mk=20 la=15 ma=10 af=-30 aa=25 bf=40 be=60 sl=-10"
    };
    static {
        String[] tailles = {"XS", "S", "M", "L", "XL"};
        for (String row : FEMMES) {
            int bar = row.indexOf('|');
            String data = row.substring(bar + 1);
            for (int t = 0; t < 5; t++) {
                float[] q = java.util.Arrays.copyOf(parse(data), 32);
                q[30] = t + 1;
                q[31] = data.startsWith("arme") ? 1 : 0;
                POSES.add(q);
                NAMES.add("Femme · " + row.substring(0, bar) + " · poitrine " + tailles[t]);
            }
        }
    }
    // ---------------- Femme genereuse : 10 poses x 5 = 50 ----------------
    static {
        String[] poses = {
            "De face|la=8 ma=8 aa=18 ae=8 ba=18 be=8",
            "Déhanchée|pr=-10 sb=8 la=4 ma=14 mf=12 mk=20 aa=30 ae=60 at=-65 ba=12 be=14 ht=-5",
            "De trois quarts|py=35 st=-10 pr=5 lf=10 lk=8 mf=-8 ma=8 aa=15 ae=20 ba=25 be=30",
            "De profil|py=90 sl=-5 lf=16 lk=14 mf=-10 af=-15 ae=20 bf=20 be=30",
            "Bras levés|af=165 aa=20 ae=60 bf=165 ba=20 be=60 pr=6 sb=-6 la=3 ma=12 mk=14",
            "Mains jointes devant|af=25 aa=4 ae=30 bf=25 ba=4 be=30 la=3 ma=3 hp=8 hy=12",
            "Penchée en avant|sl=45 hp=-30 lf=12 lk=14 mf=12 mk=14 la=10 ma=10 af=30 ae=15 bf=30 be=15",
            "Assise|lf=90 lk=90 la=4 ma=4 af=10 aa=20 ae=30 bf=10 ba=20 be=30 sl=-6",
            "À genoux|gm=0 lf=4 lk=95 mf=4 mk=95 la=10 ma=10 aa=20 ae=30 ba=20 be=30",
            "Sabre à la hanche|arme pr=8 sb=-6 la=12 ma=16 aa=30 ae=65 at=-65 bf=25 ba=20 be=20"
        };
        String[] tailles = {"XXL", "3XL", "4XL", "5XL", "6XL"};
        for (String row : poses) {
            int bar = row.indexOf('|');
            String data = row.substring(bar + 1);
            for (int t = 0; t < 5; t++) {
                float[] q = java.util.Arrays.copyOf(parse(data), 32);
                q[30] = t + 6;
                q[31] = data.startsWith("arme") ? 1 : 0;
                POSES.add(q);
                NAMES.add("Femme généreuse · " + row.substring(0, bar) + " · " + tailles[t]);
            }
        }
    }


    private static void femme(List<Prim> L, float[] q, float[] waist, float[] T2) {
        for (Prim p : L) {
            if (p.grp == 2 && p.seg != 90) {
                p.r0 *= .82f;
                p.r1 *= .82f;
                if (p.ax != null) {
                    for (int i = 0; i < 9; i++) p.ax[i] *= .84f;
                }
            }
        }
        float r = q[30] > 5 ? .35f + .03f * (q[30] - 5) : .17f + .045f * (q[30] - 1);
        for (Prim p : L) {
            if (q[30] > 5 && (p.seg == 50 || p.seg == 60)) {
                p.r0 *= 1.15f;
                p.r1 *= 1.1f;
                if (p.ax != null) for (int i = 0; i < 9; i++) if (i < 3 || i > 5) p.ax[i] *= 1.15f;
            }
        }
        for (int s = -1; s <= 1; s += 2) {
            int debut = L.size();
            float[] c = add(waist, mv(T2, s * Math.max(.23f, r * .95f), .76f - r * .3f, .30f + r * .4f));
            L.add(ell(c, mv(T2, r, 0, 0), mv(T2, 0, r * .95f, 0), mv(T2, 0, 0, r * .9f), 0));
            seg(L, debut, s > 0 ? 5 : 6);
        }
    }


    private static void capShape(Canvas cv, Paint p, float x0, float y0,
                                 float x1, float y1, float r0, float r1) {
        cv.drawCircle(x0, y0, r0, p);
        cv.drawCircle(x1, y1, r1, p);
        float dx = x1 - x0, dy = y1 - y0;
        float len = (float) Math.hypot(dx, dy);
        if (len < 0.5f) {
            return;
        }
        float nx = -dy / len, ny = dx / len;
        Path pa = new Path();
        pa.moveTo(x0 + nx * r0, y0 + ny * r0);
        pa.lineTo(x1 + nx * r1, y1 + ny * r1);
        pa.lineTo(x1 - nx * r1, y1 - ny * r1);
        pa.lineTo(x0 - nx * r0, y0 - ny * r0);
        pa.close();
        cv.drawPath(pa, p);
    }

    static void draw(Canvas cv, int w, int h, float[] q, float yaw, float pitch,
                     int sizePct, int offX, int offY) {
        List<Prim> L = build(q);

        int gm = Math.round(q[27]);
        float minY = 1e9f;
        for (Prim p : L) {
            if (p.grp == 3 || p.pts != null) {
                continue;
            }
            if (gm == 1 && p.grp != 1) {
                continue;
            }
            if (gm == 0 && p.grp == 2) {
                continue;
            }
            float lo;
            if (p.cap) {
                lo = Math.min(p.c[1] - p.r0, p.e[1] - p.r1);
            } else {
                lo = p.c[1] - (float) Math.sqrt(p.ax[1] * p.ax[1] + p.ax[4] * p.ax[4]
                        + p.ax[7] * p.ax[7]);
            }
            if (lo < minY) {
                minY = lo;
            }
        }
        float sh = -minY + q[28];

        float[] C = mul(rx(pitch * DEG), ry(yaw * DEG));
        final float D = 28f;
        float bx0 = 1e9f, bx1 = -1e9f, by0 = 1e9f, by1 = -1e9f;
        for (Prim p : L) {
            if (p.pts != null) {
                continue;
            }
            if (p.cap) {
                float[] a = mv(C, p.c[0], p.c[1] + sh - 4f, p.c[2]);
                float[] b = mv(C, p.e[0], p.e[1] + sh - 4f, p.e[2]);
                float sa = D / (D - a[2]), sb = D / (D - b[2]);
                p.x0 = a[0] * sa;
                p.y0 = a[1] * sa;
                p.x1 = b[0] * sb;
                p.y1 = b[1] * sb;
                p.R0 = p.r0 * sa;
                p.R1 = p.r1 * sb;
                p.z = (a[2] + b[2]) / 2f;
                bx0 = Math.min(bx0, Math.min(p.x0 - p.R0, p.x1 - p.R1));
                bx1 = Math.max(bx1, Math.max(p.x0 + p.R0, p.x1 + p.R1));
                by0 = Math.min(by0, Math.min(p.y0 - p.R0, p.y1 - p.R1));
                by1 = Math.max(by1, Math.max(p.y0 + p.R0, p.y1 + p.R1));
            } else {
                float[] a = mv(C, p.c[0], p.c[1] + sh - 4f, p.c[2]);
                float s = D / (D - a[2]);
                p.x0 = a[0] * s;
                p.y0 = a[1] * s;
                p.z = a[2];
                float sA = 0, sB = 0, sD = 0;
                for (int k = 0; k < 3; k++) {
                    float[] u = mv(C, p.ax[k * 3], p.ax[k * 3 + 1], p.ax[k * 3 + 2]);
                    float ux = u[0] * s, uy = u[1] * s;
                    sA += ux * ux;
                    sB += ux * uy;
                    sD += uy * uy;
                }
                p.A = sA;
                p.B = sB;
                p.D = sD;
                float ex = (float) Math.sqrt(sA), ey = (float) Math.sqrt(sD);
                bx0 = Math.min(bx0, p.x0 - ex);
                bx1 = Math.max(bx1, p.x0 + ex);
                by0 = Math.min(by0, p.y0 - ey);
                by1 = Math.max(by1, p.y0 + ey);
            }
        }

        float S = h * (Math.max(10, sizePct) / 100f) / 8.4f;
        float tx = w / 2f + offX / 100f * w - (bx0 + bx1) / 2f * S;
        float ty = h / 2f + offY / 100f * h + (by0 + by1) / 2f * S;

        // Regroupement par morceau, du plus loin au plus proche
        java.util.TreeMap<Integer, List<Prim>> segs = new java.util.TreeMap<>();
        for (Prim p : L) {
            List<Prim> g = segs.get(p.seg);
            if (g == null) {
                g = new ArrayList<>();
                segs.put(p.seg, g);
            }
            g.add(p);
        }
        List<List<Prim>> ordre = new ArrayList<>(segs.values());
        Collections.sort(ordre, (m, n) -> Float.compare(profondeur(m), profondeur(n)));

        Paint fill = new Paint(Paint.ANTI_ALIAS_FLAG);
        Paint line = new Paint(Paint.ANTI_ALIAS_FLAG);
        line.setColor(0xFF1E1E22);
        Paint pen = new Paint(Paint.ANTI_ALIAS_FLAG);
        pen.setColor(0xFF45454C);
        pen.setStyle(Paint.Style.STROKE);
        pen.setStrokeCap(Paint.Cap.ROUND);
        pen.setStrokeJoin(Paint.Join.ROUND);
        float ow = Math.max(1f, S * 0.028f);
        pen.setStrokeWidth(ow * 0.8f);

        for (List<Prim> g : ordre) {
            // contour, puis ombre, puis lumière décalée vers le haut à gauche
            for (Prim p : g) {
                if (p.pts == null) {
                    forme(cv, line, p, tx, ty, S, 1f, 0f, ow);
                }
            }
            fill.setColor(0xFFC9D3E3);
            for (Prim p : g) {
                if (p.pts == null) {
                    forme(cv, fill, p, tx, ty, S, 1f, 0f, 0f);
                }
            }
            fill.setColor(0xFFF8F8FA);
            for (Prim p : g) {
                if (p.pts == null && p.grp != 3) {
                    forme(cv, fill, p, tx, ty, S, .78f, .18f, 0f);
                }
            }
            for (Prim p : g) {
                if (p.pts != null) {
                    tracer(cv, pen, p, C, sh, D, tx, ty, S);
                }
            }
        }
    }

    private static float profondeur(List<Prim> g) {
        float z = 0;
        int n = 0;
        for (Prim p : g) {
            if (p.pts == null) {
                z += p.z;
                n++;
            }
        }
        return n == 0 ? 0 : z / n;
    }

    /** Dessine un volume, réduit de k et décalé de dec (en rayons) vers la lumière. */
    private static void forme(Canvas cv, Paint paint, Prim p, float tx, float ty, float S,
                              float k, float dec, float bord) {
        if (p.cap) {
            float m = (p.R0 + p.R1) / 2f * S * dec;
            capShape(cv, paint, tx + p.x0 * S - m, ty - p.y0 * S - m,
                    tx + p.x1 * S - m, ty - p.y1 * S - m,
                    p.R0 * S * k + bord, p.R1 * S * k + bord);
            return;
        }
        float A = p.A * S * S, B = -p.B * S * S, Dd = p.D * S * S;
        double mean = (A + Dd) / 2.0, diff = (A - Dd) / 2.0;
        double rad = Math.sqrt(diff * diff + B * B);
        float r1 = (float) Math.sqrt(Math.max(mean + rad, 0.25));
        float r2 = (float) Math.sqrt(Math.max(mean - rad, 0.25));
        float m = (r1 + r2) / 2f * dec;
        cv.save();
        cv.translate(tx + p.x0 * S - m, ty - p.y0 * S - m);
        cv.rotate((float) Math.toDegrees(0.5 * Math.atan2(2.0 * B, A - Dd)));
        cv.drawOval(new RectF(-r1 * k - bord, -r2 * k - bord, r1 * k + bord, r2 * k + bord), paint);
        cv.restore();
    }

    /** Trait anatomique lissé ; les parties tournées vers l'arrière sont cachées. */
    private static void tracer(Canvas cv, Paint pen, Prim p, float[] C, float sh, float D,
                               float tx, float ty, float S) {
        float ref = mv(C, p.c[0], p.c[1] + sh - 4f, p.c[2])[2];
        Path pa = new Path();
        boolean ouvert = false;
        float px = 0, py = 0;
        for (float[] v : p.pts) {
            float[] a = mv(C, v[0], v[1] + sh - 4f, v[2]);
            if (a[2] <= ref + .06f) {
                if (ouvert) {
                    pa.lineTo(px, py);
                }
                ouvert = false;
                continue;
            }
            float f = D / (D - a[2]);
            float x = tx + a[0] * f * S, y = ty - a[1] * f * S;
            if (ouvert) {
                pa.quadTo(px, py, (px + x) / 2f, (py + y) / 2f);
            } else {
                pa.moveTo(x, y);
                ouvert = true;
            }
            px = x;
            py = y;
        }
        if (ouvert) {
            pa.lineTo(px, py);
        }
        cv.drawPath(pa, pen);
    }

    // ---------------- Fenêtre ----------------

    private static int sPose = 0, sYaw = 35, sPitch = 0, sSize = 70, sOx = 0, sOy = 0;

    private interface IntCb {
        void on(int v);
    }

    private static SeekBar seek(Activity a, LinearLayout root, final String label,
                                final String unit, int max, int init, final int shift,
                                final IntCb cb) {
        final TextView t = new TextView(a);
        t.setTextColor(0xFFFFFFFF);
        t.setText(label + " : " + (init - shift) + unit);
        root.addView(t);
        SeekBar s = new SeekBar(a);
        s.setMax(max);
        s.setProgress(init);
        s.setOnSeekBarChangeListener(new SeekBar.OnSeekBarChangeListener() {
            @Override
            public void onProgressChanged(SeekBar sb, int p, boolean user) {
                t.setText(label + " : " + (p - shift) + unit);
                cb.on(p - shift);
            }

            @Override
            public void onStartTrackingTouch(SeekBar sb) { }

            @Override
            public void onStopTrackingTouch(SeekBar sb) { }
        });
        root.addView(s);
        return s;
    }

    private static void showPoseGrid(final Activity a, final int pw, final int ph,
                                     final Runnable refresh) {
        final float d = a.getResources().getDisplayMetrics().density;
        final int cols = 2;
        final int cw = Math.round(a.getResources().getDisplayMetrics().widthPixels * 0.86f / cols)
                - Math.round(10 * d);
        final int chh = Math.max(1, Math.round(cw * (float) ph / pw));
        final android.util.LruCache<Integer, Bitmap> cache = new android.util.LruCache<>(14);
        final android.widget.GridView gv = new android.widget.GridView(a);
        gv.setNumColumns(cols);
        gv.setHorizontalSpacing(Math.round(6 * d));
        gv.setVerticalSpacing(Math.round(8 * d));
        gv.setPadding(Math.round(6 * d), Math.round(6 * d), Math.round(6 * d), Math.round(6 * d));
        final AlertDialog[] dlg = new AlertDialog[1];
        final java.util.ArrayList<Integer> vus = new java.util.ArrayList<>();
        for (int i = 0; i < POSES.size(); i++) vus.add(i);
        gv.setAdapter(new android.widget.BaseAdapter() {
            @Override public int getCount() { return vus.size(); }
            @Override public Object getItem(int i) { return NAMES.get(vus.get(i)); }
            @Override public long getItemId(int i) { return vus.get(i); }
            @Override public android.view.View getView(int rang, android.view.View cv,
                                                       ViewGroup parent) {
                                                       final int i = vus.get(rang);
                LinearLayout cell = new LinearLayout(a);
                cell.setOrientation(LinearLayout.VERTICAL);
                cell.setGravity(Gravity.CENTER_HORIZONTAL);
                int b = Math.round((i == sPose ? 3 : 1) * d);
                cell.setPadding(b, b, b, b);
                cell.setBackgroundColor(i == sPose ? 0xFF3B82F6 : 0xFFCCCCCC);
                ImageView iv = new ImageView(a);
                iv.setScaleType(ImageView.ScaleType.FIT_XY);
                try {
                    Bitmap bm = cache.get(i);
                    if (bm == null) {
                        bm = Bitmap.createBitmap(cw, chh, Bitmap.Config.ARGB_8888);
                        bm.eraseColor(0xFFE9E6DF);
                        draw(new Canvas(bm), cw, chh, POSES.get(i),
                                sYaw, sPitch, sSize, sOx, sOy);
                        cache.put(i, bm);
                    }
                    iv.setImageBitmap(bm);
                } catch (Throwable t) {
                    iv.setBackgroundColor(0xFFE9E6DF);
                }
                cell.addView(iv, new LinearLayout.LayoutParams(cw, chh));
                TextView tv = new TextView(a);
                tv.setText((i + 1) + " · " + NAMES.get(i));
                tv.setTextSize(11f);
                tv.setTextColor(0xFF000000);
                tv.setBackgroundColor(0xFFFFFFFF);
                tv.setGravity(Gravity.CENTER);
                tv.setMaxLines(2);
                tv.setPadding(2, 2, 2, 2);
                cell.addView(tv, new LinearLayout.LayoutParams(
                        ViewGroup.LayoutParams.MATCH_PARENT, ViewGroup.LayoutParams.WRAP_CONTENT));
                return cell;
            }
        });
        gv.setOnItemClickListener((p, v, pos, id) -> {
            sPose = (int) id;
            if (dlg[0] != null) {
                dlg[0].dismiss();
            }
            refresh.run();
        });
        dlg[0] = new AlertDialog.Builder(a)
                .setTitle("Poses (" + POSES.size() + ")")
                .setView(Recherche.poses(a, gv, NAMES, vus))
                .setNegativeButton("Fermer", null)
                .show();
        gv.setSelection(sPose);
    }

    static void show(final Activity a, final DrawingView dv) {
        final int pw = dv.importPageW();
        final int ph = dv.importPageH();
        if (pw <= 0 || ph <= 0) {
            Toast.makeText(a, "Page non prête.", Toast.LENGTH_SHORT).show();
            return;
        }
        final float d = a.getResources().getDisplayMetrics().density;
        int tw = Math.round(250 * d);
        int th = Math.round(tw * (float) ph / pw);
        int maxH = Math.round(300 * d);
        if (th > maxH) {
            th = maxH;
            tw = Math.round(th * (float) pw / ph);
        }
        final Bitmap pv = Bitmap.createBitmap(tw, th, Bitmap.Config.ARGB_8888);
        final ImageView iv = new ImageView(a);
        iv.setScaleType(ImageView.ScaleType.FIT_XY);
        final TextView tvPose = new TextView(a);
        tvPose.setGravity(Gravity.CENTER);
        tvPose.setTextSize(14f);
        tvPose.setPadding(0, Math.round(6 * d), 0, Math.round(6 * d));

        final Runnable refresh = () -> {
            pv.eraseColor(0xFFE9E6DF);
            draw(new Canvas(pv), pv.getWidth(), pv.getHeight(), POSES.get(sPose),
                    sYaw, sPitch, sSize, sOx, sOy);
            iv.setImageBitmap(pv);
            iv.invalidate();
            tvPose.setText((sPose + 1) + " / " + POSES.size() + " · " + NAMES.get(sPose));
        };

        LinearLayout root = new LinearLayout(a);
        root.setOrientation(LinearLayout.VERTICAL);
        int pad = Math.round(16 * d);
        root.setPadding(pad, pad / 2, pad, 0);

        LinearLayout.LayoutParams ip = new LinearLayout.LayoutParams(tw, th);
        ip.gravity = Gravity.CENTER_HORIZONTAL;
        root.addView(iv, ip);
        root.addView(tvPose);

        LinearLayout row = new LinearLayout(a);
        row.setOrientation(LinearLayout.HORIZONTAL);
        Button prev = new Button(a);
        prev.setText("◀");
        Button list = new Button(a);
        list.setText("Liste");
        Button next = new Button(a);
        next.setText("▶");
        LinearLayout.LayoutParams wl = new LinearLayout.LayoutParams(0,
                ViewGroup.LayoutParams.WRAP_CONTENT, 1f);
        row.addView(prev, wl);
        row.addView(list, wl);
        row.addView(next, wl);
        root.addView(row);

        prev.setOnClickListener(v -> {
            sPose = (sPose - 1 + POSES.size()) % POSES.size();
            refresh.run();
        });
        next.setOnClickListener(v -> {
            sPose = (sPose + 1) % POSES.size();
            refresh.run();
        });
        list.setOnClickListener(v -> showPoseGrid(a, pw, ph, refresh));

        final SeekBar yawBar = seek(a, root, "Rotation", "°", 360, sYaw, 0, v -> {
            sYaw = v;
            refresh.run();
        });

        LinearLayout pre = new LinearLayout(a);
        pre.setOrientation(LinearLayout.HORIZONTAL);
        String[] pn = {"Face", "¾", "Profil", "¾ dos", "Dos"};
        final int[] pa = {0, 35, 90, 145, 180};
        for (int i = 0; i < pn.length; i++) {
            Button b = new Button(a);
            b.setText(pn[i]);
            b.setAllCaps(false);
            final int val = pa[i];
            b.setOnClickListener(v -> yawBar.setProgress(val));
            pre.addView(b, wl);
        }
        root.addView(pre);

        seek(a, root, "Hauteur de vue (dessus +, dessous −)", "°", 160, sPitch + 80, 80, v -> {
            sPitch = v;
            refresh.run();
        });
        seek(a, root, "Taille", " %", 100, sSize, 0, v -> {
            sSize = v;
            refresh.run();
        });
        seek(a, root, "Position horizontale", " %", 100, sOx + 50, 50, v -> {
            sOx = v;
            refresh.run();
        });
        seek(a, root, "Position verticale", " %", 100, sOy + 50, 50, v -> {
            sOy = v;
            refresh.run();
        });

        refresh.run();

        ScrollView sv = new ScrollView(a);
        sv.addView(root);
        new AlertDialog.Builder(a)
                .setTitle("Mannequin")
                .setView(sv)
                .setNegativeButton("Fermer", null)
                .setPositiveButton("Insérer", (dd, i) -> insert(a, dv, pw, ph))
                .setNeutralButton(isAnim(a) ? "Suite d’images" : null, (dd, i) -> sequence(a))
                .show();
    }

    static void drawPoseOn(Bitmap bmp, int k) {
        draw(new Canvas(bmp), bmp.getWidth(), bmp.getHeight(), motion != null ? motion[k % motion.length] : POSES.get((sPose + k) % POSES.size()), sYaw, sPitch, sSize, sOx, sOy);
    }

    private static boolean isAnim(Activity a) {
        return a instanceof WorkspaceActivity && ((WorkspaceActivity) a).isAnimationProject();
    }

    private static float[][] motion;

    /** Poses intermédiaires en boucle entre des poses clés placées aux images "at". */
    private static float[][] motion(String[] keys, int[] at, int n, boolean ease) {
        float[][] out = new float[n][];
        for (int f = 0; f < n; f++) {
            int k = keys.length - 1;
            while (at[k] > f) {
                k--;
            }
            float[] from = parse(keys[k]);
            float[] to = parse(keys[(k + 1) % keys.length]);
            int end = k + 1 < keys.length ? at[k + 1] : n;
            float t = (f - at[k]) / (float) (end - at[k]);
            if (ease) {
                t = t * t * (3f - 2f * t);
            }
            float[] q = new float[from.length];
            for (int i = 0; i < q.length; i++) {
                q[i] = from[i] + (to[i] - from[i]) * t;
            }
            out[f] = q;
        }
        return out;
    }

    private static float[][] walk() {
        return motion(new String[]{
                "lf=28 lk=6 lp=12 mf=-20 mk=18 mp=-22 af=-22 ae=18 bf=26 be=30 st=-6 sl=3 la=2 ma=2",
                "lf=4 lk=5 mf=12 mk=62 mp=-12 af=0 ae=18 bf=2 be=22 sl=3 la=2 ma=2",
                "mf=28 mk=6 mp=12 lf=-20 lk=18 lp=-22 bf=-22 be=18 af=26 ae=30 st=6 sl=3 la=2 ma=2",
                "mf=4 mk=5 lf=12 lk=62 lp=-12 bf=0 be=18 af=2 ae=22 sl=3 la=2 ma=2"},
                new int[]{0, 3, 6, 9}, 12, false);
    }

    private static float[][] jab() {
        String guard = "py=-35 st=14 sl=10 hp=12 la=10 lf=14 lk=18 mf=-16 mk=16 ma=12 af=60 aa=12 ae=120 bf=70 ba=8 be=128";
        String load = "py=-40 st=26 sl=8 hp=14 la=10 lf=12 lk=24 mf=-18 mk=24 ma=12 af=46 aa=14 ae=130 bf=70 ba=8 be=128";
        String hit = "py=-25 st=-22 sl=10 hp=8 lf=20 lk=26 la=8 mf=-24 mk=18 ma=10 af=90 aa=0 ae=3 bf=55 ba=10 be=125";
        return motion(new String[]{guard, load, hit, hit}, new int[]{0, 3, 5, 8}, 12, true);
    }

    private static void sequence(final Activity a) {
        final String[] c = {"Marche (12 images)", "Direct de boxe (12 images)",
                "6 poses", "12 poses", "24 poses"};
        final int[] n = {6, 12, 24};
        new AlertDialog.Builder(a).setTitle("Suite d’images")
                .setItems(c, (d, w) -> {
                    motion = w == 0 ? walk() : w == 1 ? jab() : null;
                    ((WorkspaceActivity) a).addMannequinSequence(w < 2 ? 12 : n[w - 2]);
                    motion = null;
                })
                .setNegativeButton("Annuler", null).show();
    }

    static ImageImporter importer;

    private static void insert(Activity a, DrawingView dv, int pw, int ph) {
        Bitmap out = Bitmap.createBitmap(pw, ph, Bitmap.Config.ARGB_8888);
        draw(new Canvas(out), pw, ph, POSES.get(sPose), sYaw, sPitch, sSize, sOx, sOy);
        if (importer != null) {
            importer.startWithBitmap(out, "Mannequin ");
            return;
        }
        if (dv.addImageLayer("Mannequin", out)) {
            Toast.makeText(a, "Calque « Mannequin » ajouté. Reprends ton calque de dessin.",
                    Toast.LENGTH_LONG).show();
        } else {
            Toast.makeText(a, "Impossible d'ajouter le calque.", Toast.LENGTH_SHORT).show();
        }
    }
}
