(function(){
"use strict";
const $=function(id){return document.getElementById(id);};
const T=window.THREE,canvas=$("game"),toast=$("toast");
if(!T){$("quest").textContent="Не загрузился 3D-движок.";return;}
const chapters=[
 {name:"Лесная тропа",goal:"Собери 3 искры и победи лесного хранителя.",ground:0x719b52,sky:0x8bc5df,tree:0x477b3d,rock:0x64745b,crystal:0x61efff,portal:0x62e8cf},
 {name:"Ледяное зеркало",goal:"Собери 3 ледяных осколка и победи стража.",ground:0xc9dce2,sky:0x9fc6dc,tree:0x718c9b,rock:0x8faab6,crystal:0xa9f3ff,portal:0x8bbdff},
 {name:"Сердце вулкана",goal:"Собери 3 жар-камня и победи огненного хранителя.",ground:0x514b4c,sky:0x554d5a,tree:0x493b39,rock:0x292b31,crystal:0xff9a47,portal:0xffb05f}
];
let renderer,scene,headCamera,leftEye,rightEye,clock,worldRoot,player;
let level=0,crystals=[],guardian=null,portal=null,collected=0,started=false,paused=false;
let moveX=0,moveY=0,jumpVelocity=0,onGround=true,walkTime=0;
let headYaw=0,headPitch=0,headRoll=0,lastPointer=null,fallbackBase=null,fallbackYaw=0,fallbackPitch=0;
let keys={forward:false,back:false,left:false,right:false},autoWalk=false;
let furMaterial,wrapMaterial,swordPivot,toastTimer=0,attackTime=0,attackCooldown=0;
const IPD=.064;
function say(message){toast.textContent=message;toast.style.opacity="1";clearTimeout(toastTimer);toastTimer=setTimeout(function(){toast.style.opacity="0";},1900);}
function material(color,extra){return new T.MeshStandardMaterial(Object.assign({color:color,roughness:.84},extra||{}));}
function box(parent,x,y,z,w,h,d,mat){const m=new T.Mesh(new T.BoxGeometry(w,h,d),mat);m.position.set(x,y,z);parent.add(m);return m;}
function addTree(parent,x,z,scale,color){
 const trunk=new T.Mesh(new T.CylinderGeometry(.13*scale,.2*scale,1.3*scale,7),material(0x684a32));
 trunk.position.set(x,.65*scale,z);parent.add(trunk);
 const crown=new T.Mesh(new T.ConeGeometry(.9*scale,2.4*scale,7),material(color));
 crown.position.set(x,2.1*scale,z);parent.add(crown);
}
function addRock(parent,x,z,scale,color){
 const rock=new T.Mesh(new T.DodecahedronGeometry(.75*scale,0),material(color));
 rock.position.set(x,.35*scale,z);rock.rotation.y=x*.12;rock.scale.y=.7;parent.add(rock);
}
function addCrystal(parent,x,z,color){
 const root=new T.Group();root.position.set(x,.85,z);parent.add(root);
 const gem=new T.Mesh(new T.OctahedronGeometry(.48,0),material(color,{emissive:color,emissiveIntensity:.42,metalness:.18}));
 gem.position.y=.35;root.add(gem);
 const halo=new T.Mesh(new T.TorusGeometry(.62,.035,6,24),material(color,{emissive:color,emissiveIntensity:.35}));
 halo.rotation.x=Math.PI/2;root.add(halo);
 crystals.push({root:root,gem:gem,taken:false});
}
function addPortal(parent,color){
 const root=new T.Group();root.position.set(0,2.15,-27);parent.add(root);
 const ring=new T.Mesh(new T.TorusGeometry(1.48,.2,12,40),material(color,{emissive:color,emissiveIntensity:.7,metalness:.45}));
 root.add(ring);
 const inner=new T.Mesh(new T.CircleGeometry(1.31,32),new T.MeshBasicMaterial({color:color,transparent:true,opacity:.32,side:T.DoubleSide}));
 root.add(inner);
 const ring2=new T.Mesh(new T.TorusGeometry(1.12,.045,7,32),material(0xffffff,{emissive:color,emissiveIntensity:.5}));
 root.add(ring2);ring2.rotation.z=.45;
 portal={root:root,ring:ring,inner:inner,open:false};
}
function addGuardian(parent,color){
 const root=new T.Group();root.position.set(0,0,-8);parent.add(root);
 const body=new T.Mesh(new T.SphereGeometry(.83,16,12),material(color,{roughness:.68,emissive:color,emissiveIntensity:.08}));
 body.position.y=1.02;root.add(body);
 const head=new T.Mesh(new T.SphereGeometry(.52,14,10),material(color));
 head.position.set(0,1.86,-.05);root.add(head);
 const eyeMat=material(0xffe6a3,{emissive:0xffb238,emissiveIntensity:1});
 [-.2,.2].forEach(function(x){const eye=new T.Mesh(new T.SphereGeometry(.075,8,6),eyeMat);eye.position.set(x,1.92,-.49);root.add(eye);});
 for(let i=0;i<2;i++){
  const horn=new T.Mesh(new T.ConeGeometry(.16,.55,7),material(0x3d3330));
  horn.position.set(i===0?-.38:.38,2.36,-.03);horn.rotation.z=i===0?.34:-.34;root.add(horn);
 }
 guardian={root:root,body:body,hp:3,alive:true};
}
function buildZone(index){
 if(worldRoot)scene.remove(worldRoot);
 worldRoot=new T.Group();scene.add(worldRoot);
 crystals=[];guardian=null;portal=null;collected=0;
 const chapter=chapters[index];
 scene.background=new T.Color(chapter.sky);
 scene.fog=new T.Fog(chapter.sky,35,92);
 const floor=new T.Mesh(new T.PlaneGeometry(64,72),material(chapter.ground));
 floor.rotation.x=-Math.PI/2;floor.position.set(0,-.12,-4);worldRoot.add(floor);
 const pathColor=index===0?0x9bbd70:index===1?0xe8f5f7:0x85736a;
 box(worldRoot,0,.005,-4,5.4,.035,65,material(pathColor));
 if(index===0){
   // Static finite river-and-bridge map, adapted from the earlier non-endless prototype.
   box(worldRoot,-8,.03,-5,7,.035,64,material(0x3fafd0,{transparent:true,opacity:.8,metalness:.28}));
   for(let z=-26;z<=22;z+=24){
    for(let i=-2;i<=2;i++)box(worldRoot,-8+i*.8,.3,z,.72,.32,1.8,material(0x8a603c));
   }
   for(let side of [-1,1]){
    for(let i=0;i<16;i++){
      const z=-30+i*3.8,x=side*(25+Math.sin(i*1.6)*1.3);
      addRock(worldRoot,x,z,2.1,chapter.rock);
    }
   }
   for(let i=0;i<26;i++){
    const x=-23+(i*19%47),z=-29+(i*13%55);
    if(Math.abs(x+8)>8&&z<-1)addTree(worldRoot,x,z,.75+(i%3)*.14,chapter.tree);
   }
   box(worldRoot,-1,0,-32,12,.2,.3,material(0x5c6562));
   for(let i=0;i<4;i++)addRock(worldRoot,-1+i*3,-31,1.5,0x6a7771);
 }else if(index===1){
   for(let side=-1;side<=1;side+=2){
    for(let i=0;i<10;i++){
     const x=side*(13+i%3*3),z=-29+i*5.2;
     addTree(worldRoot,x,z,1.05,0x6d899a);
     addRock(worldRoot,side*(22+i%2*2),z+1,1.7,0xaec9d1);
    }
   }
   for(let i=0;i<8;i++){
    const ice=box(worldRoot,-18+i*5,.9,-14+(i%2)*8,1.1,1.8,1.2,material(0x9ce8ff,{transparent:true,opacity:.78,metalness:.25}));
    ice.rotation.z=(i%2?.2:-.2);
   }
   box(worldRoot,0,.04,-19,8,.06,17,material(0xbde9ef));
 }else{
   for(let side=-1;side<=1;side+=2){
    for(let i=0;i<12;i++){
     const x=side*(13+i%3*2),z=-31+i*4.8;
     addRock(worldRoot,x,z,1.8+(i%3)*.25,0x343238);
     if(i%2===0)box(worldRoot,x,.03,z+1,1.9,.05,4,material(0xc14b2d,{emissive:0x752111,emissiveIntensity:.6}));
    }
   }
   for(let i=0;i<8;i++){
    const pillar=box(worldRoot,-19+i*5,.9,-22+(i%2)*6,1.3,1.8,1.3,material(0x28272d));
    pillar.rotation.y=i*.4;
   }
   box(worldRoot,-4,.04,-15,3,.06,26,material(0xc64e2e,{emissive:0x5b190e,emissiveIntensity:.4}));
 }
 // Finite chapter borders; this build does not use endless chunks.
 for(let x=-1;x<=1;x+=2)for(let i=-1;i<=1;i++)addRock(worldRoot,x*31,i*28,2.2,chapter.rock);
 [[-9,-2],[8,-10],[-5,-19]].forEach(function(p){addCrystal(worldRoot,p[0],p[1],chapter.crystal);});
 addGuardian(worldRoot,index===0?0x5f7651:index===1?0x628b9f:0x9c4e35);
 addPortal(worldRoot,chapter.portal);
 $("chapter").textContent="Глава "+(index+1)+" · "+chapter.name;
 $("quest").textContent=chapter.goal;
 $("progress").textContent="✦ 0 / 3";
}
function makePaw(parent,side){
 const arm=new T.Group();arm.position.set(side*.39,-.43,-.68);parent.add(arm);
 const sleeve=new T.Mesh(new T.CylinderGeometry(.12,.17,.48,10),furMaterial);
 sleeve.rotation.z=side*.28;sleeve.position.set(0,-.16,0);arm.add(sleeve);
 const cuff=new T.Mesh(new T.TorusGeometry(.145,.045,7,18),wrapMaterial);
 cuff.rotation.x=Math.PI/2;cuff.position.set(0,-.34,0);arm.add(cuff);
 const paw=new T.Mesh(new T.SphereGeometry(.19,12,9),furMaterial);
 paw.position.set(0,-.43,-.04);paw.scale.set(1.15,.78,1);arm.add(paw);
 for(let i=-1;i<=1;i++){
  const toe=new T.Mesh(new T.SphereGeometry(.07,8,6),furMaterial);
  toe.position.set(i*.095,-.49,-.18);toe.scale.set(.85,.75,1);arm.add(toe);
 }
 return arm;
}
function buildHands(){
 furMaterial=material(0x94613e);wrapMaterial=material(0xc7ad6c);
 makePaw(headCamera,-1);makePaw(headCamera,1);
 swordPivot=new T.Group();swordPivot.position.set(.4,-.54,-.84);headCamera.add(swordPivot);
 box(swordPivot,0,-.18,0,.09,.28,.09,material(0x583a26));
 box(swordPivot,0,-.02,0,.38,.07,.12,material(0xe0b85d,{metalness:.65}));
 box(swordPivot,0,.42,0,.115,.82,.055,material(0xbfd1d7,{metalness:.82,roughness:.22}));
 const tip=new T.Mesh(new T.ConeGeometry(.082,.22,4),material(0xdce9ea,{metalness:.8}));
 tip.position.y=.94;swordPivot.add(tip);swordPivot.rotation.z=-.12;
}
function setFur(hex,wrap){
 if(furMaterial)furMaterial.color.setHex(hex);
 if(wrapMaterial)wrapMaterial.color.setHex(wrap);
 localStorage.setItem("bearFur",String(hex));localStorage.setItem("bearWrap",String(wrap));
}
function distanceTo(x,z){return Math.hypot(player.x-x,player.z-z);}
function collectCrystals(){
 crystals.forEach(function(c){
  if(c.taken)return;
  c.root.rotation.y+=.018;c.root.position.y=.85+Math.sin(walkTime*2+c.root.position.x)*.12;
  if(distanceTo(c.root.position.x,c.root.position.z)<1.55){
   c.taken=true;c.root.visible=false;collected++;
   $("progress").textContent="✦ "+collected+" / 3";say("Осколок компаса найден");
  }
 });
}
function refreshPortal(){
 if(!portal)return;
 const opened=collected>=3&&(!guardian||!guardian.alive);
 portal.open=opened;portal.ring.material.emissiveIntensity=opened?1.8:.35;
 portal.inner.material.opacity=opened ? 0.58 : 0.16;
 $("quest").textContent=opened?"Портал открыт — подойди и нажми ПОРТАЛ.":chapters[level].goal;
}
function attack(){
 if(!started||paused||attackCooldown>0)return;
 attackCooldown=.55;attackTime=.28;
 if(guardian&&guardian.alive&&distanceTo(guardian.root.position.x,guardian.root.position.z)<3.5){
  guardian.hp--;guardian.body.material.emissiveIntensity=.75;
  setTimeout(function(){if(guardian&&guardian.alive)guardian.body.material.emissiveIntensity=.08;},140);
  if(guardian.hp<=0){guardian.alive=false;worldRoot.remove(guardian.root);say("Хранитель побеждён. Портал пробуждается!");}
  else say("Попадание! Осталось ударов: "+guardian.hp);
 }else say("Меч рассёк воздух. Подойди ближе к хранителю.");
}
function usePortal(){
 if(!started||paused)return;
 if(distanceTo(0,-27)>4.4){say("Подойди к сияющему порталу впереди.");return;}
 if(!portal||!portal.open){say("Портал заперт: собери 3 осколка и победи хранителя.");return;}
 if(level<2){
  level++;player.x=0;player.z=21;player.y=0;jumpVelocity=0;onGround=true;
  buildZone(level);say("Открыта новая глава: "+chapters[level].name);
 }else{started=false;$("gameControls").style.display="none";$("endPanel").style.display="flex";}
}
function jump(){if(!started||paused||!onGround)return;jumpVelocity=5.1;onGround=false;}
function update(dt){
 if(!started||paused)return;
 const fwd=(keys.forward?1:0)-(keys.back?1:0)-moveY+(autoWalk?1:0);
 const side=(keys.right?1:0)-(keys.left?1:0)+moveX;
 const length=Math.hypot(fwd,side),scale=length>1?1/length:1;
 const f=fwd*scale,s=side*scale;
 const dx=-Math.sin(headYaw)*f+Math.cos(headYaw)*s;
 const dz=-Math.cos(headYaw)*f-Math.sin(headYaw)*s;
 player.x+=dx*4.3*dt;player.z+=dz*4.3*dt;
 player.x=Math.max(-28,Math.min(28,player.x));player.z=Math.max(-29,Math.min(27,player.z));
 if(!onGround){jumpVelocity-=13.8*dt;player.y+=jumpVelocity*dt;if(player.y<=0){player.y=0;jumpVelocity=0;onGround=true;}}
 walkTime+=dt;
 headCamera.position.set(player.x,1.6+player.y,player.z);
 headCamera.rotation.set(headPitch,headYaw,headRoll,"YXZ");
 headCamera.updateMatrixWorld(true);
 const rightVector=new T.Vector3(1,0,0).applyQuaternion(headCamera.quaternion);
 leftEye.position.copy(headCamera.position).addScaledVector(rightVector,-IPD/2);
 rightEye.position.copy(headCamera.position).addScaledVector(rightVector,IPD/2);
 leftEye.rotation.copy(headCamera.rotation);rightEye.rotation.copy(headCamera.rotation);
 leftEye.updateMatrixWorld(true);rightEye.updateMatrixWorld(true);
 if(attackCooldown>0)attackCooldown-=dt;
 if(attackTime>0){attackTime-=dt;swordPivot.rotation.x=-Math.sin((attackTime/.28)*Math.PI)*1.4;swordPivot.rotation.z=-.6;}
 else{swordPivot.rotation.x=0;swordPivot.rotation.z=-.12;}
 const moving=Math.abs(f)+Math.abs(s)>.1;
 if(moving){headCamera.position.y+=Math.sin(walkTime*9)*.055;}
 collectCrystals();refreshPortal();
 if(portal)portal.root.rotation.y=Math.sin(walkTime*1.2)*.08;
}
function readHead(){
 if(window.BearHead&&window.BearHead.available&&window.BearHead.available()){
  headYaw=T.MathUtils.degToRad(window.BearHead.yaw());
  headPitch=T.MathUtils.degToRad(-window.BearHead.pitch());
  headRoll=T.MathUtils.degToRad(window.BearHead.roll());
 }else{headYaw=fallbackYaw;headPitch=fallbackPitch;}
}
function render(){
 if(!renderer)return;
 const w=innerWidth,h=innerHeight,half=Math.floor(w/2);
 renderer.clear();renderer.setScissorTest(true);
 renderer.setViewport(0,0,half,h);renderer.setScissor(0,0,half,h);renderer.render(scene,leftEye);
 renderer.setViewport(half,0,w-half,h);renderer.setScissor(half,0,w-half,h);renderer.render(scene,rightEye);
 renderer.setScissorTest(false);
}
function resize(){
 if(!renderer)return;
 const w=innerWidth,h=innerHeight;renderer.setSize(w,h,false);
 const aspect=(w/2)/h;
 [headCamera,leftEye,rightEye].forEach(function(c){c.aspect=aspect;c.updateProjectionMatrix();});
}
function frame(){requestAnimationFrame(frame);const dt=Math.min(.04,clock.getDelta());readHead();update(dt);render();}
function setup(){
 renderer=new T.WebGLRenderer({canvas:canvas,antialias:false,alpha:false,powerPreference:"high-performance"});
 renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,1.25));renderer.setSize(innerWidth,innerHeight,false);
 scene=new T.Scene();
 scene.add(new T.HemisphereLight(0xe9f7ff,0x526047,1.55));
 const sun=new T.DirectionalLight(0xfff0d6,1.25);sun.position.set(-10,22,12);scene.add(sun);
 const fill=new T.DirectionalLight(0xb7d8ff,.45);fill.position.set(9,8,-14);scene.add(fill);
 headCamera=new T.PerspectiveCamera(88,1,.05,160);
 leftEye=new T.PerspectiveCamera(88,1,.05,160);rightEye=new T.PerspectiveCamera(88,1,.05,160);
 scene.add(headCamera);scene.add(leftEye);scene.add(rightEye);
 player={x:0,y:0,z:21};buildHands();buildZone(level);
 const oldFur=localStorage.getItem("bearFur"),oldWrap=localStorage.getItem("bearWrap");
 if(oldFur)setFur(parseInt(oldFur,10),oldWrap?parseInt(oldWrap,10):0xc7ad6c);
 clock=new T.Clock();resize();window.addEventListener("resize",resize,{passive:true});requestAnimationFrame(frame);
}
function setMoveFromPointer(e){
 const r=$("joystick").getBoundingClientRect(),cx=r.left+r.width/2,cy=r.top+r.height/2,lim=r.width*.32;
 let dx=e.clientX-cx,dy=e.clientY-cy,d=Math.hypot(dx,dy);
 if(d>lim){dx=dx/d*lim;dy=dy/d*lim;}
 moveX=dx/lim;moveY=dy/lim;$("stick").style.transform="translate("+dx+"px,"+dy+"px)";
}
let stickId=null;
$("joystick").addEventListener("pointerdown",function(e){stickId=e.pointerId;$("joystick").setPointerCapture(e.pointerId);setMoveFromPointer(e);e.preventDefault();});
$("joystick").addEventListener("pointermove",function(e){if(stickId===e.pointerId)setMoveFromPointer(e);});
function releaseStick(e){if(stickId!==e.pointerId)return;stickId=null;moveX=moveY=0;$("stick").style.transform="translate(0,0)";}
$("joystick").addEventListener("pointerup",releaseStick);$("joystick").addEventListener("pointercancel",releaseStick);
$("jump").addEventListener("pointerdown",function(e){e.preventDefault();jump();});
$("attack").addEventListener("pointerdown",function(e){e.preventDefault();attack();});
$("use").addEventListener("pointerdown",function(e){e.preventDefault();usePortal();});
$("pause").addEventListener("click",function(){paused=!paused;$("pause").textContent=paused?"▶":"Ⅱ";});
$("recenter").addEventListener("click",function(){
 if(window.BearHead&&window.BearHead.recenter)window.BearHead.recenter();
 fallbackBase=null;fallbackYaw=0;fallbackPitch=0;say("Направление взгляда установлено");
});
$("play").addEventListener("click",function(){
 if(window.BearHead&&window.BearHead.recenter)window.BearHead.recenter();
 started=true;paused=false;$("start").style.display="none";$("gameControls").style.display="block";say("Голова управляет обзором. Ищи голубые осколки.");
});
$("restart").addEventListener("click",function(){
 level=0;player.x=0;player.y=0;player.z=21;buildZone(0);$("endPanel").style.display="none";$("gameControls").style.display="block";started=true;
});
document.querySelectorAll("[data-fur]").forEach(function(button){
 button.addEventListener("click",function(){setFur(parseInt(button.getAttribute("data-fur"),16),parseInt(button.getAttribute("data-wrap"),16));say("Облик медведя изменён");});
});
function pointerLook(e){
 if(!started||paused)return;
 if(lastPointer===null){lastPointer={x:e.clientX,y:e.clientY};return;}
 const dx=e.clientX-lastPointer.x,dy=e.clientY-lastPointer.y;lastPointer={x:e.clientX,y:e.clientY};
 fallbackYaw-=dx*.006;fallbackPitch=Math.max(-1.1,Math.min(1.1,fallbackPitch-dy*.005));
}
canvas.addEventListener("pointerdown",function(e){lastPointer={x:e.clientX,y:e.clientY};});
canvas.addEventListener("pointermove",pointerLook);
canvas.addEventListener("pointerup",function(){lastPointer=null;});
canvas.addEventListener("pointercancel",function(){lastPointer=null;});
window.addEventListener("deviceorientation",function(e){
 if(!e||e.alpha===null||e.beta===null)return;
 if(fallbackBase===null)fallbackBase={a:e.alpha,b:e.beta};
 fallbackYaw=T.MathUtils.degToRad(e.alpha-fallbackBase.a);
 fallbackPitch=T.MathUtils.degToRad((e.beta-fallbackBase.b)*-.8);
},{passive:true});
window.handleVrInput=function(key,down){
 if(key==="forward")keys.forward=down;
 else if(key==="back")keys.back=down;
 else if(key==="left")keys.left=down;
 else if(key==="right")keys.right=down;
 else if(!down){
  if(key==="attack")attack();
  else if(key==="jump")jump();
  else if(key==="action"){
   if(distanceTo(0,-27)<4.4)usePortal();
   else if(guardian&&guardian.alive&&distanceTo(guardian.root.position.x,guardian.root.position.z)<3.5)attack();
   else{autoWalk=!autoWalk;say(autoWalk?"Автоходьба включена":"Автоходьба выключена");}
  }
 }
};
try{setup();}catch(error){console.error(error);$("quest").textContent="Не удалось запустить 3D-графику: "+error.message;}
})();