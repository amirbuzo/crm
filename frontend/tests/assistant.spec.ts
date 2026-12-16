import {test, expect, Page} from '@playwright/test';
import {readFileSync} from 'node:fs';
import {resolve} from 'node:path';

const env = {...process.env};
for (const line of readFileSync(resolve(__dirname,'../../.env'),'utf8').split(/\r?\n/)) {
  const at = line.indexOf('=');
  if (at > 0) env[line.slice(0,at)] ??= line.slice(at+1);
}

async function login(page: Page, marketing = false) {
  await page.goto('/#/assistant');
  await page.getByLabel('Username', {exact:true}).fill(marketing ? 'marketing.demo' : 'service.demo');
  await page.getByLabel('Password', {exact:true}).fill(env[marketing ? 'CRM_MARKETING_DEMO_PASSWORD' : 'CRM_SERVICE_DEMO_PASSWORD']!);
  const loggedIn = page.waitForResponse(r => r.url().endsWith('/api/auth/login') && r.ok());
  await page.getByRole('button', {name:/Sign in/}).click();
  return (await (await loggedIn).json()).token as string;
}

test('mobile assistant uses the deployed gateway, live permissions and readiness', async ({page}) => {
  await page.setViewportSize({width:390,height:844});
  const token = await login(page);
  await expect(page.getByRole('heading', {name:'CRM assistant',exact:true})).toBeVisible();
  const url = '/api/assistant/chat';
  expect((await page.request.post(url, {data:{question:'Which clients can I access?'}})).status()).toBe(401);
  await page.getByRole('button', {name:'Open requests',exact:true}).click();
  await expect(page.getByLabel('Your question')).toHaveValue('Which requests are still open for this client?');
  expect(await page.evaluate(() => document.documentElement.scrollWidth <= innerWidth)).toBe(true);
  const status = await page.request.get('/api/assistant/status');
  if (status.status() === 503) {
    await expect(page.getByRole('button', {name:'Send question'})).toBeDisabled();
    await page.getByRole('button', {name:'Check again'}).click();
    await expect(page.getByText('The assistant is unavailable', {exact:true})).toBeVisible();
    await expect(page.getByLabel('Your question')).not.toBeEmpty();
    const chat = await page.request.post(url, {headers:{Authorization:'Bearer '+token}, data:{question:'Which clients can I access?'}});
    expect(chat.status()).toBe(503);
    expect((await chat.json()).message).toContain('model is not ready');
  } else {
    expect(status.status()).toBe(200);
    await expect(page.getByRole('button', {name:'Send question'})).toBeEnabled();
  }
});

test('chat UI handles a simulated answer, real record navigation, follow-ups and reset', async ({page}) => {
  await page.route('**/api/assistant/status', r => r.fulfill({json:{status:'UP'}}));
  const response = page.waitForResponse(r => r.url().includes('/api/records/clients?active=true'));
  await login(page);
  const client = (await (await response).json()).items[0];
  const received: Record<string,unknown>[] = [];
  await page.route('**/api/assistant/chat', async route => {
    expect(route.request().headers()['authorization']).toMatch(/^Bearer /);
    received.push(route.request().postDataJSON());
    if (received.length===2) {
      await route.fulfill({status:429,headers:{'Retry-After':'5'},json:{message:'Capacity reached'}});
      return;
    }
    await route.fulfill({json:{answer:'Test response for the selected client.',conversationId:'61a2171f-1bd6-4079-8e1e-345fb818fd4c',
      references:[{resource:'clients',id:client.id,date:null}],evidence:[{tool:'findAccessibleClients',result:{total:1}}]}});
  });
  await page.getByLabel('Client ID').fill(String(client.id));
  await page.getByLabel('Your question').fill('What is the latest activity?');
  await page.getByRole('button', {name:'Send question'}).click();
  await expect(page.getByText('Test response for the selected client.')).toBeVisible();
  expect(received[0]).toEqual({question:'What is the latest activity?',clientId:client.id});
  await page.getByText('Supporting records (1)').click();
  await page.getByRole('button',{name:'Client #'+client.id,exact:true}).click();
  await expect(page.getByRole('dialog')).toBeVisible();
  await expect(page.getByLabel('Client name', {exact:false})).toHaveValue(client.clientname);
  await page.keyboard.press('Escape');
  await page.getByRole('button', {name:'CRM assistant',exact:true}).click();
  await page.getByLabel('Your question').fill('And the contracts?');
  await page.getByRole('button', {name:'Send question'}).click();
  await expect(page.getByRole('alert')).toContainText('Retry after 5 seconds');
  expect(received[1].conversationId).toBe('61a2171f-1bd6-4079-8e1e-345fb818fd4c');
  await page.getByRole('button', {name:'New conversation'}).click();
  await expect(page.getByLabel('Client ID')).toBeEmpty();
  await expect(page.getByLabel('Your question')).toBeEmpty();
  await expect(page.getByText('Test response for the selected client.')).toHaveCount(0);
});

test('marketing users without client access cannot open the assistant', async ({page}) => {
  await login(page,true);
  await expect(page.getByRole('heading',{name:'Overview',exact:true})).toBeVisible();
  await expect(page.getByRole('button',{name:'CRM assistant',exact:true})).toHaveCount(0);
  await page.evaluate(() => location.hash='/assistant');
  await expect(page).toHaveURL(/#\/dashboard$/);
});
