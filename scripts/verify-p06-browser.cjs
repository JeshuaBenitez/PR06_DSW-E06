// Verifica la SPA con credenciales efímeras entregadas por stdin; no las registra.
const { spawn } = require('child_process');
const fs = require('fs');
const path = require('path');
const WebSocket = require('../frontend-angular/node_modules/ws');

async function main() {
  const config = JSON.parse(fs.readFileSync(0, 'utf8'));
  const browser = process.env.CHROME_BIN || 'google-chrome';
  const child = spawn(browser, ['--headless', '--no-sandbox', '--disable-gpu',
    '--disable-dev-shm-usage', '--remote-debugging-port=0',
    `--user-data-dir=${config.profile}`, 'about:blank'], { stdio: 'ignore' });
  let socket;
  try {
    const activePort = path.join(config.profile, 'DevToolsActivePort');
    for (let i = 0; i < 100 && !fs.existsSync(activePort); i++) {
      await new Promise(resolve => setTimeout(resolve, 100));
    }
    const port = fs.readFileSync(activePort, 'utf8').split('\n')[0];
    const pages = await (await fetch(`http://127.0.0.1:${port}/json`)).json();
    socket = new WebSocket(pages[0].webSocketDebuggerUrl);
    await new Promise((resolve, reject) => { socket.once('open', resolve); socket.once('error', reject); });
    let id = 0;
    const pending = new Map();
    socket.on('message', raw => {
      const reply = JSON.parse(raw.toString());
      if (pending.has(reply.id)) {
        const [resolve, reject] = pending.get(reply.id);
        pending.delete(reply.id);
        reply.error ? reject(new Error(reply.error.message)) : resolve(reply.result);
      }
    });
    function send(method, params = {}) {
      return new Promise((resolve, reject) => {
        const requestId = ++id;
        pending.set(requestId, [resolve, reject]);
        socket.send(JSON.stringify({ id: requestId, method, params }));
      });
    }
    async function evaluate(expression) {
      const result = await send('Runtime.evaluate', { expression, returnByValue: true });
      if (result.exceptionDetails) throw new Error('Falló la interacción con la SPA');
      return result.result.value;
    }
    await send('Page.enable');
    await send('Page.addScriptToEvaluateOnNewDocument', {
      source: "window.__cspViolations=[]; document.addEventListener('securitypolicyviolation', e => window.__cspViolations.push(e.violatedDirective));"
    });
    await send('Page.navigate', { url: config.url });
    for (let i = 0; i < 100; i++) {
      if (await evaluate("!!document.querySelector('#usuario-basic')")) break;
      await new Promise(resolve => setTimeout(resolve, 100));
    }
    await evaluate(`(() => { const set = (id, value) => { const el = document.getElementById(id); el.value = value; el.dispatchEvent(new Event('input', {bubbles:true})); }; set('usuario-basic', ${JSON.stringify(config.user)}); set('password-basic', ${JSON.stringify(config.password)}); document.querySelector('.credenciales-formulario').dispatchEvent(new Event('submit', {bubbles:true, cancelable:true})); })()`);
    let ok = false;
    for (let i = 0; i < 100; i++) {
      ok = await evaluate("document.querySelector('main table tbody')?.textContent.includes('26') === true && document.querySelector('main')?.textContent.includes('Aforo alto') === true");
      if (ok) break;
      await new Promise(resolve => setTimeout(resolve, 200));
    }
    if (!ok) throw new Error('La SPA no mostró la lectura autenticada esperada');
    const violations = await evaluate('window.__cspViolations');
    if (violations.length !== 0) {
      throw new Error('La SPA produjo una violación de CSP: ' + violations.join(', '));
    }
    const screenshot = await send('Page.captureScreenshot', { format: 'png' });
    fs.writeFileSync(config.screenshot, Buffer.from(screenshot.data, 'base64'));
    if (config.checkDisconnect) {
      let disconnected = false;
      for (let i = 0; i < 45; i++) {
        disconnected = await evaluate("document.querySelector('main')?.textContent.includes('Sin lecturas recientes') === true");
        if (disconnected) break;
        await new Promise(resolve => setTimeout(resolve, 1000));
      }
      if (!disconnected) throw new Error('No se observó el aviso de desconexión');
      const finalScreenshot = await send('Page.captureScreenshot', { format: 'png' });
      fs.writeFileSync(config.disconnectedScreenshot, Buffer.from(finalScreenshot.data, 'base64'));
    }
    console.log('VERIFICADO: SPA autenticada mostró la lectura' + (config.checkDisconnect ? ' y la desconexión' : ''));
  } finally {
    if (socket) socket.close();
    child.kill('SIGTERM');
  }
}
main().catch(error => { console.error(error.message); process.exitCode = 1; });
