export const plans = [
[180,"Data Science","HCI","SWT","Proseminar","DSA","GBS"],
[120,"Betriebssysteme","Proseminar","Data Science","HCI","SWEETS+Exercism","Algebra"],
[180,"Lineare Algebra","DSA","GBS","SWT","Prog I"],
[180,"Programmieren I","Software-Technik","Verteilte Systeme","Data Science","DSA","GBS"],
[90,"Programmieren I","Verteilte Systeme","SWT","HCI","SWEETS+Exercism","Algebra"],
[90,"DSA","Verteilte Systeme","GBS","SWT","SWEETS+Exercism"],
[180,"Lineare Algebra","Betriebssysteme","Verteilte Systeme","HCI","Prog I"]
] as const
export const blank=()=>({a:0,b:0,bed:'23:15',wake:'07:00',sport:0,flags:[] as string[]})
export type Entry=ReturnType<typeof blank>
export function score(day:string,d:Entry){
 const [goal,...tasks]=plans[new Date(day+'T12:00').getDay()]
 const has=(k:string)=>Number(d.flags.includes(k))
 const count=(k:string)=>d.flags.filter(x=>x.startsWith(k)).length
 const earned=40*(Math.min(goal,d.a)+Math.min(goal,d.b))+goal*(5*count('g')+10*count('t')/(tasks.length-4))
 const factor=[60,70,80,90,100,105,110][Math.ceil(6*earned/(100*goal))]
 function time(s:string){const [h,m]=s.split(':').map(Number);return h*60+m}
 const bed=time(d.bed),wake=time(d.wake)
 const part=(n:number)=>Math.max(0,1000-Math.round(Math.abs(n)*1000/180))
 const clock=(n:number)=>part(Math.min(Math.abs(n),1440-Math.abs(n)))
 const quality=Math.floor((2*part((wake-bed+1440)%1440-465)+clock(bed-1395)+clock(wake-420))/4)
 const raw=Math.round(42*earned/goal)+Math.round(1.5*quality)+(d.sport===0?0:d.sport===1&&!has('recent')?750:1500)+1800*has('clean')+250*count('h')
 const corrected=Math.floor(raw*factor/100)
 const stable=!!has('clean')&&d.a+d.b>=60&&corrected>=6000
 const extra=[5,5,5,5,3,3,3,3,1].reduce((v,x,i)=>v+x*has('b'+i),0)
 return {stable,total:Math.max(0,corrected+(stable?100*Math.min(10,extra):0)-300*count('m'))/100,minutes:d.a+d.b}
}
