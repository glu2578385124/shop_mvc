const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
let option;
const context = {
    document: {getElementById(id) { return {id}; }},
    echarts: {registerMap() {}, init() { return {setOption(value) { option = value; }}; }}
};
vm.runInNewContext(fs.readFileSync('src/main/webapp/WEB-INF/js/main.js', 'utf8'), context);
context.orderChart([[{name: '\u53f0\u6e7e\u7701', value: 42}]]);
assert.strictEqual(option.series[0].data.length, 1, 'Business areaId 35 must retain its Taiwan marker');
assert.deepStrictEqual(Array.from(option.series[0].data[0].value), [121.0254, 23.5986, 42]);
console.log('The database Taiwan province label has a valid map position.');
