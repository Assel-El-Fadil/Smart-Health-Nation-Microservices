import React,{useEffect,useRef} from 'react';
export default function RecorderPanel({recorder,canRecord,onStart,onUpload,busy,locked,expired=false}){
 const resolvingDuration=useRef(false);
 useEffect(()=>{resolvingDuration.current=false;},[recorder.url]);
 function audioMetadata(event){
  const audio=event.currentTarget;
  if(!Number.isFinite(audio.duration)||audio.duration<=0){if(!resolvingDuration.current){resolvingDuration.current=true;try{audio.currentTime=1e10;}catch{}}}
  else if(resolvingDuration.current){resolvingDuration.current=false;audio.currentTime=0;}
 }
 const recording=recorder.state==='recording',paused=recorder.state==='paused',hasAudio=!!recorder.blob&&!!recorder.url,pending=recorder.validating||recorder.state==='requesting_permission';
 const seconds=Math.floor(recorder.seconds||0);const duration=`${Math.floor(seconds/60)}:${String(seconds%60).padStart(2,'0')}`;
 return <section className="scribe-dictation" aria-label="Dictée médicale"><div className="scribe-section-heading"><div><h2>Dictée et transcription</h2><p>Enregistrez votre dictée, puis relisez le texte obtenu.</p></div><span className="scribe-language">Français</span></div>
  <div className={`scribe-recorder ${recording?'recording':''}`}>
   {(recording||paused||pending)&&<><p role="status">{recorder.validating?'Vérification de la dictée…':pending?'Autorisez l’accès au microphone dans votre navigateur.':paused?'Dictée en pause':'Enregistrement en cours'}</p>{!pending&&<output aria-label="Durée de la dictée">{duration}</output>}</>}
   {!recording&&!paused&&!pending&&!hasAudio&&<p>{expired?'Ce brouillon temporaire n’est plus disponible.':locked?'Cette version est validée et ne peut plus être modifiée.':'Cliquez pour enregistrer votre dictée médicale.'}</p>}
   <canvas ref={recorder.canvas} width="640" height="64" hidden={!recording&&!paused} aria-label="Signal réel du microphone"/>
   {!pending&&recording&&<div className="scribe-actions"><button className="scribe-secondary" onClick={recorder.pause}>Pause</button><button onClick={recorder.stop}>Terminer la dictée</button></div>}
   {!pending&&paused&&<div className="scribe-actions"><button onClick={recorder.resume}>Reprendre</button><button className="scribe-secondary" onClick={recorder.stop}>Terminer la dictée</button></div>}
   {!pending&&!recording&&!paused&&hasAudio&&<><label className="scribe-audio-label">Écouter la dictée<audio aria-label="Écouter la dictée" controls src={recorder.url} onLoadedMetadata={audioMetadata} onDurationChange={audioMetadata}/></label><div className="scribe-actions">{!locked&&<button className="scribe-secondary" disabled={!!busy||!canRecord} onClick={onStart}>Recommencer</button>}{!locked&&<button disabled={!!busy||!canRecord} onClick={onUpload}>Transcrire la dictée</button>}</div></>}
   {!pending&&!recording&&!paused&&!hasAudio&&!locked&&<button disabled={!!busy||!canRecord} onClick={onStart}>Démarrer la dictée</button>}
  </div>
 </section>;
}