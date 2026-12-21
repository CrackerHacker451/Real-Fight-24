const http = require('node:http')
const {randomInt, randomUUID} = require('node:crypto')
const fs = require('node:fs')
const rooms = new Map()
const pick = () => randomInt(1000,10000)
function check(ok,message){ if(!ok) throw Error(message) }
function tick(r,now){
  if(r.phase==='done') return
  r.players=r.players.filter(p=>{
    if(p.isBot) return true
    if(now-p.last<45000) return true
    if(r.phase==='waiting') return false
    p.hp=0
    return true
  })
  const alive=r.players.filter(p=>p.hp)
  if(!alive.some(p=>p.id===r.host)) r.host=alive[0]?.id
  if(r.phase!=='live') return
  if(alive.length<=1 || now>=r.end){
    r.phase='done'
    const score=p=>p.hp*1000+p.hits
    alive.sort((a,b)=>score(b)-score(a))
    r.result=!alive.length || (alive[1] && score(alive[0])===score(alive[1]))?'Draw':alive[0].name+' wins'
  }
}
function botLoop(now=Date.now()){
  for(const r of rooms.values()){
    if(r.phase!=='live') continue
    tick(r,now)
    if(r.phase!=='live')continue
    const alive=r.players.filter(p=>p.hp)
    const bots=alive.filter(p=>p.isBot)
    for(const bot of bots){
      if(!bot.hp)continue
      bot.last=now
      if(bot.hp<100 && now>=bot.next && !bot.task){
        bot.next=now+30000
        bot.hp=Math.min(100,bot.hp+25)
        r.event=bot.name+' recovered health'
      }
      if(now>=bot.ready && alive.length>1){
        const targets=alive.filter(q=>q!==bot && q.hp)
        if(targets.length){
          const target=targets[randomInt(targets.length)]
          bot.ready=now+3500
          const damage=r.end-now<=60000?50:25
          target.hp=Math.max(0,target.hp-damage)
          bot.hits++
          r.event=bot.name+(target.hp?' tagged ':' eliminated ')+target.name
        }
      }
    }
    tick(r,now)
  }
}
function play({action,code,key,name,badge,answer},now=Date.now()){
  let r=rooms.get(code),p
  if(action==='create'||action==='join'){
    check(typeof name==='string' && /^[A-Za-z0-9_-]{1,16}$/.test(name),'Use 1–16 letters, digits, _ or -')
    if(action==='create'){
      check(rooms.size<500,'Server busy')
      do code=String(randomInt(100000,1000000)); while(rooms.has(code))
      r={players:[],phase:'waiting',event:'Waiting for players'}
      rooms.set(code,r)
    }
    check(r,'Room not found')
    tick(r,now)
    check(r.phase==='waiting' && r.players.length<24,'Room full or started')
    check(!r.players.some(q=>q.name.toLowerCase()===name.toLowerCase()),'Name taken')
    let id
    do id=pick(); while(r.players.some(q=>q.id===id))
    p={id,name,hp:100,hits:0,key:randomUUID(),last:now,ready:0,next:0}
    r.players.push(p)
    r.host??=id
  }else if(action==='add_bots'){
    check(r,'Room expired')
    tick(r,now)
    p=r.players.find(q=>q.key===key)
    check(p,'Session expired')
    check(p.id===r.host && r.phase==='waiting','Only the lobby host can add bots')
    const botNames=['Viper-Bot','Ghost-Bot','Shadow-Bot','Rex-Bot']
    for(const bName of botNames){
      if(r.players.length>=24) break
      if(r.players.some(q=>q.name.toLowerCase()===bName.toLowerCase())) continue
      let id; do id=pick(); while(r.players.some(q=>q.id===id))
      r.players.push({id,name:bName,hp:100,hits:0,key:'bot-'+randomUUID(),last:now,ready:0,next:0,isBot:true})
    }
    r.event='AI Bots added'
  }else{
    check(r,'Room expired')
    tick(r,now)
    p=r.players.find(q=>q.key===key)
    check(p,'Session expired')
    p.last=now
    if(action==='leave'){
      p.hp=0
      if(r.phase==='waiting') r.players=r.players.filter(q=>q!==p)
    }else if(action==='start'){
      check(r.host===p.id && r.phase==='waiting' && r.players.length>=2,'Host needs at least two players')
      r.phase='live'
      r.end=now+300000
      for(const bot of r.players.filter(q=>q.isBot))bot.ready=now+4000
      r.event='Round started'
    }else if(action!=='poll'){
      check(p.hp && r.phase==='live','Round inactive')
      if(action==='tag'){
        check(now>=p.ready,'Recharging')
        p.ready=now+2500
        const q=r.players.find(q=>q.id===badge)
        check(q && q!==p && q.hp,'Badge unavailable')
        const damage=r.end-now<=60000?50:25
        q.hp=Math.max(0,q.hp-damage)
        p.hits++
        r.event=p.name+(q.hp?' tagged ':' eliminated ')+q.name
      }else if(action==='task'){
        check(now>=p.next,'Mission cooling down')
        check(p.hp<100,'Already at full health')
        p.next=now+30000
        p.task={reverse:p.hp<=50,seq:Array.from({length:5},()=>randomInt(4)),until:now+12000}
      }else if(action==='solve'){
        const t=p.task
        p.task=null
        check(t && now<t.until && JSON.stringify(answer)===JSON.stringify(t.reverse?[...t.seq].reverse():t.seq),'Mission failed')
        p.hp=Math.min(100,p.hp+25)
        r.event=p.name+' recovered health'
      }else throw Error('Unknown action')
    }
  }
  r.updated=now
  tick(r,now)
  return {code,key:p.key,badge:p.id,host:r.host===p.id,phase:r.phase,event:r.event,result:r.result,
    left:Math.max(0,(r.end||now)-now),cool:Math.max(0,p.ready-now),next:Math.max(0,p.next-now),
    reverse:p.task?.reverse,task:p.task?.until>now?p.task.seq:null,players:r.players.map(({name,hp,hits,id})=>({name,hp,hits,badge:id})),me:p.name}
}
const server=http.createServer(async(req,res)=>{
  res.setHeader('Cache-Control','no-store')
  if(req.url==='/' && req.method==='GET'){
    res.setHeader('Content-Type','text/html; charset=utf-8')
    return res.end(fs.readFileSync(__dirname+'/index.html'))
  }
  if(req.url!=='/game'||req.method!=='POST'||req.headers['content-type']!=='application/json'){
    res.writeHead(404);return res.end()
  }
  res.setHeader('Content-Type','application/json')
  try{
    let body=''
    for await(const chunk of req){body+=chunk;check(body.length<=2048,'Request too large')}
    res.end(JSON.stringify(play(JSON.parse(body))))
  }catch(e){res.end(JSON.stringify({error:e.message}))}
})
if(require.main===module){
  setInterval(()=>botLoop(),1000)
  setInterval(()=>{for(const [code,r] of rooms) if(Date.now()-r.updated>1800000)rooms.delete(code)},60000).unref()
  server.listen(process.env.PORT||3000)
}
module.exports={play,server,botLoop}
