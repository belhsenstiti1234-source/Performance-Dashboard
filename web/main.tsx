/// <reference types="vite/client" />
import React,{useEffect,useState} from 'react'
import {createRoot} from 'react-dom/client'
import {createClient} from '@supabase/supabase-js'
import {blank,plans,score,type Entry} from './score'
import './style.css'
const url=import.meta.env.VITE_SUPABASE_URL,key=import.meta.env.VITE_SUPABASE_PUBLISHABLE_KEY
const db=url&&key?createClient(url,key):null
type Row={day:string,data:Entry,revision:number}
function App(){
 const [user,U]=useState(''),[msg,M]=useState('')
 useEffect(()=>{const sub=db?.auth.onAuthStateChange((_,s)=>U(s?.user.id||''))
 return ()=>sub?.data.subscription.unsubscribe()},[])
 if(!db)return <section>Supabase fehlt. Bitte die Einrichtung in web/README.md abschließen.</section>
 if(user)return <Dashboard key={user} user={user}/>
 return <form onSubmit={async e=>{
 e.preventDefault()
 const f=new FormData(e.currentTarget)
 const {error}=await db.auth.signInWithPassword({email:String(f.get('email')),password:String(f.get('password'))})
 M(error?'Anmeldung fehlgeschlagen. Prüfe Zugangsdaten und Verbindung.':'')
 }}><h1>Performance Dashboard</h1><section><label>E-Mail<input type="email" name="email" required/></label><label>Passwort<input type="password" name="password" required/></label><button>Anmelden</button>{msg}</section></form>
}
function Dashboard({user}:{user:string}){
 const [rows,R]=useState<Row[]>([]),[status,S]=useState('Lade Einträge …'),[ready,L]=useState(false)
 const [day,D]=useState(()=>new Date().toLocaleDateString('sv-SE'))
 const [draft,E]=useState<Row|null>(null),[busy,B]=useState(false),[msg,M]=useState('')
 useEffect(()=>{
 let seq=0,alive=true
 async function refresh(){
 const ticket=++seq
 const {data,error}=await db!.from('daily_entries').select('day,data,revision').eq('owner_id',user).order('day',{ascending:false}).limit(1000)
 if(!alive||seq!==ticket)return
 if(error){S('Abruf fehlgeschlagen · Daten eventuell veraltet');return}
 R(data);L(true);S('Abgerufen um '+new Date().toLocaleTimeString('de-DE'))
 }
 const ch=db!.channel('days-'+user).on('postgres_changes',{event:'*',schema:'public',table:'daily_entries',filter:'owner_id=eq.'+user},refresh).subscribe(s=>{if(s==='SUBSCRIBED')refresh()})
 refresh()
 const timer=setInterval(refresh,60000)
 window.addEventListener('focus',refresh)
 return ()=>{alive=false;clearInterval(timer);window.removeEventListener('focus',refresh);void db!.removeChannel(ch)}
 },[user])
 const current=rows.find(x=>x.day===day)??{day,data:blank(),revision:0}
 const row=draft??current,d=row.data, conflict=!!draft&&row.revision!==current.revision
 const update=(patch:Partial<Entry>)=>{E({...row,data:{...d,...patch}});M('')}
 const [goal,a,b,g,h,...auto]=plans[new Date(day+'T12:00').getDay()]
 const result=score(day,d)
 function check(id:string,title:string){
 return <label key={id}><input type="checkbox" checked={d.flags.includes(id)} onChange={e=>update({flags:e.target.checked?[...d.flags,id]:d.flags.filter(x=>x!==id)})}/>{title}</label>}
 function group(k:string,names:string[]){return names.map((x,i)=>check(k+i,x))}
 function select(value:string){if(value&&(!draft||confirm('Ungespeicherte Eingaben verwerfen?'))){D(value);E(null);M('')}}
 async function save(){
 if(!draft||busy||conflict)return
 B(true)
 try{
 const table=db!.from('daily_entries')
 const query=row.revision?table.update({data:d,revision:row.revision+1}).eq('owner_id',user).eq('day',day).eq('revision',row.revision):table.insert({owner_id:user,day,data:d})
 const {data,error}=await query.select('day,data,revision').single()
 if(error){M('Speichern nicht bestätigt. Verbindung und aktuellen Stand prüfen.');return}
 R(old=>[data,...old.filter(x=>x.day!==day)].sort((x,y)=>y.day.localeCompare(x.day)));E(null);M('Gespeichert ✓')
 }finally{B(false)}
 }
 return <><header><small>PERFORMANCE / DAILY</small><button disabled={busy} onClick={()=>{if(!draft||confirm('Eingaben verwerfen?'))db!.auth.signOut({scope:'local'})}}>Abmelden</button></header>
 <h1>Tag erfassen</h1><small>{status}</small>
 <form onSubmit={e=>{e.preventDefault();void save()}}>
 <fieldset disabled={!ready||busy}>
 <input aria-label="Datum" type="date" required value={day} onChange={e=>select(e.target.value)}/>
 <section><h2>Deep Work · je {goal} min</h2>
 {(['a','b'] as const).map((k,i)=><label key={k}>{i?b:a}<input type="number" min="0" max="1000" value={d[k]||''} placeholder="0" onChange={e=>update({[k]:Number(e.target.value)})} required={false}/></label>)}
 {group('g',['Gemini · '+g,'Gemini · '+h])}{group('t',auto.map(x=>'Automation · '+x))}</section>
 <section><h2>Schlaf & Bewegung</h2>
 {(['bed','wake'] as const).map(k=><label key={k}>{k==='bed'?'Schlafen':'Aufstehen'}<input type="time" required value={d[k]} onChange={e=>update({[k]:e.target.value})}/></label>)}
 <label>Sport<select value={d.sport} onChange={e=>update({sport:+e.target.value})}>{['Kein Sport','Leicht','Intensiv'].map((x,i)=><option value={i} key={x}>{x}</option>)}</select></label>
 {check('recent','Gestern oder vorgestern intensiv trainiert')}{check('clean','Clean · kein Nikotin, Rauchen oder Vapen')}</section>
 <section><h2>Abendroutine</h2>{group('h',['Kleidung, Rucksack & Frühstück vorbereitet','Journal & Lernplan aktualisiert','Geschirr gespült','Körperpflege'])}</section>
 <section><h2>Bonus · nur bei stabilem Tag</h2>{group('b',['Informatik-Skill 1 h +5','Wiederholung 1 h +5','Hörbuch & Quiz 1 h +5','Mathe oder Logik gelöst +5','Allgemeinwissen & Quiz +3','Zusatzübung +3','Sauna +3','Networking 10 min +3','Persönliche Routine +1'])}
 <h2>Malus · je −3</h2>{group('m',['Über 30 min mit Planen verloren','Persönliche Grenze überschritten','Zeit durch Scrollen verloren','Impulsiv Geld ausgegeben'])}</section>
 </fieldset>
 <footer><strong>{Number.isFinite(result.total)?result.total.toFixed(2):'–'} %</strong> · {result.stable?'Stabil':'Instabil'} <button disabled={!draft||busy||conflict}>{busy?'Speichere …':'Speichern'}</button>
 <div role="status">{msg}{conflict&&<> Dieser Tag wurde geändert. <button type="button" onClick={()=>select(day)}>Serverstand laden</button></>}</div></footer></form>
 <section><h2>Verlauf</h2>{!rows.length&&'Noch keine geladenen Einträge.'}
 {rows.slice(0,30).map(x=><button className="day" disabled={busy} key={x.day} onClick={()=>{select(x.day);window.scrollTo(0,0)}}>{x.day} · {x.data.a+x.data.b} min <b>{score(x.day,x.data).total.toFixed(2)} %</b></button>)}</section></>
}
createRoot(document.getElementById('root')!).render(<App/>)
