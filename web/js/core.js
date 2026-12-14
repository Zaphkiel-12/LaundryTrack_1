const flow=['RECEIVED','WASHING','DRYING','FOLDING','READY','COMPLETED'];
const now=()=>new Date().toLocaleString();
const esc=s=>String(s??'').replace(/[&<>"']/g,c=>({'&':'&amp;','<':'&lt;','>':'&gt;','"':'&quot;',"'":'&#39;'}[c]));
const tag=s=>`<b class="tag ${s}">${s}</b>`;
// Data now comes from the back end (MySQL) through /api. load() fills this object.
const db={customers:[],services:[],orders:[],inventory:[]};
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


async function api(method,path,body){
 let r;
 try{ r=await fetch('api/'+path,{method,headers:{'Content-Type':'application/json'},body:body===undefined?undefined:JSON.stringify(body),credentials:'same-origin'}); }
 catch(e){ throw new Error('Cannot reach the server. Open the site through NetBeans (http://localhost:8080/...), not by double-clicking the file.'); }
 let data=null; try{ data=await r.json(); }catch(e){}
 if(!r.ok) throw new Error((data&&data.error)||'Something went wrong ('+r.status+').');
 return data;
}
async function load(){
 const jobs=[api('GET','services'),api('GET','orders')];
 if(admin) jobs.push(api('GET','customers'),api('GET','inventory'));
 const [s,o,c,i]=await Promise.all(jobs);
 db.services=s; db.orders=o; db.customers=c||[]; db.inventory=i||[];
}
async function run(name,coll,i){
 try{ await act[name](coll?db[coll][i]:undefined); await load(); }
 catch(e){ alert(e.message); }
 render();
}
async function go(p){page=p;q='';try{await load()}catch(e){} render();}
function render(){
 const nav=admin?['Dashboard','Customers','Services','Orders','Status','Payments','Inventory']:['Orders','Status'];
 side.innerHTML='<h2>LaundryTrack</h2>'+nav.map(n=>`<a href="#" class="${n===page?'on':''}" onclick="go('${n}');return false">${n}</a>`).join('')+`<p class="who">${esc(me)}<small>${admin?'Admin':'Customer'}</small></p><a href="#" onclick="logout();return false">Log out</a>`;
 document.getElementById('page').innerHTML=`<h1>${page==='Orders'&&!admin?'My orders':page}</h1>`+views[page]();
 const s=document.getElementById('s'); if(s&&q){s.focus();s.setSelectionRange(q.length,q.length)}}
async function enter(u){admin=u.role==='admin';me=u.name;page=admin?'Dashboard':'Orders';q='';
 try{ await load(); }catch(e){ alert(e.message); return; }
 login.close();register.close();site.hidden=true;app.hidden=false;render();}
async function logout(){try{await api('POST','logout')}catch(e){}
 db.customers=[];db.services=[];db.orders=[];db.inventory=[];app.hidden=true;site.hidden=false;}
