(function(){
var R=Math.PI/180;
var D={
 homme:{s:.95,sh:.2,hp:.095,ch:[.175,.115],wa:[.135,.10],pv:[.165,.115],lm:1,hd:.105,bust:0},
 femme:{s:.89,sh:.17,hp:.10,ch:[.14,.095],wa:[.105,.085],pv:[.17,.12],lm:.82,hd:.098,bust:1},
 enfant:{s:.6,sh:.15,hp:.085,ch:[.15,.11],wa:[.13,.10],pv:[.15,.11],lm:.9,hd:.15,bust:0}
};
var NOM={p:'Bassin',t:'Taille',c:'Buste',n:'Cou',h:'Tête',sL:'Épaule G',eL:'Coude G',wL:'Poignet G',sR:'Épaule D',eR:'Coude D',wR:'Poignet D',hL:'Hanche G',kL:'Genou G',aL:'Cheville G',hR:'Hanche D',kR:'Genou D',aR:'Cheville D'};
var KEYS=Object.keys(NOM);
var BASE={sL:[0,0,8],sR:[0,0,-8],eL:[-8,0,0],eR:[-8,0,0]};
var POSES=[
 {n:'Debout',v:{}},
 {n:'Marche',v:{t:[4,0,0],hL:[-24,0,0],kL:[8,0,0],hR:[16,0,0],kR:[22,0,0],sL:[18,0,8],eL:[-15,0,0],sR:[-22,0,-8],eR:[-30,0,0]}},
 {n:'Course',v:{t:[22,0,0],h:[-12,0,0],hL:[-70,0,0],kL:[85,0,0],hR:[30,0,0],kR:[90,0,0],sL:[40,0,10],eL:[-95,0,0],sR:[-45,0,-10],eR:[-95,0,0]}},
 {n:'Assis',siege:1,v:{hL:[-90,0,4],hR:[-90,0,-4],kL:[90,0,0],kR:[90,0,0],sL:[-25,0,8],eL:[-70,0,0],sR:[-25,0,-8],eR:[-70,0,0]}},
 {n:'Accroupi',v:{t:[25,0,0],hL:[-105,0,12],hR:[-105,0,-12],kL:[130,0,0],kR:[130,0,0],aL:[-25,0,0],aR:[-25,0,0],sL:[-50,0,10],eL:[-40,0,0],sR:[-50,0,-10],eR:[-40,0,0]}},
 {n:'Bras levés',v:{c:[-8,0,0],h:[-10,0,0],sL:[0,0,165],eL:[0,0,0],sR:[0,0,-165],eR:[0,0,0]}},
 {n:'Saut',air:.25,v:{t:[8,0,0],hL:[-50,0,6],kL:[80,0,0],hR:[-20,0,-6],kR:[70,0,0],sL:[0,0,110],eL:[-20,0,0],sR:[0,0,-110],eR:[-20,0,0]}},
 {n:'Combat',v:{p:[0,35,0],t:[8,-20,0],h:[5,-15,0],hL:[-25,0,6],kL:[20,0,0],hR:[18,0,-8],kR:[25,0,0],sL:[-50,0,20],eL:[-110,0,0],sR:[-40,0,-10],eR:[-120,0,0]}},
 {n:'Dos au mur',mur:'derriere',v:{p:[-8,0,0],hL:[8,0,0],hR:[8,0,0],sL:[0,0,25],eL:[-30,0,0],sR:[-30,0,-10],eR:[-70,0,0]}},
 {n:'Côté au mur',mur:'gauche',v:{p:[0,0,-8],hL:[0,0,8],hR:[0,0,8],sL:[0,0,70],eL:[0,0,0],sR:[0,0,-20],eR:[-40,0,0]}},
 {n:'Pousse le mur',mur:'devant',v:{p:[10,0,0],t:[12,0,0],hL:[-6,0,0],hR:[-6,0,0],sL:[-85,0,10],eL:[0,0,0],sR:[-85,0,-10],eR:[0,0,0]}},
 {n:'Pointer',v:{t:[0,-10,0],c:[0,-8,0],h:[0,15,0],sR:[-90,0,-10],eR:[0,0,0]}},
 {n:'Réflexion',v:{h:[10,0,0],sR:[-35,0,-5],eR:[-140,0,0],sL:[-20,0,10],eL:[-100,0,0]}},
 {n:'À genoux',v:{t:[5,0,0],hL:[-90,0,0],kL:[90,0,0],hR:[0,0,0],kR:[90,0,0],sL:[-30,0,10],eL:[-60,0,0],sR:[-30,0,-10],eR:[-60,0,0]}},
 {n:'Allongé',v:{p:[-90,0,0],kL:[15,0,0],kR:[10,0,0]}}
];
var M={sex:'homme',pose:{},sel:'p',wall:'',seat:0,air:0,on:false,group:null,fig:null,jn:{},mk:null,wm:null,sm:null};
var cv=document.getElementById('c');
var chips={},S=[],tl,wallBtn,sexBtns={};

function build(sex){
 var d=D[sex],jn={},mat=new THREE.MeshStandardMaterial({color:0xdedede,roughness:.9,metalness:0});
 var G=new THREE.Group(),fig=new THREE.Group();
 function ell(par,x,y,z,rx,ry,rz){var m=new THREE.Mesh(new THREE.SphereGeometry(1,20,14),mat);m.scale.set(rx,ry,rz);m.position.set(x,y,z);m.castShadow=true;m.receiveShadow=true;par.add(m);return m}
 function ball(par,r){return ell(par,0,0,0,r,r,r)}
 function seg(par,len,rt,rm,rb){var a=[[rb*.7,-len],[rb,-.96*len],[(rm+rb)/2,-.72*len],[rm,-.4*len],[rt,-.07*len],[rt*.8,0]].map(function(p){return new THREE.Vector2(p[0],p[1])});var m=new THREE.Mesh(new THREE.LatheGeometry(a,18),mat);m.castShadow=true;m.receiveShadow=true;par.add(m);return m}
 function J(par,k,x,y,z){var o=new THREE.Object3D();o.position.set(x,y,z);par.add(o);jn[k]=o;return o}
 var lm=d.lm;
 var pel=J(fig,'p',0,.95,0);ell(pel,0,0,0,d.pv[0],.11,d.pv[1]);
 var tor=J(pel,'t',0,.06,0);ell(tor,0,.07,0,d.wa[0],.10,d.wa[1]);
 var che=J(tor,'c',0,.16,0);ell(che,0,.13,0,d.ch[0],.16,d.ch[1]);
 if(d.bust){ell(che,.07,.12,d.ch[1]*.85,.06,.06,.06);ell(che,-.07,.12,d.ch[1]*.85,.06,.06,.06)}
 var nec=J(che,'n',0,.30,0);ell(nec,0,.04,0,.045,.07,.045);
 var hea=J(nec,'h',0,.09,0);ell(hea,0,.10,.01,d.hd*.88,d.hd*1.15,d.hd);
 [['L',1],['R',-1]].forEach(function(a){var S_=a[0],k=a[1];
  var sh=J(che,'s'+S_,k*d.sh,.25,0);ball(sh,.055*lm);seg(sh,.30,.05*lm,.052*lm,.038*lm);
  var el=J(sh,'e'+S_,0,-.30,0);ball(el,.04*lm);seg(el,.26,.04*lm,.042*lm,.03*lm);
  var wr=J(el,'w'+S_,0,-.26,0);ball(wr,.03*lm);ell(wr,0,-.085,0,.04*lm,.09,.02*lm);
  var hi=J(pel,'h'+S_,k*d.hp,-.06,0);ball(hi,.08*lm);seg(hi,.45,.085*lm,.078*lm,.055*lm);
  var kn=J(hi,'k'+S_,0,-.45,0);ball(kn,.055*lm);seg(kn,.43,.055*lm,.058*lm,.036*lm);
  var an=J(kn,'a'+S_,0,-.43,0);ball(an,.04*lm);ell(an,0,-.045,.05,.045,.04,.12);
 });
 fig.scale.setScalar(d.s);
 var gr=new THREE.Mesh(new THREE.PlaneGeometry(10,10),new THREE.ShadowMaterial({opacity:.28}));gr.rotation.x=-Math.PI/2;gr.receiveShadow=true;
 var lt=new THREE.DirectionalLight(0xffffff,.7);lt.position.set(2.5,4.5,3);lt.castShadow=true;lt.shadow.mapSize.set(1024,1024);
 var sc=lt.shadow.camera;sc.left=-2.5;sc.right=2.5;sc.top=2.5;sc.bottom=-2.5;sc.near=.5;sc.far=14;
 var wm=new THREE.Mesh(new THREE.PlaneGeometry(2.6,2.4),new THREE.MeshBasicMaterial({color:0x8fa8c0,transparent:true,opacity:.28,side:THREE.DoubleSide,depthWrite:false}));wm.visible=false;
 var sm=new THREE.Mesh(new THREE.BoxGeometry(1,1,1),new THREE.MeshStandardMaterial({color:0xb9a98f,roughness:.9}));sm.castShadow=true;sm.receiveShadow=true;sm.visible=false;
 var mk=new THREE.Mesh(new THREE.SphereGeometry(.035,12,10),new THREE.MeshBasicMaterial({color:0xff7a00,depthTest:false,transparent:true,opacity:.9}));mk.renderOrder=10;
 G.add(gr);G.add(lt);G.add(fig);G.add(wm);G.add(sm);
 M.group=G;M.fig=fig;M.jn=jn;M.mk=mk;M.wm=wm;M.sm=sm;M.sex=sex;
}
function apply(){
 KEYS.forEach(function(k){var a=M.pose[k];M.jn[k].rotation.set(a[0]*R,a[1]*R,a[2]*R)});
 if(M.mk.parent)M.mk.parent.remove(M.mk);
 var f=M.fig;f.position.set(0,0,0);f.updateMatrixWorld(true);
 var b=new THREE.Box3().setFromObject(f);f.position.y=-b.min.y+M.air;f.updateMatrixWorld(true);
 b=new THREE.Box3().setFromObject(f);
 var w=M.wm,e=.004,cx=(b.min.x+b.max.x)/2,cz=(b.min.z+b.max.z)/2;
 w.visible=!!M.wall;
 if(M.wall=='derriere'){w.position.set(cx,1.2,b.min.z-e);w.rotation.set(0,0,0)}
 else if(M.wall=='devant'){w.position.set(cx,1.2,b.max.z+e);w.rotation.set(0,0,0)}
 else if(M.wall=='gauche'){w.position.set(b.max.x+e,1.2,cz);w.rotation.set(0,Math.PI/2,0)}
 else if(M.wall=='droite'){w.position.set(b.min.x-e,1.2,cz);w.rotation.set(0,Math.PI/2,0)}
 var s=M.sm;s.visible=!!M.seat;
 if(M.seat){var v=new THREE.Vector3();M.jn.p.getWorldPosition(v);var top=Math.max(.1,v.y-.1*D[M.sex].s);s.scale.set(.5,top,.45);s.position.set(v.x,top/2,v.z-.04)}
 M.jn[M.sel].add(M.mk);
}
function sync(){
 KEYS.forEach(function(k){chips[k].classList.toggle('on',k==M.sel)});
 Object.keys(sexBtns).forEach(function(k){sexBtns[k].classList.toggle('on',k==M.sex)});
 var a=M.pose[M.sel];tl.textContent=NOM[M.sel];
 for(var i=0;i<3;i++){S[i][0].value=a[i];S[i][1].textContent=Math.round(a[i])}
 wallBtn.textContent='Mur : '+(M.wall||'non');
}
function select(k){M.sel=k;apply();sync()}
function usePose(p){M.pose={};KEYS.forEach(function(k){M.pose[k]=((p.v&&p.v[k])||BASE[k]||[0,0,0]).slice()});M.wall=p.mur||'';M.seat=p.siege||0;M.air=p.air||0;apply();sync()}
function setSex(s){
 var was=M.on;if(was&&root)scene.remove(root);
 build(s);
 if(was){root=M.group;scene.add(root)}
 apply();sync();
}
function mirror(){
 var q={};KEYS.forEach(function(k){var l=k;if(k.length>1){var z=k.slice(-1);l=k.slice(0,-1)+(z=='L'?'R':'L')}var a=M.pose[k];q[l]=[a[0],-a[1],-a[2]]});
 M.pose=q;var sw={gauche:'droite',droite:'gauche'};M.wall=sw[M.wall]||M.wall;apply();sync();
}
function snap(){
 var gv=grid.visible,bg=scene.background,mv=M.mk.visible,wv=M.wm.visible,sv=M.sm.visible;
 M.mk.visible=false;M.wm.visible=false;M.sm.visible=false;grid.visible=false;scene.background=null;
 renderer.setClearColor(0x000000,0);renderer.render(scene,camera);
 var u=cv.toDataURL('image/png');
 grid.visible=gv;scene.background=bg;M.mk.visible=mv;M.wm.visible=wv;M.sm.visible=sv;
 return u;
}
function pick(x,y){
 var r=cv.getBoundingClientRect(),best=null,bd=1e9,v=new THREE.Vector3();
 KEYS.forEach(function(k){M.jn[k].getWorldPosition(v);v.project(camera);var sx=(v.x+1)/2*r.width+r.left,sy=(1-v.y)/2*r.height+r.top,dd=Math.hypot(sx-x,sy-y);if(dd<bd){bd=dd;best=k}});
 if(best&&bd<70)select(best);
}
var P=document.createElement('div');
P.style.cssText='display:none;position:absolute;left:0;right:0;bottom:0;z-index:3;background:#111;border-top:1px solid #333;font:13px sans-serif;color:#ddd';
function el(t,css,txt){var e=document.createElement(t);if(css)e.style.cssText=css;if(txt)e.textContent=txt;return e}
function row(){var r=el('div','display:flex;overflow-x:auto;border-bottom:1px solid #222;min-height:34px');P.appendChild(r);return r}
function btn(r,t,f){var b=el('button','flex:0 0 auto;min-height:34px;padding:0 12px',t);b.onclick=f;r.appendChild(b);return b}
var r1=row();
['homme','femme','enfant'].forEach(function(s){sexBtns[s]=btn(r1,s.charAt(0).toUpperCase()+s.slice(1),function(){setSex(s)})});
wallBtn=btn(r1,'Mur : non',function(){var o=['','derriere','gauche','droite','devant'];M.wall=o[(o.indexOf(M.wall)+1)%o.length];apply();sync()});
btn(r1,'Miroir',mirror);
btn(r1,'Insérer',function(){var u=snap();if(window.NASTA&&NASTA.envoyer)NASTA.envoyer(u);else info('Envoi indisponible')});
var r2=row();
POSES.forEach(function(p){btn(r2,p.n,function(){usePose(p)})});
var r3=row();
KEYS.forEach(function(k){chips[k]=btn(r3,NOM[k],function(){select(k)})});
tl=el('div','padding:3px 8px;color:#f90;font-size:12px');P.appendChild(tl);
['X','Y','Z'].forEach(function(l,i){
 var d=el('div','display:flex;align-items:center;padding:0 8px;height:30px');
 var s=el('input','flex:1');s.type='range';s.min=-180;s.max=180;s.step=1;
 var v=el('span','width:38px;text-align:right','0');
 s.oninput=function(){M.pose[M.sel][i]=+s.value;v.textContent=s.value;apply()};
 d.appendChild(el('span','width:16px',l));d.appendChild(s);d.appendChild(v);P.appendChild(d);S.push([s,v]);
});
document.body.appendChild(P);
function enter(){
 if(!M.group){build('homme');usePose(POSES[0])}
 M.on=true;
 if(root)scene.remove(root);
 root=M.group;scene.add(root);grid.visible=false;if(window.stars)stars.visible=false;
 scene.background=new THREE.Color(0xf0f0f0);
 renderer.shadowMap.enabled=true;
 size=1.8;target.set(0,.62,0);dist=3.6;rx=.2;ry=.4;
 camera.near=.05;camera.far=100;camera.updateProjectionMatrix();
 P.style.display='block';info('');
}
window.mqHide=function(){M.on=false;P.style.display='none'};
window.colPanel=function(){
 var old=document.getElementById('col3d');if(old)old.remove();
 if(root==null)return;
 var seen={},n=0,d=document.createElement('div');d.id='col3d';
 d.style.cssText='position:fixed;right:8px;top:8px;z-index:9;background:rgba(0,0,0,.75);padding:8px;border-radius:12px;color:#fff;font:11px sans-serif';
 root.traverse(function(o){
  if(o.material==null)return;
  (Array.isArray(o.material)?o.material:[o.material]).forEach(function(m){
   if(m.color==null||seen[m.uuid])return;seen[m.uuid]=1;
   var r=document.createElement('div');r.style.cssText='display:flex;align-items:center;gap:6px;margin:3px 0';
   var i=document.createElement('input');i.type='color';i.value='#'+m.color.getHexString();
   i.oninput=function(){m.color.set(i.value)};
   var t=document.createElement('span');t.textContent='Couleur '+(++n);
   r.appendChild(i);r.appendChild(t);d.appendChild(r);
  });
 });
 if(d.children.length>0)document.body.appendChild(d);
};
window.mqSnap=snap;
var tfBox=null,tfBase=null;
window.tfPanel=function(){
 if(root==null)return;
 tfBase={px:root.position.x,py:root.position.y,pz:root.position.z,rx:root.rotation.x,ry:root.rotation.y,rz:root.rotation.z,s:root.scale.x};
 if(tfBox==null){
  var d=document.createElement('div');
  d.style.cssText='position:fixed;left:8px;bottom:8px;z-index:9;background:rgba(0,0,0,.75);padding:8px;border-radius:12px;color:#fff;font:11px sans-serif;width:160px';
  tfBox={};
  [['Rot X','#f33','rx',-180,180,0],['Rot Y','#3c3','ry',-180,180,0],['Rot Z','#38f','rz',-180,180,0],['Pos X','#f33','px',-3,3,0],['Pos Y','#3c3','py',-3,3,0],['Pos Z','#38f','pz',-3,3,0],['Zoom','#fff','s',0.2,3,1]].forEach(function(c){
   var l=document.createElement('div');l.textContent=c[0];l.style.color=c[1];
   var i=document.createElement('input');i.type='range';i.min=c[3];i.max=c[4];i.step='any';i.value=c[5];i.style.cssText='width:100%;accent-color:'+c[1];
   i.oninput=function(){
    if(root==null)return;
    var v=parseFloat(i.value),k=c[2],a=k.charAt(1);
    if(k.charAt(0)=='r')root.rotation[a]=tfBase[k]+v*R;
    else if(k.charAt(0)=='p')root.position[a]=tfBase[k]+v;
    else root.scale.setScalar(tfBase.s*v);
   };
   d.appendChild(l);d.appendChild(i);tfBox[c[2]]=i;
  });
  document.body.appendChild(d);
 }
 for(var k in tfBox)tfBox[k].value=(k=='s')?1:0;colPanel();
};
var dn=null;
cv.addEventListener('pointerdown',function(e){dn=[e.clientX,e.clientY,Date.now()]});
cv.addEventListener('pointerup',function(e){
 if(!M.on||!dn)return;
 if(Object.keys(P_()).length>1)return;
 if(Math.hypot(e.clientX-dn[0],e.clientY-dn[1])>8||Date.now()-dn[2]>500)return;
 pick(e.clientX,e.clientY);
});
function P_(){return window.P||{}}
document.getElementById('bq').onclick=enter;
window.addEventListener('load',function(){if(location.hash=='#mannequin')enter()});
window.__M={M:M,POSES:POSES,usePose:usePose,setSex:setSex,mirror:mirror,KEYS:KEYS,build:build,apply:apply};
})();
