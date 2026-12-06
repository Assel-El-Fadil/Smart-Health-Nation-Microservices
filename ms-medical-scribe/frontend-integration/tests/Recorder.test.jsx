import {describe,it,expect,vi,beforeEach,afterEach} from 'vitest';
import {renderHook,act,cleanup,waitFor} from '@testing-library/react';
import {useMedicalRecorder} from '../useMedicalRecorder';
let stopTrack,media,audioDuration;
class FakeRecorder {
 static isTypeSupported(type){return type==='audio/webm';}
 constructor(){this.state='inactive';this.mimeType='audio/webm';media=this;}
 start(){this.state='recording';}pause(){this.state='paused';this.onpause?.();}resume(){this.state='recording';this.onresume?.();}
 stop(){this.state='inactive';this.ondataavailable?.({data:new Blob(['audio-fictif'],{type:'audio/webm'})});this.onstop?.();}
}
class FakeAudio {
 constructor(){this.duration=audioDuration;this.src='';}
 load(){if(this.src)queueMicrotask(()=>this.onloadedmetadata?.());}
 removeAttribute(){this.src='';}
}
beforeEach(()=>{audioDuration=4;stopTrack=vi.fn();Object.defineProperty(navigator,'mediaDevices',{configurable:true,value:{getUserMedia:vi.fn(async()=>({getTracks:()=>[{stop:stopTrack}]}))}});vi.stubGlobal('MediaRecorder',FakeRecorder);vi.stubGlobal('Audio',FakeAudio);vi.stubGlobal('AudioContext',undefined);vi.stubGlobal('cancelAnimationFrame',vi.fn());URL.createObjectURL=vi.fn(()=> 'blob:test');URL.revokeObjectURL=vi.fn();});
afterEach(()=>{cleanup();vi.unstubAllGlobals();});
async function recorded(){const hook=renderHook(()=>useMedicalRecorder({onError:vi.fn()}));await act(()=>hook.result.current.start());await act(()=>hook.result.current.stop());await waitFor(()=>expect(hook.result.current.state).toBe('stopped'));return hook;}
it('demarre, pause, reprend, arrete et valide un audio reecoutable',async()=>{const {result}=renderHook(()=>useMedicalRecorder({onError:vi.fn()}));await act(()=>result.current.start());expect(result.current.state).toBe('recording');act(()=>result.current.pause());expect(media.state).toBe('paused');expect(result.current.state).toBe('paused');act(()=>result.current.resume());expect(result.current.state).toBe('recording');await act(()=>result.current.stop());await waitFor(()=>expect(result.current.state).toBe('stopped'));expect(result.current.blob.size).toBeGreaterThan(0);expect(result.current.seconds).toBe(4);expect(result.current.url).toBe('blob:test');expect(stopTrack).toHaveBeenCalled();});
it('permission refusee devient une erreur recuperable',async()=>{navigator.mediaDevices.getUserMedia.mockRejectedValue(Object.assign(new Error('refus'),{name:'NotAllowedError'}));const error=vi.fn();const {result}=renderHook(()=>useMedicalRecorder({onError:error}));await act(()=>result.current.start());expect(result.current.state).toBe('error');expect(error).toHaveBeenCalledWith(expect.stringContaining('Permission microphone refusée'));navigator.mediaDevices.getUserMedia.mockResolvedValue({getTracks:()=>[{stop:stopTrack}]});await act(()=>result.current.start());expect(result.current.state).toBe('recording');});
it('arrete les pistes a la fermeture',async()=>{const {result,unmount}=renderHook(()=>useMedicalRecorder({onError:vi.fn()}));await act(()=>result.current.start());unmount();expect(stopTrack).toHaveBeenCalled();});
it('reenregistre apres arret sans recharger ni garder les anciens morceaux',async()=>{const {result}=await recorded();await act(()=>result.current.start());expect(result.current.state).toBe('recording');expect(result.current.blob).toBeNull();await act(()=>result.current.stop());await waitFor(()=>expect(result.current.state).toBe('stopped'));expect(await result.current.blob.text()).toBe('audio-fictif');});
it('conserve le fichier apres un echec de transcription et autorise un nouvel essai',async()=>{const {result}=await recorded();const original=result.current.blob;act(()=>result.current.beginUpload());expect(result.current.state).toBe('uploading');act(()=>result.current.beginTranscription());expect(result.current.state).toBe('transcribing');act(()=>result.current.failTranscription());expect(result.current.state).toBe('error');expect(result.current.blob).toBe(original);expect(result.current.canTranscribe).toBe(true);act(()=>result.current.beginUpload());act(()=>result.current.beginTranscription());act(()=>result.current.completeTranscription());expect(result.current.state).toBe('transcribed');});
it('un enregistrement termine ne peut pas etre repris comme une pause',async()=>{const {result}=await recorded();act(()=>result.current.resume());expect(result.current.state).toBe('stopped');});
it('un fichier de duree zero ne devient jamais transcribable',async()=>{
 vi.useFakeTimers();audioDuration=0;const error=vi.fn();try{const {result}=renderHook(()=>useMedicalRecorder({onError:error}));await act(()=>result.current.start());await act(()=>result.current.stop());await act(async()=>{await vi.advanceTimersByTimeAsync(10001);});expect(result.current.state).toBe('error');expect(result.current.blob).toBeNull();expect(result.current.canTranscribe).toBe(false);expect(error).toHaveBeenCalledWith(expect.stringContaining('durée audio'));}finally{vi.useRealTimers();}
});
