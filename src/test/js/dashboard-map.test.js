const fs = require('fs');
const vm = require('vm');
const assert = require('assert');
const options = {};
const context = {
    console,
    mapData: {},
    document: {getElementById(id) { return {id}; }},
    echarts: {
        registerMap() {},
        init(element) { return {setOption(option) { options[element.id] = option; }}; }
    }
};
vm.runInNewContext(fs.readFileSync('src/main/webapp/WEB-INF/js/main.js', 'utf8'), context);
const failures = [];
function check(name, verify) {
    try { verify(); console.log('PASS: ' + name); }
    catch (failure) { failures.push(name + ': ' + failure.message); }
}
check('Current order counts remain within the map color scale', () => {
    context.orderChart([[{name: '北京市', value: 7612}], [{name: '河南省', value: 8253}]]);
    const option = options.map;
    assert.ok(option.visualMap.max >= 8253, 'Counts above 1000 must not fall outside the map range');
    assert.strictEqual(option.visualMap.dimension, 2, 'Color represents order count, not longitude/latitude');
});
check('Hong Kong and Macao have markers and malformed regions are skipped', () => {
    const input = [[{name: '香港特别行政区', value: 5857}], [{name: '澳门特别行政区', value: 7324}],
        [], [null], [{name: '未知地区', value: 12}], [{name: '北京市', value: 'invalid'}]];
    context.orderChart(input);
    assert.deepStrictEqual(Array.from(options.map.series[0].data, row => row.name), ['香港特别行政区', '澳门特别行政区']);
    options.map.series[0].data.forEach(row => assert.ok(row.value.every(Number.isFinite)));
    context.orderChart([]);
    assert.strictEqual(options.map.series[0].data.length, 0, 'An empty refresh must remove old markers');
    assert.ok(options.map.visualMap.max > 0, 'An empty map must keep a valid scale');
});
check('Zero visitor metrics are explicitly labelled rather than appearing broken', () => {
    context.userChart(['UV', 'ip', 'PV'].map(name => ({name, value: '0'})));
    assert.ok(options.userChart.series[0].label && options.userChart.series[0].label.show, 'Display the numeric value of each metric');
    assert.match(options.userChart.title.text, /今日暂无访客/);
    context.userChart([{name: 'UV', value: '2'}, {name: 'ip', value: '2'}, {name: 'PV', value: '3'}]);
    assert.ok(!options.userChart.title.text, 'Clear the empty message when visitor data arrives');
});
if (failures.length) { console.error(failures.join('\n')); process.exitCode = 1; }
