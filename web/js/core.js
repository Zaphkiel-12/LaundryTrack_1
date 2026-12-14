const flow=['RECEIVED','WASHING','DRYING','FOLDING','READY','COMPLETED'];
const now=()=>new Date().toLocaleString();
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const tag=s=>`<b class="tag ${s}">${s}</b>`;
const db={
 customers:[{name:'Maria Santos',mobile:'09170000001',address:'Binan',active:true},{name:'Juan Cruz',mobile:'09170000002',address:'Santa Rosa',active:true}],
 services:[{name:'Wash, dry and fold',unit:'kg',price:45,active:true},{name:'Dry cleaning',unit:'piece',price:150,active:true},{name:'Comforter',unit:'kg',price:200,active:true}],
 orders:[
  {no:'LT-2026-00001',customer:'Maria Santos',service:'Wash, dry and fold',qty:6,total:240,status:'RECEIVED',pay:'UNPAID',history:[]},
  {no:'LT-2026-00002',customer:'Maria Santos',service:'Wash, dry and fold',qty:3,total:135,status:'RECEIVED',pay:'UNPAID',history:[]}],
 users:[{email:'admin',password:'admin123',role:'admin',name:'Shop Admin'},{email:'maria@example.com',password:'maria1234',role:'customer',name:'Maria Santos'}],
 inventory:[{item:'Detergent',unit:'bottles',stock:18,reorder:5},{item:'Plastic bags',unit:'packs',stock:3,reorder:5},{item:'Softener',unit:'bottles',stock:0,reorder:5}]
};
const KEY='lt_db', SKEY='lt_session';
try{const s=JSON.parse(localStorage.getItem(KEY)); if(s) Object.assign(db,s);}catch(e){}
const save=()=>{try{localStorage.setItem(KEY,JSON.stringify(db))}catch(e){}};
let admin=false, me='', page='Dashboard', q='';
const act={}, views={};
const isActive=o=>!['COMPLETED','CANCELLED'].includes(o.status);
const myOrders=()=>admin?db.orders:db.orders.filter(o=>o.customer===me);
const match=(...a)=>a.join(' ').toLowerCase().includes(q.toLowerCase());
const btn=(label,name,coll,item)=>`<button onclick="run('${name}','${coll}',${db[coll].indexOf(item)})">${label}</button>`;
const top=(add,label)=>`<div class="row"><input id="s" placeholder="Search" value="${esc(q)}" oninput="q=this.value;render()">${add?`<button onclick="run('${add}')">${label}</button>`:''}</div>`;
const table=(heads,rows)=>`<div class="scroll"><table><tr>${heads.map(h=>`<th>${h}</th>`).join('')}</tr>${rows.map(r=>`<tr>${r.map(c=>`<td>${c}</td>`).join('')}</tr>`).join('')||`<tr><td colspan="${heads.length}">Nothing to show yet.</td></tr>`}</table></div>`;
const peso=n=>'\u20b1'+n;

function form(title,fields){return new Promise(res=>{
 const d=document.getElementById('dlg');
 d.innerHTML=`<form><h3>${esc(title)}</h3>${Object.entries(fields).map(([k,v],n)=>`<label>${esc(k)}${Array.isArray(v)?`<select name="f${n}">${v.map(o=>`<option>${esc(o)}</option>`).join('')}</select>`:`<input name="f${n}" value="${esc(v)}" required>`}</label>`).join('')}<div class="row"><button>OK</button><button type="button" class="ghost" id="xx">Cancel</button></div></form>`;
 let done=false; const end=v=>{if(done)return;done=true;d.close();res(v)};
 d.querySelector('form').onsubmit=e=>{e.preventDefault();const o={};Object.keys(fields).forEach((k,n)=>o[k]=e.target['f'+n].value.trim());end(o)};
 d.querySelector('#xx').onclick=()=>end(null); d.oncancel=()=>end(null);
 d.showModal();});}
function show(title,html){const d=document.getElementById('dlg');
 d.innerHTML=`<h3>${esc(title)}</h3><div>${html}<button id="xx">Close</button></div>`;
 d.querySelector('#xx').onclick=()=>d.close(); d.showModal();}

async function run(name,coll,i){try{await act[name](coll?db[coll][i]:undefined)}catch(e){console.error(e)} save(); render();}
function go(p){page=p;q='';render();}
function render(){
 const nav=admin?['Dashboard','Customers','Services','Orders','Status','Payments','Inventory']:['Orders','Status'];
 side.innerHTML='<h2>LaundryTrack</h2>'+nav.map(n=>`<a href="#" class="${n===page?'on':''}" onclick="go('${n}');return false">${n}</a>`).join('')+`<p class="who">${esc(me)}<small>${admin?'Admin':'Customer'}</small></p><a href="#" onclick="logout();return false">Log out</a>`;
 document.getElementById('page').innerHTML=`<h1>${page==='Orders'&&!admin?'My orders':page}</h1>`+views[page]();
 const s=document.getElementById('s'); if(s&&q){s.focus();s.setSelectionRange(q.length,q.length)}}
function enter(u){admin=u.role==='admin';me=u.name;page=admin?'Dashboard':'Orders';q='';
 try{localStorage.setItem(SKEY,u.email)}catch(e){}
 login.close();register.close();site.hidden=true;app.hidden=false;render();}
function logout(){try{localStorage.removeItem(SKEY)}catch(e){} app.hidden=true;site.hidden=false;scrollTo(0,0);}
