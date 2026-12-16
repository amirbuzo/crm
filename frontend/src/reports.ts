import {Component,inject,OnInit,OnDestroy,Input} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {HttpClient} from '@angular/common/http';
import {firstValueFrom} from 'rxjs';
type Row=Record<string,any>;
interface Definition{id:string;title:string;group:string;description:string;legacyAsset:string;}
interface Report{id:string;title:string;description:string;columns:{key:string;label:string;numeric:boolean}[];rows:Row[];summary:Row;chart:{label:string;value:number}[];total:number;page:number;size:number;}
interface Field{name:string;reference?:string;}
interface Resource{name:string;columns:Field[];}
@Component({selector:'crm-reports',standalone:true,imports:[CommonModule,FormsModule],templateUrl:'./reports.html'})
export class Reports implements OnInit,OnDestroy {
  @Input() lookups:Record<string,Row[]>={};@Input() catalog:Resource[]=[];
  http=inject(HttpClient);definitions:Definition[]=[];selected?:Definition;data?:Report;clients:Row[]=[];users:Row[]=[];error='';busy=false;from='';to='';clientId='';userId='';recordId='';q='';page=0;sort='';direction='asc';
  change=()=>{const id=decodeURIComponent(location.hash.split('/')[2]||'');if(id&&this.definitions.some(d=>d.id===id)&&id!==this.selected?.id)this.select(id,false);};
  async ngOnInit(){window.addEventListener('hashchange',this.change);try{this.definitions=await firstValueFrom(this.http.get<Definition[]>('/api/reports/catalog'));this.clients=(await firstValueFrom(this.http.get<any>('/api/records/clients?size=100'))).items;this.users=(await firstValueFrom(this.http.get<any>('/api/records/users?size=100'))).items;const id=location.hash.split('/')[2];if(id&&this.definitions.some(d=>d.id===id))await this.select(id,false);}catch(e){this.fail(e);}}
  ngOnDestroy(){window.removeEventListener('hashchange',this.change);}
  groups(){return [...new Set(this.definitions.map(d=>d.group))];}
  group(group:string){return this.definitions.filter(d=>d.group===group);}
  async select(id:string,hash=true){this.selected=this.definitions.find(d=>d.id===id);this.page=0;this.sort='';this.q='';this.recordId='';this.data=undefined;if(id==='finishing_contracts'){this.from=new Date().toISOString().slice(0,10);this.to=new Date(Date.now()+30*86400000).toISOString().slice(0,10);}else{this.from='';this.to='';}if(hash)location.hash='/reports/'+encodeURIComponent(id);await this.run();}
  params(format='json'){const p=new URLSearchParams({format,page:String(this.page),size:'25',q:this.q,direction:this.direction});for(const [k,v]of Object.entries({from:this.from,to:this.to,clientId:this.clientId,userId:this.userId,recordId:this.recordId,sort:this.sort}))if(v)p.set(k,v);return p.toString();}
  fail(e:any){this.error=e.error?.message||e.message||'Could not load report';}
  referenceFor(key:string){const name=key.replace(/[^a-z0-9]/gi,'').toLowerCase();for(const resource of this.catalog){const field=resource.columns.find(f=>f.name.replace(/[^a-z0-9]/gi,'').toLowerCase()===name&&f.reference);if(field?.reference)return field.reference;}const aliases:Row={clientid:'clients',client_id:'clients',userid:'users',user_id:'users',aimid:'aims',aim_id:'aims',claimid:'claims',claim_id:'claims',priorityid:'priorities',cityid:'cities',stateid:'states',categoryid:'interactioncategories',currencyid:'currency',contracttypeid:'contracttypes',businessTypeId:'bussinesstypes'};return aliases[key]||aliases[name];}
  get visibleColumns(){return this.data?.columns.filter(column=>column.key.toLowerCase()!=='id'&&!/(?:^|_)(?:record)?id$/i.test(column.key)||!!this.referenceFor(column.key))||[];}
  displayCell(row:Row,key:string){const value=row[key];if(value==null||value==='')return '—';const reference=this.referenceFor(key);if(!reference)return this.format(value);const match=(this.lookups[reference]||[]).find(item=>String(item['id'])===String(value));return match?(match['label']||match['clientname']||match['name']||match['description']||match['aimdescription']||match['claimdescription']||match['bussinesstype']||match['priorityname']||match['code']||'Unnamed record'):'Unavailable';}
  async run(){if(!this.selected)return;this.busy=true;this.error='';try{this.data=await firstValueFrom(this.http.get<Report>(`/api/reports/${this.selected.id}?${this.params()}`));}catch(e){this.data=undefined;this.fail(e);}finally{this.busy=false;}}
  async filter(){this.page=0;await this.run();}
  async order(key:string){this.direction=this.sort===key&&this.direction==='asc'?'desc':'asc';this.sort=key;await this.run();}
  async download(){if(!this.selected)return;try{const blob=await firstValueFrom(this.http.get(`/api/reports/${this.selected.id}?${this.params('csv')}`,{responseType:'blob'}));const url=URL.createObjectURL(blob);const a=document.createElement('a');a.href=url;a.download=this.selected.id+'.csv';a.click();URL.revokeObjectURL(url);}catch(e){this.fail(e);}}
  print(){window.print();}
  all(){this.selected=undefined;this.data=undefined;location.hash='/reports';}
  keys(row:Row){return Object.keys(row);}
  format(value:any){return typeof value==='number'?new Intl.NumberFormat(undefined,{maximumFractionDigits:2}).format(value):value??'—';}
  bar(value:number){const max=Math.max(1,...(this.data?.chart.map(c=>Number(c.value))||[]));return Math.max(0,Number(value)/max*100);}
}
