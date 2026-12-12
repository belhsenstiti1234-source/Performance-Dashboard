import assert from 'node:assert/strict'
import {plans,blank,score} from './score.ts'
for(let i=0;i<7;i++){
 const day='2026-12-'+String(i+6).padStart(2,'0')
 const [goal,...tasks]=plans[i]
 const d={...blank(),a:goal,b:goal,sport:2,flags:['g0','g1','t0','clean','h0','h1','h2','h3','b0','b1','b2']}
 if(tasks.length===6)d.flags.push('t1')
 assert.equal(score(day,d).total,120)
 d.flags.push('m0')
 assert.equal(score(day,d).total,117)
 d.flags=d.flags.filter(x=>x!=='clean')
 assert.equal(score(day,d).stable,false)
 assert.equal(score(day,blank()).total,9)
}
