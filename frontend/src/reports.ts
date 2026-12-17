import {Component,inject,OnInit,OnDestroy,Input} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {HttpClient} from '@angular/common/http';
import {firstValueFrom} from 'rxjs';
import {TranslatePipe} from './i18n';
type Row=Record<string,any>;
interface Definition{id:string;title:string;group:string;description:string;legacyAsset:string;}
interface Report{id:string;title:string;description:string;columns:{key:string;label:string;numeric:boolean}[];rows:Row[];summary:Row;chart:{label:string;value:number}[];total:number;page:number;size:number;}
interface OptionPage{items:Row[];total:number;page:number;size:number;totalPages:number;hasNext:boolean;hasPrevious:boolean;}
interface Field{name:string;reference?:string;}
interface Resource{name:string;columns:Field[];}
@Component({selector:'crm-reports',standalone:true,imports:[CommonModule,FormsModule,TranslatePipe],templateUrl:'./reports.html'})
export class Reports implements OnInit,OnDestroy {
  @Input() lookups:Record<string,Row[]>={};@Input() catalog:Resource[]=[];
  http=inject(HttpClient);definitions:Definition[]=[];selected?:Definition;data?:Report;legacyPriorityChart:{label:string;value:number}[]=[];clients:Row[]=[];users:Row[]=[];clientSearch='';ownerSearch='';optionTimers:Record<string,ReturnType<typeof setTimeout>|undefined>={};optionVersions:Record<string,number>={client:0,owner:0};error='';busy=false;from='';to='';clientId='';userId='';recordId='';q='';page=0;sort='';direction='asc';
  change=()=>{const id=decodeURIComponent(location.hash.split('/')[2]||'');if(id&&this.definitions.some(d=>d.id===id)&&id!==this.selected?.id)this.select(id,false);};
  async ngOnInit(){window.addEventListener('hashchange',this.change);try{this.definitions=await firstValueFrom(this.http.get<Definition[]>('/api/reports/catalog'));await Promise.all([this.searchOptions('clients',''),this.searchOptions('owners','')]);const id=location.hash.split('/')[2];if(id&&this.definitions.some(d=>d.id===id))await this.select(id,false);}catch(e){this.fail(e);}}
  ngOnDestroy(){window.removeEventListener('hashchange',this.change);for(const timer of Object.values(this.optionTimers))clearTimeout(timer);}
  groups(){return [...new Set(this.definitions.map(d=>d.group))];}
  group(group:string){return this.definitions.filter(d=>d.group===group);}
  async select(id:string,hash=true){this.selected=this.definitions.find(d=>d.id===id);this.page=0;this.sort='';this.q='';this.recordId='';this.data=undefined;this.legacyPriorityChart=[];if(id==='finishing_contracts'){this.from=new Date().toISOString().slice(0,10);this.to=new Date(Date.now()+30*86400000).toISOString().slice(0,10);}else{this.from='';this.to='';}if(hash)location.hash='/reports/'+encodeURIComponent(id);await this.run();}
  params(format='json'){const p=new URLSearchParams({format,page:String(this.page),size:'25',q:this.q,direction:this.direction});for(const [k,v]of Object.entries({from:this.from,to:this.to,clientId:this.clientId,userId:this.userId,recordId:this.recordId,sort:this.sort}))if(v)p.set(k,v);return p.toString();}
  searchOptions(type:'clients'|'owners',q:string){const key=type==='clients'?'client':'owner';if(key==='client')this.clientSearch=q;else this.ownerSearch=q;clearTimeout(this.optionTimers[key]);const version=this.optionVersions[key]=(this.optionVersions[key]||0)+1;this.optionTimers[key]=setTimeout(async()=>{try{const params=new URLSearchParams({type,q,page:'0',size:'20'});const result=await firstValueFrom(this.http.get<OptionPage>('/api/reports/options?'+params));if(this.optionVersions[key]!==version)return;if(key==='client')this.clients=result.items;else this.users=result.items;}catch(e){if(this.optionVersions[key]===version)this.fail(e);}},220);}
  chooseOption(type:'clients'|'owners',label:string){const options=type==='clients'?this.clients:this.users;const match=options.find(row=>String(row['label']||row['clientname']||`${row['name']||''} ${row['surname']||''}`).trim().toLowerCase()===label.trim().toLowerCase());if(type==='clients'){this.clientId=match?String(match['id']):'';if(match)this.clientSearch=String(match['label']);}else{this.userId=match?String(match['id']):'';if(match)this.ownerSearch=String(match['label']);}if(match||!label.trim())this.filter();}
  fail(e:any){this.error=e.error?.message||e.message||'Could not load report';}
  referenceFor(key:string){const name=key.replace(/[^a-z0-9]/gi,'').toLowerCase();for(const resource of this.catalog){const field=resource.columns.find(f=>f.name.replace(/[^a-z0-9]/gi,'').toLowerCase()===name&&f.reference);if(field?.reference)return field.reference;}const aliases:Row={clientid:'clients',client_id:'clients',userid:'users',user_id:'users',aimid:'aims',aim_id:'aims',claimid:'claims',claim_id:'claims',priorityid:'priorities',cityid:'cities',stateid:'states',categoryid:'interactioncategories',currencyid:'currency',contracttypeid:'contracttypes',businessTypeId:'bussinesstypes'};return aliases[key]||aliases[name];}
  get visibleColumns(){return this.data?.columns.filter(column=>column.key.toLowerCase()!=='id'&&!/(?:^|_)(?:record)?id$/i.test(column.key)||!!this.referenceFor(column.key))||[];}
  displayCell(row:Row,key:string){const value=row[key];if(value==null||value==='')return '—';const reference=this.referenceFor(key);if(!reference)return this.format(value);const match=(this.lookups[reference]||[]).find(item=>String(item['id'])===String(value));return match?(match['label']||match['clientname']||match['name']||match['description']||match['aimdescription']||match['claimdescription']||match['bussinesstype']||match['priorityname']||match['code']||'Unnamed record'):'Unavailable';}
  async run(){if(!this.selected)return;this.busy=true;this.error='';try{const selected=this.selected;const current=this.http.get<Report>(`/api/reports/${selected.id}?${this.params()}`);if(selected.id==='client_type'){const [report,priority]=await Promise.all([firstValueFrom(current),firstValueFrom(this.http.get<Report>(`/api/reports/client_priority?${this.params()}`))]);this.data=report;this.legacyPriorityChart=priority.chart;}else{this.data=await firstValueFrom(current);this.legacyPriorityChart=[];}}catch(e){this.data=undefined;this.legacyPriorityChart=[];this.fail(e);}finally{this.busy=false;}}
  async filter(){this.page=0;await this.run();}
  async order(key:string){this.direction=this.sort===key&&this.direction==='asc'?'desc':'asc';this.sort=key;await this.run();}
  async download(){if(!this.selected)return;try{const blob=await firstValueFrom(this.http.get(`/api/reports/${this.selected.id}?${this.params('csv')}`,{responseType:'blob'}));const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download=this.selected.id+'.csv';a.click();URL.revokeObjectURL(url);}catch(e){this.fail(e);}}
  print(){window.print();}
  all(){this.selected=undefined;this.data=undefined;location.hash='/reports';}
  keys(row:Row){return Object.keys(row);}
  format(value:any){return typeof value==='number'?new Intl.NumberFormat(undefined,{maximumFractionDigits:2}).format(value):value??'—';}
  bar(value:number){const max=Math.max(1,...(this.data?.chart.map(c=>Number(c.value))||[]));return Math.max(0,Number(value)/max*100);}
  pieGradient(points:{label:string;value:number}[]){const colors=['#4f46e5','#0e7490','#d97706','#dc5260','#64748b','#7c3aed','#059669','#db2777'];const total=points.reduce((sum,point)=>sum+Math.max(0,Number(point.value)||0),0);if(!total)return '#e8edf4';let at=0;const stops=points.map((point,index)=>{const start=at;at+=Math.max(0,Number(point.value)||0)/total*100;return `${colors[index%colors.length]} ${start.toFixed(2)}% ${at.toFixed(2)}%`;});return `conic-gradient(${stops.join(',')})`;}
  pieTotal(points:{label:string;value:number}[]){return points.reduce((sum,point)=>sum+Number(point.value||0),0);}
  pieColor(index:number){return ['#4f46e5','#0e7490','#d97706','#dc5260','#64748b','#7c3aed','#059669','#db2777'][index%8];}
}
