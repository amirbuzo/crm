import {defineConfig} from '@playwright/test';
export default defineConfig({testDir:'./tests',timeout:45000,workers:1,retries:0,reporter:[['list'],['json',{outputFile:'test-results/overview-results.json'}]],use:{baseURL:process.env['CRM_GATEWAY_URL']||'http://127.0.0.1:8080',channel:'chrome',headless:true,viewport:{width:1440,height:1100},trace:'off',screenshot:'only-on-failure'}});
