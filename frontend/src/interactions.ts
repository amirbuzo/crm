import {Component,Input,Output,EventEmitter,inject,OnInit,OnChanges,SimpleChanges} from '@angular/core';
import {CommonModule} from '@angular/common';
import {FormsModule} from '@angular/forms';
import {HttpClient} from '@angular/common/http';
import {firstValueFrom} from 'rxjs';
import {Icon} from './icon';
import {legacyOptions} from './legacy-options';
import {TranslatePipe} from './i18n';
type Row=Record<string,any>;
type Timed<T>={value:T;loadedAt:number};
const interactionLists=new Map<string,Timed<Row>>();
const interactionDetails=new Map<number,Timed<Row>>();
const interactionLogs=new Map<string,Timed<Row>>();
@Component({selector:'crm-interactions',standalone:true,imports:[CommonModule,FormsModule,Icon,TranslatePipe],templateUrl:'./interactions.html'})
export class Interactions implements OnInit,OnChanges {
 http=inject(HttpClient);@Input()initialId?:number;@Input()refreshKey=0;@Output()editRecord=new EventEmitter<Row>();
 rows:Row[]=[];summary:Row={};clients:Row[]=[];priorities:Row[]=[];total=0;page=0;q='';status='';priority='';clientId='';from='';to='';busy=false;error='';notice='';selected?:Row;detail?:Row;logs:Row[]=[];logTotal=0;logHours=0;logPage=0;note='';hours=0.25;typeId:any=null;logStatus=0;types:Row[]=[];saving=false;
 statuses=legacyOptions['interactionservicestatus'];logStatuses=legacyOptions['interactionstatus'];detailRequest=0;logRequest=0;canCreate=false;
 async ngOnInit(){await this.load();if(this.initialId)await this.select(this.initialId);}
 ngOnChanges(changes:SimpleChanges){if(changes['initialId']&&!changes['initialId'].firstChange&&this.initialId)this.select(this.initialId);if(changes['refreshKey']&&!changes['refreshKey'].firstChange){this.load();if(this.detail)this.select(this.detail['interaction']['id'],false);}}
 params(){const p=new URLSearchParams({page:String(this.page),size:'10',q:this.q});for(const [k,v] of Object.entries({status:this.status,priority:this.priority,clientId:this.clientId,from:this.from,to:this.to}))if(v!=='')p.set(k,String(v));return p.toString();}
 fail(e:any){this.error=e.error?.message||e.message||'Could not load the interaction workspace';}
 static clearCache(){interactionLists.clear();interactionDetails.clear();interactionLogs.clear();}
 async load(force=false){this.busy=true;this.error='';try{const key=this.params(),cached=interactionLists.get(key);if(!force&&cached&&Date.now()-cached.loadedAt<15_000){const p=cached.value;this.rows=p['items'];this.total=p['total'];this.summary=p['summary'];this.clients=p['clients'];this.priorities=p['priorities'];this.canCreate=p['canCreate'];return;}const p=await firstValueFrom(this.http.get<Row>('/api/interactions?'+key));interactionLists.set(key,{value:p,loadedAt:Date.now()});this.rows=p['items'];this.total=p['total'];this.summary=p['summary'];this.clients=p['clients'];this.priorities=p['priorities'];this.canCreate=p['canCreate'];}catch(e){this.fail(e);}finally{this.busy=false;}}
 async filter(){this.page=0;await this.load();}
 reset(){this.q=this.status=this.priority=this.clientId=this.from=this.to='';this.filter();}
 async select(id:number,reset=true){const request=++this.detailRequest;this.error='';if(reset){this.note='';this.logPage=0;this.notice='';}try{let detail=interactionDetails.get(id);if(!detail||Date.now()-detail.loadedAt>=15_000){detail={value:await firstValueFrom(this.http.get<Row>('/api/interactions/'+id)),loadedAt:Date.now()};interactionDetails.set(id,detail);}if(request!==this.detailRequest)return;this.detail=detail.value;this.selected=detail.value['context'];if(detail.value['canReadLogs'])await this.loadLogs();else{this.logs=[];this.logTotal=0;this.logHours=0;}if(detail.value['canLog']&&!this.types.length){this.types=await firstValueFrom(this.http.get<Row[]>('/api/lookups/interactionservicetypes?source=interactionlogs'));this.typeId=this.types[0]?.['id']||null;}if(request===this.detailRequest)history.replaceState(null,'','#/interactions/'+id);}catch(e){if(request===this.detailRequest)this.fail(e);}}
 async loadLogs(){if(!this.detail)return;const id=this.detail['interaction']['id'],key=`${id}|${this.logPage}`,request=++this.logRequest;try{let cached=interactionLogs.get(key);if(!cached||Date.now()-cached.loadedAt>=15_000){cached={value:await firstValueFrom(this.http.get<Row>(`/api/interactions/${id}/logs?page=${this.logPage}&size=20`)),loadedAt:Date.now()};interactionLogs.set(key,cached);}const page=cached.value;if(request!==this.logRequest||this.detail?.['interaction']['id']!==id)return;this.logs=page['items'];this.logTotal=page['total'];this.logHours=page['hours'];}catch(e){if(request===this.logRequest)this.fail(e);}}
 label(status:any){return this.statuses.find(s=>s.value===Number(status))?.label||'Unknown';}
 logLabel(status:any){return this.logStatuses.find(s=>s.value===Number(status))?.label||'Note';}
 contractStatus(status:any){return ({0:'Active',1:'Expired',2:'Canceled'} as Record<number,string>)[Number(status)]||'Unknown';}
 async changeStatus(status:string){if(!this.detail)return;this.saving=true;this.error='';try{const i=this.detail['interaction'];await firstValueFrom(this.http.put(`/api/interactions/${i['id']}/status`,{status:Number(status),version:i['version']}));Interactions.clearCache();await this.select(i['id'],false);await this.load(true);this.notice='Service status updated';}catch(e){this.fail(e);}finally{this.saving=false;}}
 async addLog(){if(!this.detail||!this.note.trim())return;this.saving=true;this.error='';try{const id=this.detail['interaction']['id'];await firstValueFrom(this.http.post(`/api/interactions/${id}/logs`,{note:this.note,hours:Number(this.hours),typeId:Number(this.typeId),status:Number(this.logStatus)}));this.note='';this.logPage=0;Interactions.clearCache();await this.select(id,false);await this.load(true);this.notice='Work note added to this interaction';}catch(e){this.fail(e);}finally{this.saving=false;}}
 edit(){if(this.detail)this.editRecord.emit({resource:'interactionservices',id:this.detail['interaction']['id']});}
 overdue(row:Row){return row['status']!==2&&new Date(row['finishes']).getTime()<Date.now();}
}
