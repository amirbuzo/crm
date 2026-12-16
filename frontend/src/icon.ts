import {Component,Input} from '@angular/core';
@Component({selector:'crm-icon',standalone:true,template:`<svg [attr.width]="size" [attr.height]="size" viewBox="0 0 24 24" fill="none" stroke="currentColor" stroke-width="1.7" stroke-linecap="round" stroke-linejoin="round" aria-hidden="true"><path [attr.d]="paths[name]||paths['grid']"/></svg>`,styles:[`:host{display:inline-flex;align-items:center;justify-content:center;vertical-align:middle;flex-shrink:0}svg{display:block}`]})
export class Icon { @Input()name='grid';@Input()size=20;paths:Record<string,string>={
grid:'M3 3h7v7H3z M14 3h7v7h-7z M3 14h7v7H3z M14 14h7v7h-7z',
sun:'M12 8a4 4 0 1 0 0 8 4 4 0 0 0 0-8 M12 2v2 M12 20v2 M2 12h2 M20 12h2 M5 5l1.5 1.5 M17.5 17.5L19 19 M5 19l1.5-1.5 M17.5 6.5L19 5',
chart:'M4 3v17h17 M8 15l4-5 4 2 5-7',pie:'M11 3a9 9 0 1 0 10 10H11z M14 2v8h8a9 9 0 0 0-8-8',
calendar:'M5 5h14a2 2 0 0 1 2 2v12a2 2 0 0 1-2 2H5a2 2 0 0 1-2-2V7a2 2 0 0 1 2-2 M7 3v4 M17 3v4 M3 11h18 M7 15h3 M14 15h3',
check:'M5 12l4 4L19 6',task:'M9 5h12 M9 12h12 M9 19h12 M3 5l1 1 2-2 M3 12l1 1 2-2 M3 19l1 1 2-2',
user:'M12 3a4 4 0 1 0 0 8 4 4 0 0 0 0-8 M4 21v-2a8 8 0 0 1 16 0v2',users:'M9 3a3 3 0 1 0 0 6 3 3 0 0 0 0-6 M2 20v-3a7 7 0 0 1 14 0v3 M17 4a3 3 0 0 1 0 6 M19 13a6 6 0 0 1 3 5v2',
logout:'M9 4H4v16h5 M9 12h12 M17 8l4 4-4 4',chevron:'M6 9l6 6 6-6',arrow:'M7 17L17 7 M7 7h10v10',plus:'M12 5v14 M5 12h14',
building:'M4 21V4h12v17 M16 10h4v11 M8 8h4 M8 12h4 M8 16h4 M2 21h20',file:'M6 3h8l4 4v14H6z M14 3v5h5 M9 12h6 M9 16h6',
service:'M14 6a5 5 0 0 0-6 6L3 17a3 3 0 0 0 4 4l5-5a5 5 0 0 0 6-6l-3 3-4-4z',message:'M4 4h16v12H9l-5 4z M8 8h8 M8 12h5',
megaphone:'M3 10h5l11-6v16L8 14H3z M7 14l2 7h4l-3-6',settings:'M9 3h6l1 4 4 1v6l-4 1-1 5H9l-1-5-4-1V8l4-1z M12 9a3 3 0 1 0 0 6 3 3 0 0 0 0-6',
search:'M10 3a7 7 0 1 0 0 14 7 7 0 0 0 0-14 M15 15l6 6',filter:'M3 4h18l-7 8v7l-4 2v-9z',refresh:'M20 7v5h-5 M4 17v-5h5 M5 8a8 8 0 0 1 13-3l2 2 M19 16a8 8 0 0 1-13 3l-2-2',
clock:'M12 3a9 9 0 1 0 0 18 9 9 0 0 0 0-18 M12 7v5l3 2',shield:'M12 2l8 4v6c0 5-8 10-8 10S4 17 4 12V6z M8 12l3 3 5-6',close:'M6 6l12 12 M18 6L6 18',more:'M5 12h.01 M12 12h.01 M19 12h.01',spark:'M12 2l3 7 7 3-7 3-3 7-3-7-7-3 7-3z',bars:'M5 20V9h3v11 M11 20V4h3v16 M17 20v-8h3v8',activity:'M2 12h5l3-8 4 16 3-8h5',note:'M5 3h14v18H5z M8 8h8 M8 12h8 M8 16h5',folder:'M3 6h7l2 2h9v12H3z',bell:'M6 16V9a6 6 0 0 1 12 0v7l2 2H4z M10 21h4'
};}
