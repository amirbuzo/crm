import { bootstrapApplication } from '@angular/platform-browser';
import { provideZoneChangeDetection } from '@angular/core';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { App, session } from './app';
bootstrapApplication(App,{providers:[provideZoneChangeDetection(),provideHttpClient(withInterceptors([(request,next)=>next(session.token?request.clone({setHeaders:{Authorization:`Bearer ${session.token}`}}):request)]))]}).catch(console.error);
