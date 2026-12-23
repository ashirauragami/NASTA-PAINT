var spin=null,$m=function(i){return document.getElementById(i)};
function rnd(s){return function(){s|=0;s=s+0x6D2B79F5|0;var t=Math.imul(s^s>>>15,1|s);t=t+Math.imul(t^t>>>7,61|t)^t;return((t^t>>>14)>>>0)/4294967296}}
function noise3(R){var p=[],i,j,t;for(i=0;i<256;i++)p.push(i);for(i=255;i>0;i--){j=Math.floor(R()*(i+1));t=p[i];p[i]=p[j];p[j]=t}p=p.concat(p);
 var f=function(t){return t*t*t*(t*(t*6-15)+10)},l=function(t,a,b){return a+t*(b-a)},
 g=function(h,x,y,z){h&=15;var u=h<8?x:y,v=h<4?y:(h==12||h==14?x:z);return((h&1)?-u:u)+((h&2)?-v:v)};
 return function(x,y,z){var X=Math.floor(x)&255,Y=Math.floor(y)&255,Z=Math.floor(z)&255;x-=Math.floor(x);y-=Math.floor(y);z-=Math.floor(z);
  var u=f(x),v=f(y),w=f(z),A=p[X]+Y,AA=p[A]+Z,AB=p[A+1]+Z,B=p[X+1]+Y,BA=p[B]+Z,BB=p[B+1]+Z;
  return l(w,l(v,l(u,g(p[AA],x,y,z),g(p[BA],x-1,y,z)),l(u,g(p[AB],x,y-1,z),g(p[BB],x-1,y-1,z))),l(v,l(u,g(p[AA+1],x,y,z-1),g(p[BA+1],x-1,y,z-1)),l(u,g(p[AB+1],x,y-1,z-1),g(p[BB+1],x-1,y-1,z-1))))}}
function fbm(N,x,y,z,o){var a=0,f=1,m=0.5;for(var i=0;i<o;i++){a+=m*N(x*f,y*f,z*f);f*=2;m*=0.5}return a}
function G(n){return THREE[n+'BufferGeometry']||THREE[n+'Geometry']}
function C(h){return[(h>>16&255)/255,(h>>8&255)/255,(h&255)/255]}
function mx(a,b,t){t=Math.max(0,Math.min(1,t));return[a[0]+(b[0]-a[0])*t,a[1]+(b[1]-a[1])*t,a[2]+(b[2]-a[2])*t]}
function sh(k,f){return[k[0]*f,k[1]*f,k[2]*f]}
function nb(){return{p:[],n:[],c:[],x:0,y:0,z:0,a:0}}
function T(B,p){var c=Math.cos(B.a),s=Math.sin(B.a);return[B.x+p[0]*c+p[2]*s,B.y+p[1],B.z-p[0]*s+p[2]*c]}
function tri(B,a,b,c,k){a=T(B,a);b=T(B,b);c=T(B,c);var ux=b[0]-a[0],uy=b[1]-a[1],uz=b[2]-a[2],vx=c[0]-a[0],vy=c[1]-a[1],vz=c[2]-a[2],
 nx=uy*vz-uz*vy,ny=uz*vx-ux*vz,nz=ux*vy-uy*vx,l=Math.hypot(nx,ny,nz)||1;nx/=l;ny/=l;nz/=l;
 [a,b,c].forEach(function(p){B.p.push(p[0],p[1],p[2]);B.n.push(nx,ny,nz);B.c.push(k[0],k[1],k[2])})}
function quad(B,a,b,c,d,k){tri(B,a,b,c,k);tri(B,a,c,d,k)}
function box(B,x,y,z,w,h,d,k){var x0=x-w/2,x1=x+w/2,y0=y,y1=y+h,z0=z-d/2,z1=z+d/2;
 quad(B,[x0,y0,z1],[x1,y0,z1],[x1,y1,z1],[x0,y1,z1],k);quad(B,[x1,y0,z0],[x0,y0,z0],[x0,y1,z0],[x1,y1,z0],k);
 quad(B,[x1,y0,z1],[x1,y0,z0],[x1,y1,z0],[x1,y1,z1],k);quad(B,[x0,y0,z0],[x0,y0,z1],[x0,y1,z1],[x0,y1,z0],k);
 quad(B,[x0,y1,z1],[x1,y1,z1],[x1,y1,z0],[x0,y1,z0],k);quad(B,[x0,y0,z0],[x1,y0,z0],[x1,y0,z1],[x0,y0,z1],k)}
function toit(B,x,y,z,w,d,rh,o,k,k2){var x0=x-w/2-o,x1=x+w/2+o,z0=z-d/2-o,z1=z+d/2+o,yr=y+rh;
 quad(B,[x0,y,z1],[x1,y,z1],[x1,yr,z],[x0,yr,z],k);quad(B,[x1,y,z0],[x0,y,z0],[x0,yr,z],[x1,yr,z],k);
 tri(B,[x0,y,z0],[x0,y,z1],[x0,yr,z],k2);tri(B,[x1,y,z1],[x1,y,z0],[x1,yr,z],k2)}
function pyr(B,x,y,z,w,h,k){var a=[x-w/2,y,z-w/2],b=[x+w/2,y,z-w/2],c=[x+w/2,y,z+w/2],d=[x-w/2,y,z+w/2],t=[x,y+h,z];
 tri(B,a,b,t,k);tri(B,b,c,t,k);tri(B,c,d,t,k);tri(B,d,a,t,k)}
function arbre(B,x,y,z,r,sc){var s=(0.7+r*0.6)*sc;box(B,x,y,z,0.12*s,0.45*s,0.12*s,C(0x5a3d22));
 if(r<0.5){pyr(B,x,y+0.3*s,z,0.8*s,0.9*s,C(0x2f6b34));pyr(B,x,y+0.7*s,z,0.6*s,0.8*s,C(0x3b7d3d))}
 else{pyr(B,x,y+0.7*s,z,0.8*s,0.6*s,C(0x4f9a3c));pyr(B,x,y+0.7*s,z,0.8*s,-0.5*s,C(0x3f8a34))}}
function mesh(B){var g=new THREE.BufferGeometry();
 g.setAttribute('position',new THREE.Float32BufferAttribute(B.p,3));g.setAttribute('normal',new THREE.Float32BufferAttribute(B.n,3));g.setAttribute('color',new THREE.Float32BufferAttribute(B.c,3));
 return new THREE.Mesh(g,new THREE.MeshStandardMaterial({vertexColors:THREE.VertexColors||true,roughness:0.9,metalness:0,side:THREE.DoubleSide}))}
function planete(){
 var R=rnd(Date.now()&0xffffff),N=noise3(R),t=Math.floor(R()*5),off=R()*100,i,j,v=new THREE.Vector3(),
 g=new(G('Sphere'))(1,128,96),pos=g.attributes.position,n=pos.count,col=new Float32Array(n*3),cr=[],
 pal=R()<0.5?[0xd9b88c,0xb5835a,0xeedfc4,0xa4693f,0xc9a47a]:[0x2d4a7a,0x5b86b8,0xa9c6e0,0x1e3558,0x7aa0cc];
 if(t==3)for(i=0;i<70;i++)cr.push([new THREE.Vector3(R()-.5,R()-.5,R()-.5).normalize(),0.03+R()*R()*0.2]);
 for(i=0;i<n;i++){
  v.fromBufferAttribute(pos,i).normalize();
  var h=fbm(N,v.x*1.6+off,v.y*1.6+off,v.z*1.6+off,5),r=1,k;
  if(t==0){
   if(h<0){k=mx(C(0x0b2a5b),C(0x1f6fb5),(h+0.35)*3);h=0}
   else{r=1+h*0.1;k=h<0.02?C(0xd8c88a):h<0.18?mx(C(0x4f9a3c),C(0x2f6b2c),h*5):h<0.3?mx(C(0x7b746b),C(0x9a928a),(h-0.18)*8):C(0xf4f7fa)}
   if(Math.abs(v.y)>0.9)k=mx(k,C(0xffffff),(Math.abs(v.y)-0.9)*12)
  }else if(t==1){
   r=1+h*0.05;k=mx(mx(C(0x8a3f1f),C(0xc1693a),h+0.5),C(0xe0a56b),h*1.5);
   if(Math.abs(v.y)>0.93)k=mx(k,C(0xffffff),0.7)
  }else if(t==2){
   var q=1-Math.abs(fbm(N,v.x*3+off,v.y*3+off,v.z*3+off,3));r=1+h*0.03;k=mx(C(0xe6f1f9),C(0x5f9fcc),(q-0.88)*9)
  }else if(t==3){
   var d=0;for(j=0;j<cr.length;j++){var dd=Math.acos(Math.min(1,v.dot(cr[j][0]))),rr=cr[j][1];
    if(dd<rr)d-=0.3*rr*(1-(dd/rr)*(dd/rr));else if(dd<rr*1.25)d+=0.075*rr*(1-(dd-rr)/(rr*0.25))}
   r=1+d+h*0.02;var gv=0.55+h*0.5+d*2;k=[gv,gv,gv*0.97]
  }else{
   var y=v.y+fbm(N,v.x*2+off,v.y*0.5,v.z*2+off,4)*0.35,yy=y*4+10,s=Math.floor(yy)%5,b=yy-Math.floor(yy);b=b*b*(3-2*b);
   k=mx(C(pal[s]),C(pal[(s+1)%5]),b)
  }
  pos.setXYZ(i,v.x*r,v.y*r,v.z*r);col[i*3]=k[0];col[i*3+1]=k[1];col[i*3+2]=k[2]
 }
 g.setAttribute('color',new THREE.BufferAttribute(col,3));g.computeVertexNormals();
 var grp=new THREE.Group();
 grp.add(new THREE.Mesh(g,new THREE.MeshStandardMaterial({vertexColors:THREE.VertexColors||true,roughness:t==2?0.4:0.95,metalness:0})));
 if(t==0){
  var cg=new(G('Sphere'))(1.03,64,48),cp=cg.attributes.position,ix=cg.index.array,keep=[],w=[];
  for(i=0;i<cp.count;i++){v.fromBufferAttribute(cp,i).normalize();w.push(fbm(N,v.x*2.2+off+7,v.y*2.2+off,v.z*2.2+off,4)>0.08)}
  for(i=0;i<ix.length;i+=3)if(w[ix[i]]&&w[ix[i+1]]&&w[ix[i+2]])keep.push(ix[i],ix[i+1],ix[i+2]);
  cg.setIndex(keep);
  grp.add(new THREE.Mesh(cg,new THREE.MeshStandardMaterial({color:0xffffff,transparent:true,opacity:0.85,roughness:1})))
 }
 var ac=[0x6fb4ff,0xe0905a,0xbfe0ff,0,0][t];
 if(ac)grp.add(new THREE.Mesh(new(G('Sphere'))(1.12,48,32),new THREE.MeshBasicMaterial({color:ac,transparent:true,opacity:0.16,side:THREE.BackSide})));
 if((t==4&&R()<0.8)||(t==2&&R()<0.2)){
  var ri=new THREE.Mesh(new(G('Ring'))(1.45,2.3,96),new THREE.MeshBasicMaterial({color:0xcdb58f,transparent:true,opacity:0.7,side:THREE.DoubleSide}));
  ri.rotation.x=Math.PI/2+0.35;grp.add(ri)
 }
 return grp}
function ville(){
 var R=rnd(Date.now()&0xffffff),B=nb(),n=12,bl=6,rd=2.2,S=n*(bl+rd)+rd,h0=-S/2,gx,gz,a,b,f,t,
 pal=[0xb8b3aa,0xc9c3b8,0x9aa3ad,0xd8d2c4,0x8d96a0,0xa7b4c2];
 quad(B,[-S/2-8,0,-S/2-8],[S/2+8,0,-S/2-8],[S/2+8,0,S/2+8],[-S/2-8,0,S/2+8],C(0x2a2c30));
 for(gx=0;gx<n;gx++)for(gz=0;gz<n;gz++){
  var cx=h0+rd+gx*(bl+rd)+bl/2,cz=h0+rd+gz*(bl+rd)+bl/2,d=Math.min(1,Math.hypot((gx-n/2+.5)/(n/2),(gz-n/2+.5)/(n/2)));
  box(B,cx,0,cz,bl,0.06,bl,C(0x8f9296));
  if(R()<0.1&&d>0.25){
   box(B,cx,0.06,cz,bl-0.6,0.02,bl-0.6,C(0x3e8a3a));
   for(t=0;t<7;t++)arbre(B,cx+(R()-.5)*(bl-1.5),0.08,cz+(R()-.5)*(bl-1.5),R(),1.2);
   continue}
  for(a=0;a<2;a++)for(b=0;b<2;b++){
   var lx=cx+(a-.5)*bl/2,lz=cz+(b-.5)*bl/2,w=2.2+R()*0.6,dd=2.2+R()*0.6,
   h=1.2+Math.pow(1-d,1.6)*R()*13+R()*2.5,k=C(pal[Math.floor(R()*pal.length)]),fl=Math.floor(h/0.55);
   box(B,lx,0.06,lz,w,h,dd,k);
   for(f=0;f<fl;f++)box(B,lx,0.06+f*0.55+0.2,lz,w+0.03,0.22,dd+0.03,R()<0.25?C(0xf0d890):C(0x22303f));
   if(h>4)box(B,lx,0.06+h,lz,w*0.4,0.4,dd*0.4,sh(k,0.8))
  }
 }
 return B}
function village(){
 var R=rnd(Date.now()&0xffffff),N=noise3(R),B=nb(),S=70,m=70,off=R()*50,i,j,t,hs=[],
 walls=[0xe8dcc4,0xd9c7a0,0xf2efe6,0xc9b79c,0xb7aa96],roofs=[0x9c3b2e,0x7a4a2b,0x4d5560,0xa8522f],
 hy=function(x,z){var r=Math.hypot(x,z),k=Math.max(0,(r-24)/14);return k*k*(1+fbm(N,x*0.07+off,0,z*0.07+off,3))*4};
 for(i=0;i<m;i++)for(j=0;j<m;j++){
  var x0=-S/2+i*S/m,z0=-S/2+j*S/m,x1=x0+S/m,z1=z0+S/m,hh=hy((x0+x1)/2,(z0+z1)/2),g=fbm(N,(x0+x1)*0.1+off,5,(z0+z1)*0.1+off,2),
  k=hh>2.5?mx(C(0x6b6a62),C(0x8a8780),(hh-2.5)/2):mx(C(0x4f8f3a),C(0x6aa84a),g+0.5);
  quad(B,[x0,hy(x0,z0),z0],[x1,hy(x1,z0),z0],[x1,hy(x1,z1),z1],[x0,hy(x0,z1),z1],k)}
 for(t=0;t<400&&hs.length<26;t++){var a=R()*6.283,r=6+R()*15,x=Math.cos(a)*r,z=Math.sin(a)*r,ok=true;
  for(j=0;j<hs.length;j++)if(Math.hypot(hs[j][0]-x,hs[j][1]-z)<6)ok=false;
  if(ok)hs.push([x,z])}
 hs.forEach(function(p){
  var w=3.2+R()*1.2,d=2.8+R()*0.6,h=2+R()*0.5,wc=C(walls[Math.floor(R()*5)]),rc=C(roofs[Math.floor(R()*4)]),zf=d/2+0.02,r=Math.hypot(p[0],p[1]);
  B.x=p[0];B.y=0;B.z=p[1];B.a=Math.atan2(-p[0],-p[1]);
  box(B,0,0,0,w,h,d,wc);toit(B,0,h,0,w,d,1.3+R()*0.4,0.25,rc,sh(wc,0.9));
  box(B,w*0.25,h+0.4,-d*0.15,0.4,1.1,0.4,C(0x8a5a4a));
  quad(B,[-0.35,0,zf],[0.35,0,zf],[0.35,1.5,zf],[-0.35,1.5,zf],C(0x5a3a22));
  [-1,1].forEach(function(s){var wx=s*w*0.3;quad(B,[wx-0.35,1,zf],[wx+0.35,1,zf],[wx+0.35,1.7,zf],[wx-0.35,1.7,zf],C(0x9fc4dc))});
  quad(B,[-0.45,0.03,d/2],[0.45,0.03,d/2],[0.45,0.03,r],[-0.45,0.03,r],C(0xb59a6a))});
 B.x=0;B.y=0;B.z=0;B.a=0;
 box(B,0,0,0,1.4,0.8,1.4,C(0x8a867e));box(B,0,0.8,0,1,0.02,1,C(0x2f6fa5));pyr(B,0,1.9,0,1.9,0.9,C(0x7a4a2b));
 [[-1,-1],[1,-1],[-1,1],[1,1]].forEach(function(q){box(B,q[0]*0.6,0.8,q[1]*0.6,0.1,1.1,0.1,C(0x5a3d22))});
 for(t=0;t<260;t++){var a2=R()*6.283,r2=8+R()*30,tx=Math.cos(a2)*r2,tz=Math.sin(a2)*r2,ok2=true;
  for(j=0;j<hs.length;j++)if(Math.hypot(hs[j][0]-tx,hs[j][1]-tz)<3.5)ok2=false;
  if(ok2&&Math.abs(tx)<S/2-1&&Math.abs(tz)<S/2-1)arbre(B,tx,hy(tx,tz),tz,R(),2.2)}
 return B}
function etoiles(){if(window.stars)return;var p=[],R=rnd(7),i,u,a,s;
 for(i=0;i<1500;i++){u=R()*2-1;a=R()*6.283;s=Math.sqrt(1-u*u);p.push(60*s*Math.cos(a),60*u,60*s*Math.sin(a))}
 var g=new THREE.BufferGeometry();g.setAttribute('position',new THREE.Float32BufferAttribute(p,3));
 window.stars=new THREE.Points(g,new THREE.PointsMaterial({color:0xffffff,size:1.5,sizeAttenuation:false}));scene.add(window.stars)}
function monde(t){
 var pl=t=='planete',g;
 if(pl){etoiles();g=planete()}else{g=new THREE.Group();g.add(mesh(t=='ville'?ville():village()))}
 if(root)scene.remove(root);root=g;scene.add(g);prepare(g);fit();
 grid.visible=!pl;if(window.stars)stars.visible=pl;
 scene.background=new THREE.Color(pl?0x03040a:(dark?0x1a1a1a:0xe6e6e6));
 spin=pl?g:null;info(pl?'Planète':t=='ville'?'Ville':'Village');
 document.querySelectorAll('#liste button').forEach(function(x){x.classList.toggle('on',x.getAttribute('data-m')==t)})}
(function loopSpin(){requestAnimationFrame(loopSpin);if(spin)spin.rotation.y+=0.0015})();
$m('bm').onclick=function(){var d=$m('liste');d.innerHTML='';
 [['Planète','planete'],['Ville','ville'],['Village','village']].forEach(function(a){var b=document.createElement('button');b.textContent=a[0];b.setAttribute('data-m',a[1]);b.onclick=function(){monde(a[1])};d.appendChild(b)});
 var r=document.createElement('button');r.textContent='← Modèles';r.onclick=function(){refresh()};d.appendChild(r)};
$m('bi').onclick=function(){var last='',ch=false,tries=0;
 try{last=NASTA.list();NASTA.importer()}catch(e){info('Mise à jour requise');return}
 var iv=setInterval(function(){var s='';try{s=NASTA.list()}catch(e){}
  if(s!==last){last=s;ch=true}else if(ch){clearInterval(iv);refresh()}
  if(++tries>120)clearInterval(iv)},1500)};
