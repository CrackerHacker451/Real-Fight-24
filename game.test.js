const test=require('node:test'),assert=require('node:assert/strict')
const {play,server}=require('./server')
function room(){
 const a=play({action:'create',name:'Lalit'},1000)
 const b=play({action:'join',code:a.code,name:'Nova'},1000)
 const act=(p,action,t=1000,data={})=>play({key:p.key,code:p.code,action,...data},t)
 act(a,'start')
 return {a,b,act}
}
test('tag, cooldown, repair, elimination and privacy',()=>{
 const {a,b,act}=room()
 assert.throws(()=>act(a,'tag',1000,{badge:a.badge}))
 const hit=t=>act(a,'tag',t,{badge:b.badge})
 assert.equal(hit(4000).players[1].hp,75)
 assert.throws(()=>hit(4500))
 const {task}=act(b,'task',5000)
 assert.equal(act(b,'solve',6000,{answer:task}).players[1].hp,100)
 for(const t of [7000,10000,13000])hit(t)
 const end=hit(16000)
 assert.equal(end.result,'Lalit wins')
 assert.ok(!JSON.stringify(end).includes(b.key))
 assert.throws(()=>act(b,'tag',17000,{badge:a.badge}))
})
test('final minute and timeout',()=>{
 const {a,b,act}=room()
 for(let t=31000;t<=271000;t+=30000)for(const p of [a,b])act(p,'poll',t)
 assert.equal(act(b,'tag',272000,{badge:a.badge}).players[0].hp,50)
 assert.equal(act(a,'poll',301000).result,'Nova wins')
})
test('disconnect forfeit and invalid session',()=>{
 const {a,b,act}=room()
 assert.throws(()=>act({...a,key:'fake'},'poll'))
 act(b,'poll',30000)
 assert.equal(act(b,'poll',47000).result,'Nova wins')
})
test('camera decoder on synthetic frames',()=>{
 const src=require('fs').readFileSync('index.html','utf8').split('<script>')[1].split('</script>')[0]
 new Function(src)
 const read=new Function(src.slice(src.indexOf('function read('),src.indexOf('async function request'))+';return read')()
 for(const n of [1000,4231,9999])for(const d of [6,10,17]){
  const data=new Uint8Array(240*240*4).fill(230)
  for(let y=0;y<240;y++)for(let x=0;x<240;x++){
   const i=Math.floor((x-122)/d)+4,j=Math.floor((y-119)/d)+4
   if(i<0||i>7||j<0||j>7)continue
   if(!i||!j||i===7||j===7||(i>1&&i<6&&j>1&&j<6&&((32768+n)>>((j-2)*4+i-2)&1)))data[(y*240+x)*4+1]=20
  }
  assert.equal(read(data),n)
 }
 assert.equal(read(new Uint8Array(240*240*4)),undefined)
})
test('HTTP lobby',async t=>{
 server.listen(0,'127.0.0.1');await require('node:events').once(server,'listening')
 t.after(()=>server.close())
 const url='http://127.0.0.1:'+server.address().port
 assert.match(await (await fetch(url)).text(),/Real Fight/)
 const r=await fetch(url+'/game',{method:'POST',headers:{'Content-Type':'application/json'},body:JSON.stringify({action:'create',name:'Test'})})
 assert.equal((await r.json()).phase,'waiting')
})
test('critical health unlocks reverse repair',()=>{
 const {a,b,act}=room()
 for(const t of [1000,4000])act(a,'tag',t,{badge:b.badge})
 const {task,reverse}=act(b,'task',4500)
 assert.equal(reverse,true)
 assert.equal(act(b,'solve',6000,{answer:[...task].reverse()}).players[1].hp,75)
 assert.throws(()=>act(b,'task',7000))
})
test('only a waiting host can add bots and bots allow a starting grace period',()=>{
 const {botLoop}=require('./server')
 const a=play({action:'create',name:'Host'},1000)
 const b=play({action:'join',name:'Guest',code:a.code},1000)
 const act=(p,action,now=1000)=>play({action,code:a.code,key:p.key},now)
 assert.throws(()=>act(b,'add_bots'),/lobby host/)
 assert.equal(act(a,'add_bots').players.length,6)
 act(a,'start')
 assert.throws(()=>act(a,'add_bots'),/lobby host/)
 botLoop(4999)
 assert.ok(act(a,'poll',4999).players.every(p=>p.hp===100))
 botLoop(5000)
 assert.ok(act(a,'poll',5000).players.some(p=>p.hits>0))
})
