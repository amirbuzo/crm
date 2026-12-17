import {Component,Input,Output,EventEmitter,ChangeDetectionStrategy} from '@angular/core';
import {CommonModule} from '@angular/common';
import {Icon} from './icon';
import {Widget,Row,number,format} from './dashboard-model';
import {TranslatePipe} from './i18n';
@Component({selector:'crm-dashboard-panels',standalone:true,imports:[CommonModule,Icon,TranslatePipe],templateUrl:'./dashboard-panels.html',changeDetection:ChangeDetectionStrategy.OnPush})
export class DashboardPanels {
  @Input()widgets:Widget[]=[];@Output()openResource=new EventEmitter<Row>();chartModes:Record<string,string>={};
  get layout(){const wide=(w:Widget)=>w.type==='activity'||(w.type==='table'&&w.columns.length>3);return [...this.widgets].sort((a,b)=>Number(wide(a))-Number(wide(b)));}
  number=number;format=format;
  open(resource:string,id?:number){this.openResource.emit({resource,id});}
  total(w:Widget){return w.rows.reduce((sum,row)=>sum+Number(row['value']||0),0);}
  max(w:Widget){return Math.max(1,...w.rows.map(row=>Number(row['value'])||0));}
  trend(w:Widget){return w.rows.map((row,index)=>`${w.rows.length===1?300:30+index*540/(w.rows.length-1)},${145-Number(row['value'])/this.max(w)*110}`).join(' ');}
  area(w:Widget){return `30,165 ${this.trend(w)} 570,165`;}
  color(index:number){return ['#4f46e5','#818cf8','#0e7490','#64748b','#a5b4fc'][index%5];}
  slice(w:Widget,row:Row){return this.total(w)?Number(row['value'])/this.total(w)*282.743:0;}
  offset(w:Widget,index:number){return this.total(w)?-w.rows.slice(0,index).reduce((sum,row)=>sum+Number(row['value']),0)/this.total(w)*282.743:0;}
  percent(w:Widget,row:Row){return this.total(w)?Math.round(Number(row['value'])/this.total(w)*100):0;}
  attention(row:Row,key:string){return ['due','expires'].includes(key)?new Date(row[key]).getTime()<Date.now():key==='overdue'&&Number(row[key])>0;}
}
