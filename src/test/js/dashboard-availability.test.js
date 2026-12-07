const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const page = fs.readFileSync('src/main/webapp/WEB-INF/pages/index.jsp', 'utf8');
const inlineScript = page.match(/<script>\s*([\s\S]*?)<\/script>/)[1];
const calls = [];
const updates = {};
let request;
function $(selector) {
    return {
        text(value) {updates[selector] = value;},
        toggleClass(name, enabled) {updates[name] = enabled;}
    };
}
$.ajax = options => {request = options;};
const context = {$, setFont() {}, window:{addEventListener() {}}, setTimeout() {}, console};
const charts = ['userChart','rateChart','channelChart','salesChart','statusChart',
    'completedChart','trendChart','orderNum','sales','orderChart'];
charts.forEach(name => {context[name] = () => calls.push(name);});
vm.runInNewContext(inlineScript, context);
request.success({druidAvailable:false,visitor:[],convert:[]});
assert.deepStrictEqual(calls, ['userChart','rateChart'],
    'A disconnected order source must not render successful zero-valued order charts');
assert.strictEqual(updates['druid-unavailable'], true);
assert.match(updates['.druid-status'], /Druid/);
assert.strictEqual(updates['.caption strong, .sales .data .item span:not(:last-child)'], '—');
calls.length = 0;
request.success({druidAvailable:true,visitor:[],convert:[]});
assert.deepStrictEqual(calls, charts, 'Healthy data must render all charts again');
assert.strictEqual(updates['druid-unavailable'], false);
assert.strictEqual(updates['.druid-status'], '');
console.log('Disconnected Druid is clearly marked; Redis metrics stay available; reconnect restores rendering.');
