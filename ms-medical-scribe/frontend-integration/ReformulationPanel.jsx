import React,{useState} from 'react';
import Modal from './Modal';
import {reportFields} from './ClinicalDocument';
const improvements=[['IMPROVE_WRITING','Améliorer la rédaction'],['MAKE_CONCISE','Rendre le texte plus concis'],['EXPAND_WORDING','Détailler la rédaction, sans information nouvelle'],['FIX_TERMINOLOGY_GRAMMAR','Corriger la terminologie et la grammaire']];
export default function ReformulationPanel({initialSection='',currentDraft={},onClose,onGenerate,onApply,proposal,busy,error}){
 const [options,setOptions]=useState(['IMPROVE_WRITING']);
 const section=initialSection||null,fields=section?[section]:Object.keys(reportFields);
 const contradiction=options.includes('MAKE_CONCISE')&&options.includes('EXPAND_WORDING'),invalid=!options.length||contradiction;
 function toggle(value){setOptions(values=>values.includes(value)?values.filter(v=>v!==value):[...values,value]);}
 const changed=!!proposal&&fields.some(key=>proposal.current[key]!==proposal.proposed[key]);
 const generate=()=>{if(!invalid&&!busy)onGenerate(options,section);};
 return <Modal title={section?'Reformuler : '+reportFields[section]:'Reformuler tout le compte rendu'} id="rewrite-title" onClose={onClose} busy={busy} wide>
  <div className="scribe-modal-content">
   {!section&&<p>Vous allez demander une nouvelle rédaction de l'ensemble du compte rendu. Vos modifications actuelles ne seront pas remplacées sans votre accord.</p>}
   <p>Améliorez la formulation en conservant les faits et les corrections médicales.</p>
   <fieldset className="scribe-rewrite-options" disabled={busy}><legend>Que souhaitez-vous améliorer ?</legend><p className="scribe-rewrite-help">Vous pouvez sélectionner plusieurs améliorations.</p>{improvements.map(([value,label])=><label key={value}><input type="checkbox" checked={options.includes(value)} onChange={()=>toggle(value)}/>{label}</label>)}</fieldset>
   {contradiction&&<p role="alert" className="scribe-error">Choisissez entre rendre le texte plus concis et détailler la rédaction. Les autres améliorations restent sélectionnées.</p>}
   {error&&<div role="alert" className="scribe-error">La reformulation n'a pas pu être effectuée. Votre texte a été conservé.<p>{error}</p><button onClick={generate} disabled={busy||invalid}>Réessayer</button></div>}
   {busy&&<p role="status" className="scribe-loading">Reformulation en cours… Votre texte reste conservé.</p>}
   {proposal?<>{!changed&&<p role="status" className="scribe-notice">Aucune modification proposée. Le texte actuel a été conservé.</p>}<div className="scribe-comparison"><section><h3>Version actuelle</h3>{fields.map(key=><section key={key}><h4>{reportFields[key]}</h4><p>{proposal.current[key]||'Non précisé'}</p></section>)}</section><section><h3>Version reformulée</h3>{fields.map(key=><section key={key} className={proposal.current[key]!==proposal.proposed[key]?'changed':''}><h4>{reportFields[key]}</h4><p>{proposal.proposed[key]||'Non précisé'}</p></section>)}</section></div><p className="scribe-muted">La structure et les faits doivent être vérifiés par le médecin avant application.</p></>:<section className="scribe-rewrite-source"><h3>Texte actuel</h3>{fields.map(key=><section key={key}><h4>{reportFields[key]}</h4><p>{currentDraft[key]||'Non précisé'}</p></section>)}</section>}
  </div>
  <footer className="scribe-modal-actions">{proposal?<><button disabled={busy||!changed} onClick={onApply}>Appliquer cette reformulation</button><button className="scribe-secondary" disabled={busy} onClick={onClose}>Conserver mon texte</button></>:<button disabled={busy||invalid} onClick={generate}>Générer la reformulation</button>}<button className="scribe-text-button" disabled={busy} onClick={onClose}>Annuler</button></footer>
 </Modal>;
}
