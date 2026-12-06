import {useEffect,useRef,useState} from 'react';
export const RECORDER_STATES=Object.freeze(['idle','requesting_permission','recording','paused','stopped','uploading','transcribing','transcribed','error']);
const moves={idle:['requesting_permission','error'],requesting_permission:['recording','error','idle'],recording:['paused','stopped','error'],paused:['recording','stopped','error'],stopped:['requesting_permission','uploading','error','idle'],uploading:['transcribing','error','stopped'],transcribing:['transcribed','error'],transcribed:['uploading','requesting_permission','idle','error'],error:['requesting_permission','uploading','idle','stopped']};
export function useMedicalRecorder({maxSeconds=1800,maxBytes=20971520,onError}) {
 const [state,setState]=useState('idle'),[seconds,setSeconds]=useState(0),[blob,setBlob]=useState(null),[url,setUrl]=useState(''),[validating,setValidating]=useState(false);
 const canvas=useRef(null),recorder=useRef(null),stream=useRef(null),context=useRef(null),frame=useRef(0),parts=useRef([]),clock=useRef(null),elapsed=useRef(0),mounted=useRef(true),size=useRef(0),phase=useRef('idle'),generation=useRef(0),finalizing=useRef(false),failed=useRef(false),validationCleanup=useRef(null),stopTimeout=useRef(null);
 const fail=useRef(onError);useEffect(()=>{fail.current=onError;},[onError]);
 function transition(next){if(phase.current!==next&&!moves[phase.current]?.includes(next))return false;phase.current=next;if(mounted.current)setState(next);return true;}
 function cleanup(){cancelAnimationFrame(frame.current);stream.current?.getTracks().forEach(t=>t.stop());stream.current=null;context.current?.close().catch(()=>{});context.current=null;const c=canvas.current;try{c?.getContext('2d')?.clearRect(0,0,c.width,c.height);}catch{} }
 function clearValidation(){validationCleanup.current?.();validationCleanup.current=null;clearTimeout(stopTimeout.current);stopTimeout.current=null;}
 function freezeClock(){if(clock.current!==null){elapsed.current+=(performance.now()-clock.current)/1000;clock.current=null;}if(mounted.current)setSeconds(elapsed.current);}
 function reportError(message){failed.current=true;freezeClock();cleanup();transition('error');if(mounted.current){setValidating(false);fail.current(message);}}
 useEffect(()=>{mounted.current=true;return()=>{mounted.current=false;generation.current++;clearValidation();const r=recorder.current;if(r){r.ondataavailable=r.onstop=r.onpause=r.onresume=r.onerror=null;if(r.state!=='inactive')r.stop();}cleanup();};},[]);
 useEffect(()=>{if(!blob){setUrl('');return;}const u=URL.createObjectURL(blob);setUrl(u);return()=>URL.revokeObjectURL(u);},[blob]);
 useEffect(()=>{if(state!=='recording')return;const t=setInterval(()=>{const total=elapsed.current+(clock.current===null?0:(performance.now()-clock.current)/1000);setSeconds(total);if(total>=maxSeconds)stop();},200);return()=>clearInterval(t);},[state,maxSeconds]);
 function verifyAudio(audio,measured,token){
  return new Promise((resolve,reject)=>{
   const player=new Audio(),u=URL.createObjectURL(audio);let done=false;
   const finish=(e,d)=>{if(done)return;done=true;clearTimeout(timer);player.onloadedmetadata=player.ondurationchange=player.onseeked=player.onerror=null;player.removeAttribute('src');player.load();URL.revokeObjectURL(u);validationCleanup.current=null;e?reject(e):resolve(d);};
   const check=()=>{const d=player.duration;if(Number.isFinite(d)&&d>0.01){if(d>maxSeconds+1)return finish(new Error('La durée audio dépasse la limite.'));finish(null,d);}else if(d===Infinity&&measured>0){try{player.currentTime=1e10;}catch{}}};
   const timer=setTimeout(()=>finish(new Error('La durée audio ne peut pas être vérifiée. Réenregistrez la dictée.')),10000);
   validationCleanup.current=()=>finish(new Error('Vérification audio interrompue.'));player.preload='metadata';player.onloadedmetadata=check;player.ondurationchange=check;player.onseeked=check;player.onerror=()=>finish(new Error('Le fichier enregistré ne peut pas être lu. Réenregistrez la dictée.'));player.src=u;player.load();
  });
 }
 async function start(){
  if(!['idle','stopped','transcribed','error'].includes(phase.current)||finalizing.current)return;
  if(!navigator.mediaDevices?.getUserMedia||!window.MediaRecorder){reportError('Microphone indisponible. Utilisez localhost ou HTTPS et un navigateur compatible.');return;}
  const token=++generation.current;clearValidation();cleanup();transition('requesting_permission');setBlob(null);setSeconds(0);setValidating(false);failed.current=false;parts.current=[];size.current=0;elapsed.current=0;clock.current=null;
  try{
   const media=await navigator.mediaDevices.getUserMedia({audio:true});if(!mounted.current||token!==generation.current){media.getTracks().forEach(t=>t.stop());return;}
   stream.current=media;const mime=['audio/webm;codecs=opus','audio/webm','audio/mp4','audio/ogg;codecs=opus','audio/ogg'].find(t=>MediaRecorder.isTypeSupported(t));if(!mime)throw new Error('Aucun format audio compatible avec ce navigateur.');
   const r=new MediaRecorder(media,{mimeType:mime});recorder.current=r;
   r.ondataavailable=e=>{if(token!==generation.current)return;if(e.data.size){parts.current.push(e.data);size.current+=e.data.size;if(size.current>maxBytes){reportError('La dictée dépasse la taille autorisée. Réenregistrez une dictée plus courte.');if(r.state!=='inactive')r.stop();}}};
   r.onpause=()=>{if(token!==generation.current)return;freezeClock();transition('paused');};
   r.onresume=()=>{if(token!==generation.current)return;clock.current=performance.now();transition('recording');};
   r.onstop=async()=>{
    if(token!==generation.current)return;clearTimeout(stopTimeout.current);freezeClock();cleanup();finalizing.current=false;
    if(!mounted.current||failed.current)return;
    const audio=new Blob(parts.current,{type:r.mimeType||mime});
    if(audio.size<1||audio.size>maxBytes){reportError('Enregistrement vide ou trop volumineux.');return;}
    setValidating(true);
    try{const duration=await verifyAudio(audio,elapsed.current,token);if(!mounted.current||token!==generation.current)return;setBlob(audio);setSeconds(duration);transition('stopped');}
    catch(e){if(mounted.current&&token===generation.current)reportError(e.message);}
    finally{if(mounted.current&&token===generation.current)setValidating(false);}
   };
   r.onerror=()=>{reportError('Enregistrement interrompu. Veuillez réessayer.');if(r.state!=='inactive')r.stop();};
   const AudioCtx=window.AudioContext||window.webkitAudioContext;
   if(AudioCtx){context.current=new AudioCtx();await context.current.resume();const analyser=context.current.createAnalyser();analyser.fftSize=256;context.current.createMediaStreamSource(media).connect(analyser);const values=new Uint8Array(analyser.fftSize);
    const draw=()=>{const c=canvas.current;if(c){analyser.getByteTimeDomainData(values);const ctx=c.getContext('2d');if(ctx){ctx.clearRect(0,0,c.width,c.height);ctx.strokeStyle='#087b80';ctx.lineWidth=2;ctx.beginPath();values.forEach((v,i)=>{const x=i*c.width/(values.length-1),y=v*c.height/256;i?ctx.lineTo(x,y):ctx.moveTo(x,y);});ctx.stroke();}}frame.current=requestAnimationFrame(draw);};draw();
   }
   if(!mounted.current||token!==generation.current){cleanup();return;}
   r.start(1000);clock.current=performance.now();transition('recording');
  }catch(e){const message=e.name==='NotAllowedError'?'Permission microphone refusée. Autorisez le microphone dans le navigateur.':e.name==='NotFoundError'?'Aucun microphone disponible.':e.message;reportError(message);}
 }
 function pause(){const r=recorder.current;if(r?.state==='recording'){r.pause();freezeClock();transition('paused');}}
 function resume(){const r=recorder.current;if(r?.state==='paused'){clock.current=performance.now();r.resume();transition('recording');}}
 function stop(){const r=recorder.current;if(r&&r.state!=='inactive'&&!finalizing.current){finalizing.current=true;freezeClock();setValidating(true);stopTimeout.current=setTimeout(()=>{if(finalizing.current){finalizing.current=false;reportError('Le navigateur ne finalise pas le fichier audio. Réenregistrez.');}},10000);r.stop();}}
 function reset(){if(['recording','paused','requesting_permission','uploading','transcribing'].includes(phase.current)||finalizing.current)return;generation.current++;clearValidation();cleanup();parts.current=[];setBlob(null);setSeconds(0);setValidating(false);elapsed.current=0;clock.current=null;transition('idle');}
 function beginUpload(){if(!blob?.size||validating)return false;transition('uploading');return true;}
 function beginTranscription(){transition('transcribing');}
 function completeTranscription(){transition('transcribed');}
 function failTranscription(){transition('error');}
 return {state,seconds,blob,url,canvas,validating,start,pause,resume,stop,reset,beginUpload,beginTranscription,completeTranscription,failTranscription,active:['requesting_permission','recording','paused','uploading','transcribing'].includes(state)||validating,canTranscribe:!!blob?.size&&!validating&&['stopped','transcribed','error'].includes(state)};
}