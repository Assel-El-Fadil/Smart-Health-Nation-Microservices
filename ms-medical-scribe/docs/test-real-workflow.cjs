// Uses only the explicitly fictional reference WAV. Never reads or prints an API key.
const fs=require('node:fs');const base='http://127.0.0.1:8015/api/v1/scribe';
let stage='configuration';let jobId;const summary={};
async function call(path,method='GET',body,headers={}){const r=await fetch(base+path,{method,headers:{...(body&&!(body instanceof FormData)?{'Content-Type':'application/json'}:{}),...headers},body:body?(body instanceof FormData?body:JSON.stringify(body)):undefined,signal:AbortSignal.timeout(300000)});const d=await r.json();if(!r.ok)throw Error('HTTP '+r.status);if(d.errorCode)throw Error(d.errorCode);return d;}
(async()=>{
 const cfg=await call('/configuration');if(cfg.aiMode!=='real')throw Error('REAL_MODE_REQUIRED');summary.multipleOptionsAvailable=!!cfg.features?.rewriteMultipleOptions;
 let job=await call('/jobs','POST',{patientIns:'INS-FICTIF-001',encounterId:'CONSULT-FICTIVE-001'});jobId=job.id;
 await call('/jobs/'+jobId+'/data-use','POST',{confirmed:true});await call('/jobs/'+jobId+'/recording-authorization','POST',{confirmed:true});
 stage='transcription';const wav=fs.readFileSync('target/reference-fictive.wav');const form=new FormData();form.append('audio',new Blob([wav],{type:'audio/wav'}),'reference-fictive.wav');form.append('durationSeconds',String((wav.length-44)/wav.readUInt32LE(28)));job=await call('/jobs/'+jobId+'/audio','POST',form);if(job.status!=='TRANSCRIBED'||!job.transcription?.trim())throw Error('TRANSCRIPTION_NOT_READY');summary.transcription='PASS';
 stage='generation';job=await call('/jobs/'+jobId+'/structure','POST');if(job.status!=='DRAFT_READY'||Object.keys(job.draft||{}).length!==9)throw Error('NINE_SECTIONS_REQUIRED');summary.generation='PASS';
 const saved=await call('/jobs/'+jobId);if(JSON.stringify(saved.draft)!==JSON.stringify(job.draft))throw Error('RELOAD_MISMATCH');summary.persistenceReload='PASS';
 // Only fictional clinical content is stored locally for the requested manual fidelity review.
 fs.writeFileSync('target/reference-real-result.json',JSON.stringify({jobId,transcription:job.transcription,draft:job.draft},null,2));
 stage='reformulation';if(!summary.multipleOptionsAvailable)throw Error('RESTART_BACKEND_FOR_MULTI_OPTIONS');
 const proposal=await call('/jobs/'+jobId+'/reformulate','POST',{currentDraft:job.draft,scope:'SECTION',section:'histoireMaladie',options:['IMPROVE_WRITING','FIX_TERMINOLOGY_GRAMMAR']});
 if((await call('/jobs/'+jobId)).version!==saved.version)throw Error('PROPOSAL_MODIFIED_JOB');summary.reformulation='PASS';
 for(const k of Object.keys(job.draft))if(k!=='histoire_clinique'&&proposal.proposed[k]!==job.draft[k])throw Error('UNSELECTED_SECTION_CHANGED');
 await call('/jobs/'+jobId+'/draft','PUT',proposal.proposed,{'If-Match':String(saved.version),'X-Scribe-Reformulation-Accepted':'true'});summary.save='PASS';
 stage='pdf';const pdf=await fetch(base+'/jobs/'+jobId+'/pdf');const bytes=Buffer.from(await pdf.arrayBuffer());if(!pdf.ok||bytes.subarray(0,4).toString()!=='%PDF')throw Error('PDF_INVALID');fs.writeFileSync('target/reference-real-draft.pdf',bytes);summary.pdf='PASS';
 console.log(JSON.stringify({jobId,...summary,published:false,validated:false}));
})().catch(e=>{console.log(JSON.stringify({jobId,...summary,failedStage:stage,reason:e.message,published:false,validated:false}));process.exitCode=1;});
