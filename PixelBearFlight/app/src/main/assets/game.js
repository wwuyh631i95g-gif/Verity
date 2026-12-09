(function(){
"use strict";
const $=id=>document.getElementById(id);
const canvas=$("game"),loading=$("loading"),toast=$("toast");
if(!window.THREE){loading.textContent="Не удалось загрузить 3D-движок.";return;}
const T=THREE;
const COLS=24,ROWS=41,CELL=3.78/ROWS,DEPTH=.72;
const pixelRows=[
"....KKKK........KKKK....",
"...KGGGKK......KKGGKK...",
"...KGLKKKKKKKKKKKKGKK...",
"...KGLKGGGGGGGGGGKGKK...",
"....KKKPPPpPPPPpPKKK....",
".....KPPPPPPPPpPPPK.....",
"......KGPpPGGpPPGK......",
"......KGpPPGGpPPGK......",
"......KGGGGGGGGGGK......",
"......KGKKKKKKKKGK......",
"......KGKLKKKLLKGK......",
"......KGKLLLLLLKGK......",
"......KGKLLLLLLKGK......",
"......KKKKKKKKKKKK......",
"......KKGKKKKKKGKK......",
"........................",
"......K..RRRRRR.RK......",
"......K.RRRRRRRRRK......",
"......KGRRWRWWRRRK......",
"......KGGWWRRWRGGK......",
"......KGGWRRRRRGGK......",
"......KGKLLRWLLKGK......",
"......KGKLLLLLLKGK......",
"......KGKLLLLLLKGK......",
"......KGKLLLLLLKGK......",
"......KGKLLLLLLKGK......",
".KKKK.KGKLLLLLLKGK..KKK.",
"KMMMK.KGKLLLLLLKGK.KMMMK",
"KMMMK.KGKLLLLLLKGK.KMMMK",
"KMMMK.KGKLLLLLLKGK.KMMMK",
".KKKK.KGKLLLLLLKGK..KKK.",
"......KGKLLLLLLKGK......",
"......KKKKLLLLLKGK......",
"......KKKKLLLLLKGK......",
".......KKKKKKKKKKK......",
".......KKKK..KKKK.......",
".......KKKK..KKKK.......",
".......KKKK..KKKKK......",
".......KKKK..KKKKK......",
".......KLKK..KKLKK......",
".......KKKK..KKKKK......"
];
const palette={
 K:0x050506,G:0x56b523,g:0x3a921d,P:0xa633aa,p:0xcc7ed0,
 L:0xcfe25d,R:0xe92330,W:0xf4f2ec,M:0xf3176f,Y:0xfad60a
};
let renderer,scene,camera,clock,character,player,paused=false,ready=false;
let yaw=0,pitch=.12,moveX=0,moveY=0,vertical=0,joyPointer=null,lookPointer=null,lastLookX=0,lastLookY=0;
let velocity=new T.Vector3(),toastTimer=0;
const clamp=(v,a,b)=>Math.max(a,Math.min(b,v));
function say(message){
 toast.textContent=message;toast.style.opacity="1";
 clearTimeout(toastTimer);toastTimer=setTimeout(()=>toast.style.opacity="0",1700);
}
function box(parent,w,h,d,x,y,z,material){
 const mesh=new T.Mesh(new T.BoxGeometry(w,h,d),material);
 mesh.position.set(x,y,z);parent.add(mesh);return mesh;
}
function makeCharacter(){
 const root=new T.Group();
 const symbols={};
 pixelRows.forEach((row,r)=>{
  for(let c=0;c<COLS;c++){
   const symbol=row[c];
   if(symbol&&symbol!=="."){
    if(!symbols[symbol])symbols[symbol]=[];
    symbols[symbol].push({x:(c-(COLS-1)/2)*CELL,y:(ROWS/2-r-.5)*CELL});
   }
  }
 });
 const cube=new T.BoxGeometry(CELL*.985,CELL*.985,DEPTH);
 Object.keys(symbols).forEach(symbol=>{
  const color=palette[symbol];
  const front=new T.MeshStandardMaterial({color:color,roughness:.78,metalness:0});
  const sideColor=new T.Color(color).multiplyScalar(.58);
  const side=new T.MeshStandardMaterial({color:sideColor,roughness:.86});
  const material=[side,side,side,side,front,side];
  const points=symbols[symbol];
  const mesh=new T.InstancedMesh(cube,material,points.length);
  const dummy=new T.Object3D();
  points.forEach((p,i)=>{
   dummy.position.set(p.x,p.y,0);
   dummy.updateMatrix();mesh.setMatrixAt(i,dummy.matrix);
  });
  mesh.instanceMatrix.needsUpdate=true;
  mesh.computeBoundingSphere();
  mesh.castShadow=false;mesh.receiveShadow=false;
  root.add(mesh);
 });
 const silhouette=[];
 pixelRows.forEach((row,r)=>{
  for(let c=0;c<COLS;c++)if(row[c]&&row[c]!==".")silhouette.push({x:(c-(COLS-1)/2)*CELL,y:(ROWS/2-r-.5)*CELL});
 });
 const back=new T.InstancedMesh(
  new T.BoxGeometry(CELL*.99,CELL*.99,.035),
  new T.MeshBasicMaterial({color:0x36777a}),silhouette.length
 );
 const dummy=new T.Object3D();
 silhouette.forEach((p,i)=>{
  dummy.position.set(p.x,p.y,-DEPTH/2-.025);
  dummy.updateMatrix();back.setMatrixAt(i,dummy.matrix);
 });
 back.instanceMatrix.needsUpdate=true;back.computeBoundingSphere();root.add(back);
 return root;
}
function makeRoom(){
 const room=new T.Group();
 const wall=new T.MeshStandardMaterial({color:0xfafcff,roughness:.94});
 const floorMat=new T.MeshStandardMaterial({color:0xf4f7fa,roughness:.96});
 const lineMat=new T.MeshBasicMaterial({color:0xe4eaf0});
 box(room,32,.34,32,0,-.17,0,floorMat);
 box(room,32,.28,32,0,12.22,0,wall);
 box(room,.3,12,32,-16,6,0,wall);
 box(room,.3,12,32,16,6,0,wall);
 box(room,32,12,.3,0,6,-16,wall);
 box(room,32,12,.3,0,6,16,wall);
 for(let i=-14;i<=14;i+=2){
  box(room,.018,.012,30,i,.012,0,lineMat);
  box(room,30,.012,.018,0,.012,i,lineMat);
 }
 const trim=new T.MeshStandardMaterial({color:0xe8eef3,roughness:.9});
 box(room,31.8,.12,.12,0,.12,-15.78,trim);
 box(room,31.8,.12,.12,0,.12,15.78,trim);
 box(room,.12,.12,31.8,-15.78,.12,0,trim);
 box(room,.12,.12,31.8,15.78,.12,0,trim);
 const panelMat=new T.MeshBasicMaterial({color:0xf0f5f9});
 for(let k=-1;k<=1;k++){
  box(room,2.4,.025,.12,k*7,11.98,-15.77,panelMat);
  box(room,.12,.025,2.4,-15.77,11.98,k*7,panelMat);
 }
 scene.add(room);
}
function setup(){
 renderer=new T.WebGLRenderer({canvas:canvas,antialias:true,alpha:false,powerPreference:"high-performance"});
 renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,1.25));
 renderer.setSize(innerWidth,innerHeight,false);
 renderer.setClearColor(0xf9fbff,1);
 if(T.sRGBEncoding!==undefined)renderer.outputEncoding=T.sRGBEncoding;
 renderer.shadowMap.enabled=false;
 scene=new T.Scene();
 scene.background=new T.Color(0xf9fbff);
 scene.fog=new T.Fog(0xf9fbff,32,58);
 camera=new T.PerspectiveCamera(54,innerWidth/innerHeight,.1,100);
 camera.position.set(0,7,8);
 scene.add(new T.HemisphereLight(0xffffff,0xcbd5df,1.55));
 const key=new T.DirectionalLight(0xffffff,1.25);key.position.set(-7,12,8);scene.add(key);
 const fill=new T.DirectionalLight(0xe4f0ff,.5);fill.position.set(8,7,-9);scene.add(fill);
 makeRoom();
 player=new T.Group();player.position.set(0,5,0);scene.add(player);
 character=makeCharacter();player.add(character);
 clock=new T.Clock();
 resize();window.addEventListener("resize",resize,{passive:true});
 ready=true;loading.style.display="none";say("Комната готова. Можно лететь!");
 cameraUpdate(1);
 requestAnimationFrame(loop);
}
function resize(){
 if(!renderer)return;
 camera.aspect=innerWidth/innerHeight;camera.updateProjectionMatrix();
 renderer.setPixelRatio(Math.min(window.devicePixelRatio||1,1.25));
 renderer.setSize(innerWidth,innerHeight,false);
}
function cameraUpdate(dt){
 const distance=7.3;
 const target=new T.Vector3(
  player.position.x+Math.sin(yaw)*distance,
  player.position.y+2.0+pitch*4.3,
  player.position.z+Math.cos(yaw)*distance
 );
 camera.position.lerp(target,Math.min(1,dt*5.2));
 camera.lookAt(player.position.x,player.position.y+.04,player.position.z);
 character.rotation.y=yaw;
}
function update(dt){
 const forwardX=-Math.sin(yaw),forwardZ=-Math.cos(yaw);
 const rightX=Math.cos(yaw),rightZ=-Math.sin(yaw);
 const targetX=(rightX*moveX+forwardX*moveY)*5.2;
 const targetZ=(rightZ*moveX+forwardZ*moveY)*5.2;
 const targetY=vertical*4.1;
 const smoothing=Math.min(1,dt*4.8);
 velocity.x+=(targetX-velocity.x)*smoothing;
 velocity.y+=(targetY-velocity.y)*smoothing;
 velocity.z+=(targetZ-velocity.z)*smoothing;
 player.position.x=clamp(player.position.x+velocity.x*dt,-12.7,12.7);
 player.position.y=clamp(player.position.y+velocity.y*dt,1.95,9.9);
 player.position.z=clamp(player.position.z+velocity.z*dt,-12.7,12.7);
 character.rotation.z+=( -moveX*.10-character.rotation.z)*Math.min(1,dt*5);
 character.rotation.x+=( moveY*.045-character.rotation.x)*Math.min(1,dt*5);
 $("altValue").textContent=player.position.y.toFixed(1);
}
function loop(){
 requestAnimationFrame(loop);
 const dt=Math.min(.04,clock.getDelta());
 if(!paused&&ready){update(dt);cameraUpdate(dt);}
 renderer.render(scene,camera);
}
function joyMove(e){
 const r=$("joystick").getBoundingClientRect();
 const cx=r.left+r.width/2,cy=r.top+r.height/2,limit=r.width*.32;
 let dx=e.clientX-cx,dy=e.clientY-cy,len=Math.hypot(dx,dy);
 if(len>limit){dx=dx/len*limit;dy=dy/len*limit;}
 $("stick").style.transform="translate("+dx+"px,"+dy+"px)";
 moveX=dx/limit;moveY=-dy/limit;
}
const joy=$("joystick");
joy.addEventListener("pointerdown",e=>{
 joyPointer=e.pointerId;joy.setPointerCapture(e.pointerId);joyMove(e);e.preventDefault();
});
joy.addEventListener("pointermove",e=>{if(joyPointer===e.pointerId)joyMove(e);});
function releaseJoy(e){
 if(joyPointer!==e.pointerId)return;
 joyPointer=null;moveX=moveY=0;$("stick").style.transform="translate(0,0)";
}
joy.addEventListener("pointerup",releaseJoy);
joy.addEventListener("pointercancel",releaseJoy);
canvas.addEventListener("pointerdown",e=>{
 if(e.clientX<innerWidth*.35||e.clientY>innerHeight-125)return;
 lookPointer=e.pointerId;lastLookX=e.clientX;lastLookY=e.clientY;
 canvas.setPointerCapture(e.pointerId);e.preventDefault();
});
canvas.addEventListener("pointermove",e=>{
 if(lookPointer!==e.pointerId||paused)return;
 const dx=e.clientX-lastLookX,dy=e.clientY-lastLookY;
 yaw-=dx*.006;pitch=clamp(pitch+dy*.004,-.36,.62);
 lastLookX=e.clientX;lastLookY=e.clientY;
});
function releaseLook(e){if(lookPointer===e.pointerId)lookPointer=null;}
canvas.addEventListener("pointerup",releaseLook);
canvas.addEventListener("pointercancel",releaseLook);
function bindVertical(id,value){
 const button=$(id);
 button.addEventListener("pointerdown",e=>{
  button.setPointerCapture(e.pointerId);vertical=value;e.preventDefault();
 });
 const stop=e=>{if(button.hasPointerCapture(e.pointerId))button.releasePointerCapture(e.pointerId);vertical=0;};
 button.addEventListener("pointerup",stop);
 button.addEventListener("pointercancel",stop);
 button.addEventListener("lostpointercapture",()=>{vertical=0;});
}
bindVertical("up",1);bindVertical("down",-1);
function reset(){
 player.position.set(0,5,0);velocity.set(0,0,0);
 yaw=0;pitch=.12;moveX=moveY=vertical=0;
 $("stick").style.transform="translate(0,0)";
 cameraUpdate(1);say("Полет начат заново");
}
$("pause").addEventListener("click",()=>{
 paused=!paused;$("panel").style.display=paused?"flex":"none";
 if(!paused)clock.getDelta();
});
$("resume").addEventListener("click",()=>{
 paused=false;$("panel").style.display="none";clock.getDelta();
});
$("reset").addEventListener("click",()=>{
 reset();paused=false;$("panel").style.display="none";clock.getDelta();
});
document.addEventListener("contextmenu",e=>e.preventDefault());
document.addEventListener("visibilitychange",()=>{
 if(document.hidden){paused=true;$("panel").style.display="flex";}
});
try{setup();}catch(err){
 console.error(err);loading.textContent="Не удалось запустить 3D-сцену.";
}
})();