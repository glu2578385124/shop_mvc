const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const labels = Array.from({length: 4}, () => ({value: 'placeholder'}));
let funnel;
const context = {
    document: {getElementById(id) {return {id};}},
    echarts: {init() {return {setOption(option) {funnel = option;}};}},
    $(selector) {
        if (selector === '.rate .data .item') {
            return {each(callback) {labels.forEach((element, index) => callback.call(element, index));}};
        }
        return {text(value) {selector.value = String(value);}};
    }
};
vm.runInNewContext(fs.readFileSync('src/main/webapp/WEB-INF/js/main.js', 'utf8'), context);
const values = [{name:'下单',value:'1200'}, {name:'浏览',value:'10000'},
    {name:'付款',value:'1000'}, {name:'加购物车',value:'2000'}];
const original = JSON.stringify(values);
context.rateChart(values);
assert.deepStrictEqual(labels.map(item => item.value), ['1000','1200','2000','10000'],
    'Visible funnel labels must match the values and ascending order in the chart');
assert.strictEqual(JSON.stringify(values), original, 'Do not reorder the API response in place');
assert.strictEqual(JSON.stringify(funnel.series[0].data.map(item => item.value)), JSON.stringify(['1000','1200','2000','10000']));
context.rateChart(values.map(item => ({name:item.name,value:String(Number(item.value)*2)})));
assert.deepStrictEqual(labels.map(item => item.value), ['2000','2400','4000','20000'], 'Refresh labels with the next response');
console.log('Funnel labels follow API values on every refresh.');
